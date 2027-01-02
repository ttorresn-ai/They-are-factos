package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.worldgen.FronteraField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * El ruido se acumula por zona y se disipa con el tiempo. Si pasa del umbral, los zombis que ya están dentro
 * del radio van hasta el punto donde sonó. No aparece ninguno nuevo ni van a la ciudad por su cuenta.
 */
public final class FronteraNoise {
    private FronteraNoise() {}

    /** Por debajo, el arma es silenciosa (arcos, ballestas, cuerpo a cuerpo). */
    private static final int QUIET = 16;
    private static final int EXPLOSION = 150, PLAYER_SHOT = 15;
    /** Ruidos a menos de esto se suman en la misma zona. */
    private static final int ZONE = 96;
    private static final int COOLDOWN_SECONDS = 60;
    private static final int MARCH_TICKS = 20 * 60 * 5;

    private static final String GOAL_X = "rtscolony_ruido_x", GOAL_Z = "rtscolony_ruido_z";
    private static final String UNTIL = "rtscolony_marcha";

    private static final class Zone {
        BlockPos pos;
        double level;
        int cooldown;
        boolean warned;

        Zone(BlockPos pos) {
            this.pos = pos;
        }
    }

    private static final List<Zone> ZONES = new ArrayList<>();
    private static final Map<Player, Long> LAST_SHOT = new HashMap<>();
    private static int marching;
    private static int rest; // segundos sin hordas nuevas, en cualquier zona

    static void register() {
        NeoForge.EVENT_BUS.addListener(FronteraNoise::playerShot);
        NeoForge.EVENT_BUS.addListener(FronteraNoise::explosion);
    }

    static void clear() {
        ZONES.clear();
        LAST_SHOT.clear();
        marching = 0;
        rest = 0;
    }

    /** Un ruido en un punto; loudness es el "ruido" de UnitKind. */
    public static void make(ServerLevel level, BlockPos pos, int loudness) {
        if (loudness < QUIET || FronteraHorde.noiseLimit() <= 0 || !FronteraHorde.isFrontera(level)) return;
        Zone zone = null;
        for (Zone z : ZONES) {
            if (z.pos.distSqr(pos) < ZONE * ZONE) {
                zone = z;
                break;
            }
        }
        if (zone == null) ZONES.add(zone = new Zone(pos.immutable()));
        zone.pos = pos.immutable();
        if (zone.cooldown == 0) zone.level += Colony.get(level).difficulty().noise(loudness);
    }

    private static void playerShot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof Projectile shot) || !(shot.getOwner() instanceof Player player)) {
            return;
        }
        // Balas de TACZ y proyectiles de Superb Warfare; los arcos no suenan.
        String mod = BuiltInRegistries.ENTITY_TYPE.getKey(shot.getType()).getNamespace();
        if (!mod.equals("tacz") && !mod.equals("superbwarfare")) return;
        long now = level.getGameTime();
        if (now - LAST_SHOT.getOrDefault(player, -100L) < 5) return; // los perdigones cuentan una vez
        LAST_SHOT.put(player, now);
        make(level, player.blockPosition(), Math.max(QUIET, PLAYER_SHOT));
    }

    private static void explosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            make(level, BlockPos.containing(event.getExplosion().center()), EXPLOSION);
        }
    }

    /** Una vez por segundo: disipa el ruido, lanza hordas y empuja a las que van en camino. */
    static void second(ServerLevel level, List<Mob> horde) {
        marching = 0;
        long now = level.getGameTime();
        for (Mob mob : horde) {
            if (isMarching(mob, now)) {
                marching++;
                walk(level, mob, now);
            }
        }
        if (rest > 0) rest--;
        int cooldown = Colony.get(level).difficulty().hordeInterval(COOLDOWN_SECONDS);
        for (var it = ZONES.iterator(); it.hasNext(); ) {
            Zone z = it.next();
            if (z.cooldown > 0) z.cooldown--;
            z.level = Math.max(0, z.level * 0.99 - 3);
            double limit = FronteraHorde.noiseLimit();
            if (z.level >= limit && rest == 0) {
                launch(level, z, horde);
                z.level = 0;
                z.warned = false;
                z.cooldown = cooldown;
                rest = cooldown;
            } else if (z.level >= limit / 2 && !z.warned) {
                z.warned = true;
                announce(level, "Haces demasiado ruido... algo se está moviendo", ChatFormatting.GOLD);
            } else if (z.level < limit / 4) {
                z.warned = false;
            }
            if (z.level == 0 && z.cooldown == 0) it.remove();
        }
    }

    /** Destino de un zombi en marcha, o null. */
    static BlockPos goalOf(Mob mob, long now) {
        if (!isMarching(mob, now)) return null;
        CompoundTag data = mob.getPersistentData();
        return new BlockPos(data.getInt(GOAL_X), FronteraField.GROUND, data.getInt(GOAL_Z));
    }

    static boolean isMarching(Mob mob, long now) {
        return mob.getPersistentData().getLong(UNTIL) > now;
    }

    /** En marcha y con la ciudad (o su entorno) como destino. */
    static boolean headingTo(Mob mob, BlockPos city, long now) {
        CompoundTag data = mob.getPersistentData();
        return isMarching(mob, now)
                && Math.hypot(data.getInt(GOAL_X) - city.getX(), data.getInt(GOAL_Z) - city.getZ()) < 128;
    }

    private static void launch(ServerLevel level, Zone zone, List<Mob> horde) {
        BlockPos source = zone.pos;
        int radius = FronteraHorde.noiseRadius();
        int room = FronteraHorde.maxMarchers(level) - marching;
        long now = level.getGameTime();
        int called = 0;
        for (Mob mob : horde) {
            if (room <= 0) break;
            if (!isMarching(mob, now) && !Nests.isAttacking(mob)
                    && mob.blockPosition().distSqr(source) < (double) radius * radius) {
                march(level, mob, source);
                room--;
                called++;
            }
        }
        called += FronteraDots.get(level).call(source, radius, Math.max(0, room));
        if (called == 0) return; // no había nadie cerca

        announce(level, "¡" + called + " zombis oyeron el ruido! (" + source.getX() + ", " + source.getZ() + ")",
                ChatFormatting.RED);
        Colony colony = Colony.get(level);
        colony.log(level, "Horda atraída por el ruido en X " + source.getX() + ", Z " + source.getZ());
        colony.parteHorda();
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
        }
        AvisosVoz.horda(level, VozEpica.Aviso.HORDA_1);
        CombatFx.send(level, CombatFx.Kind.HORDA, Vec3.atCenterOf(source));
    }

    /** Marcha solo hasta el punto del ruido. */
    static void march(ServerLevel level, Mob mob, BlockPos source) {
        CompoundTag data = mob.getPersistentData();
        data.putLong(UNTIL, level.getGameTime() + MARCH_TICKS);
        data.putInt(GOAL_X, source.getX());
        data.putInt(GOAL_Z, source.getZ());
        AttributeInstance follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null && follow.getBaseValue() < 40) follow.setBaseValue(40);
        mob.setNoAi(false);
    }

    /** Avanza por tramos cortos siguiendo la ruta que rodea bosques, agua, acantilados y edificios. */
    private static void walk(ServerLevel level, Mob mob, long now) {
        if (mob.getTarget() != null || !mob.getNavigation().isDone()) return;
        CompoundTag data = mob.getPersistentData();
        double dx = data.getInt(GOAL_X) - mob.getX(), dz = data.getInt(GOAL_Z) - mob.getZ();
        double far = Math.hypot(dx, dz);
        if (far < 6) { // llegó: se queda rondando por aquí
            data.putLong(UNTIL, 0);
            FronteraDots.anchor(mob, data.getInt(GOAL_X), data.getInt(GOAL_Z));
            return;
        }
        var way = FronteraPaths.step(level, mob.getX(), mob.getZ(), data.getInt(GOAL_X), data.getInt(GOAL_Z));
        if (way.waiting()) return;
        double wx = way.x() - mob.getX(), wz = way.z() - mob.getZ();
        // Rodeando, tramos muy cortos para que la navegación no ataje por el bosque.
        double step = Math.min(24, Math.hypot(wx, wz)), base = Math.atan2(wz, wx);
        for (double turn : new double[] {0, 0.9, -0.9, 1.7, -1.7}) {
            double a = base + turn + (mob.getRandom().nextDouble() - 0.5) * 0.15;
            Vec3 to = mob.position().add(Math.cos(a) * step, 0, Math.sin(a) * step);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(to.x),
                    (int) Math.floor(to.z));
            if (y == FronteraField.GROUND
                    && FronteraPaths.open(level, (int) Math.floor(to.x), (int) Math.floor(to.z))
                    && mob.getNavigation().moveTo(to.x, y, to.z, 1.0)) return;
        }
    }

    private static void announce(ServerLevel level, String text, ChatFormatting color) {
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(Component.literal(text).withStyle(color), false);
        }
    }
}
