package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.worldgen.FronteraField;
import com.ejemplo.rtscolony.worldgen.FronteraPopulation;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.util.RandomSource;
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
 * El ruido se acumula por zona y se disipa con el tiempo. Si pasa del umbral, llega una horda: despierta a los
 * dormidos de alrededor, trae refuerzos de fuera de la vista y unos van al ruido y otros a la ciudad.
 */
public final class FronteraNoise {
    private FronteraNoise() {}

    /** Por debajo, el arma es silenciosa (arcos, ballestas, cuerpo a cuerpo). */
    private static final int QUIET = 16;
    private static final int EXPLOSION = 150, PLAYER_SHOT = 15;
    /** Ruidos a menos de esto se suman en la misma zona. */
    private static final int ZONE = 96;
    private static final int CALL_RADIUS = 192, CITY_RADIUS = 600, COOLDOWN_SECONDS = 600;
    private static final int MARCH_TICKS = 20 * 60 * 5;

    private static final String GOAL_X = "rtscolony_ruido_x", GOAL_Z = "rtscolony_ruido_z";
    private static final String UNTIL = "rtscolony_marcha", CITY_AT = "rtscolony_a_la_ciudad";

    private static final class Zone {
        BlockPos pos;
        double level;
        int cooldown, hordes;
        boolean warned;

        Zone(BlockPos pos) {
            this.pos = pos;
        }
    }

    private record Arrival(BlockPos pos, BlockPos goal) {}

    private static final List<Zone> ZONES = new ArrayList<>();
    private static final ArrayDeque<Arrival> ARRIVALS = new ArrayDeque<>();
    private static final Map<Player, Long> LAST_SHOT = new HashMap<>();
    private static int marching;
    private static int rest; // segundos sin hordas nuevas, en cualquier zona

    static void register() {
        NeoForge.EVENT_BUS.addListener(FronteraNoise::playerShot);
        NeoForge.EVENT_BUS.addListener(FronteraNoise::explosion);
    }

    static void clear() {
        ZONES.clear();
        ARRIVALS.clear();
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

    /** Cada tick: trae de a pocos a los que faltan, para no dar un tirón. */
    static void tick(ServerLevel level) {
        for (int i = 0; i < 6 && !ARRIVALS.isEmpty(); i++) {
            Arrival a = ARRIVALS.poll();
            Mob mob = FronteraHorde.spawn(level, a.pos.getX(), a.pos.getZ(),
                    FronteraPopulation.danger(a.pos.getX(), a.pos.getZ()));
            if (mob != null) march(level, mob, a.goal);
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
                z.hordes++;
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
        announce(level, "¡Una horda oyó el ruido! (" + source.getX() + ", " + source.getZ() + ")",
                ChatFormatting.RED);
        Colony colony = Colony.get(level);
        colony.log(level, "Horda atraída por el ruido en X " + source.getX() + ", Z " + source.getZ());
        colony.parteHorda();
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
        }
        AvisosVoz.horda(level, VozEpica.Aviso.HORDA_1);
        CombatFx.send(level, CombatFx.Kind.HORDA, Vec3.atCenterOf(source));
        int room = FronteraHorde.maxMarchers(level) - marching - ARRIVALS.size();
        for (Mob mob : horde) {
            if (room <= 0) break;
            if (!isMarching(mob, level.getGameTime())
                    && mob.blockPosition().distSqr(source) < CALL_RADIUS * CALL_RADIUS) {
                march(level, mob, source);
                room--;
            }
        }

        FronteraDots.get(level).call(source, CALL_RADIUS, Math.max(0, room));

        // Refuerzos: cuantos más lejos del inicio y más veces repitas en la zona, más.
        float danger = FronteraPopulation.danger(source.getX(), source.getZ());
        int baseSize = Math.round((25 + 50 * danger) * (1 + 0.5F * Math.min(2, zone.hordes)));
        int size = Math.min(room, colony.difficulty().hordeSize(baseSize));
        RandomSource random = level.getRandom();
        double heading = random.nextDouble() * Math.PI * 2;
        for (int tries = 0; size > 0 && tries < 600; tries++) {
            if (tries % 100 == 99) heading = random.nextDouble() * Math.PI * 2; // ese lado no sirve
            double angle = heading + (random.nextDouble() - 0.5) * 0.7, far = 56 + random.nextInt(32);
            BlockPos spot = source.offset((int) (Math.cos(angle) * far), 0, (int) (Math.sin(angle) * far));
            if (colony.safe(spot.getX(), spot.getZ())) { // sale fuera de la zona segura, por ese mismo lado
                BlockPos center = colony.safeCenter();
                double out = Colony.SAFE_RADIUS + 4 + random.nextInt(24);
                spot = new BlockPos(center.getX() + (int) (Math.cos(angle) * out), spot.getY(),
                        center.getZ() + (int) (Math.sin(angle) * out));
            }
            if (!level.isPositionEntityTicking(spot) || level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    spot.getX(), spot.getZ()) != FronteraField.GROUND || nearSomeone(level, spot)
                    || FronteraPaths.forest(level, spot.getX(), spot.getZ())) {
                continue;
            }
            ARRIVALS.add(new Arrival(spot, source));
            size--;
        }
    }

    /** Que no aparezcan a la vista, encima de un jugador o dentro de la ciudad. */
    private static boolean nearSomeone(ServerLevel level, BlockPos spot) {
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(spot) < 40 * 40) return true;
        }
        return Colony.get(level).sites().stream().anyMatch(s -> s.distanceSqr(spot) < 32 * 32);
    }

    private static BlockPos city(ServerLevel level, BlockPos from) {
        return Colony.get(level).sites().stream()
                .filter(s -> s.townHall() && s.standing() && s.distanceSqr(from) < CITY_RADIUS * CITY_RADIUS)
                .min(Comparator.comparingDouble(s -> s.distanceSqr(from)))
                .map(s -> s.closest(from)).orElse(null);
    }

    /** La mitad va directo a la ciudad; la otra, al ruido y después a la ciudad. */
    static void march(ServerLevel level, Mob mob, BlockPos source) {
        BlockPos city = city(level, source);
        boolean straight = city != null && (mob.getId() & 1) == 0;
        CompoundTag data = mob.getPersistentData();
        long now = level.getGameTime();
        data.putLong(UNTIL, now + MARCH_TICKS);
        data.putLong(CITY_AT, straight ? 0 : now + 20 * 60);
        data.putInt(GOAL_X, straight ? city.getX() : source.getX());
        data.putInt(GOAL_Z, straight ? city.getZ() : source.getZ());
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
        long cityAt = data.getLong(CITY_AT);
        if (cityAt > 0 && (far < 12 || now > cityAt)) {
            data.putLong(CITY_AT, 0);
            BlockPos city = city(level, mob.blockPosition());
            if (city != null) {
                data.putInt(GOAL_X, city.getX());
                data.putInt(GOAL_Z, city.getZ());
            }
            return;
        }
        if (far < 4) return;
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
