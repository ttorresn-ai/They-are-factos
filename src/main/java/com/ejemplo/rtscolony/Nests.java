package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.army.VirtualArmy;
import com.ejemplo.rtscolony.worldgen.FronteraField;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Hordas lejanas que nacen al explorar. Son solo datos hasta que un jugador se acerca. Cada cierto tiempo una,
 * al azar, marcha contra la ciudad; también se pueden exterminar antes.
 */
public final class Nests extends SavedData {
    static final String TAG = "rtscolony_nido", ATTACK = "rtscolony_nido_ataca";
    private static final int CELL = 512, MIN_HALL = 500, MIN_CITY = 320, MAX_SIZE = 200, MAX_NESTS = 40;
    private static final double CHANCE = 0.6, SPEED = 1.5;
    /** Primer ataque a los 60 min de fundar la ciudad; luego uno cada 45 min (más o menos). */
    private static final int FIRST_ATTACK = 20 * 60 * 60, EVERY = 20 * 60 * 45;
    private static final int STOP = Colony.SAFE_RADIUS + 20; // donde se detiene la marcha virtual

    private static final class Nest {
        int id, waiting, out, size;
        double x, z;
        boolean attacking;
        double damage; // daño acumulado por tropas virtuales
    }

    private final Map<Integer, Nest> nests = new LinkedHashMap<>();
    private final Set<Long> rolled = new HashSet<>();
    private int sequence;
    private long nextAttack = -1;

    public static Nests get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Nests::new, Nests::load), "rtscolony_nidos");
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> {
            if (!(e.getEntity().level() instanceof ServerLevel level)) return;
            int id = e.getEntity().getPersistentData().getInt(TAG);
            if (id == 0) return;
            get(level.getServer().overworld()).died(level.getServer().overworld(), id);
        });
    }

    /** Cayó un zombi de ese nido, como entidad o como punto. */
    void died(ServerLevel level, int id) {
        Nest n = nests.get(id);
        if (n == null) return;
        n.out = Math.max(0, n.out - 1);
        checkCleared(level, n);
        setDirty();
    }

    static boolean isNestMob(Mob mob) {
        return mob.getPersistentData().getInt(TAG) != 0;
    }

    static boolean isAttacking(Mob mob) {
        return mob.getPersistentData().getBoolean(ATTACK);
    }

    List<Radar.Sighting> sightings() {
        return nests.values().stream().map(n -> new Radar.Sighting("n" + n.id, n.x, n.z, n.waiting + n.out,
                List.of(), n.attacking, false)).toList();
    }

    public void tick(ServerLevel level) {
        long time = level.getGameTime();
        if (time % 20 != 0 || level.getDifficulty() == Difficulty.PEACEFUL) return;
        Colony colony = Colony.get(level);
        Dificultad dificultad = colony.difficulty();
        List<Colony.Site> sites = colony.sites();
        BlockPos hall = sites.stream().filter(Colony.Site::townHall).map(Colony.Site::center).findFirst().orElse(null);
        if (time % 100 == 0) explore(level, hall, dificultad);
        if (hall != null) {
            keepAway(hall, sites);
            schedule(level, hall, time, dificultad);
        }
        double far = Math.max(64, (level.getServer().getPlayerList().getSimulationDistance() - 1) * 16);
        retire(level, far);
        for (Nest n : nests.values()) {
            if (n.attacking && hall != null && n.out == 0) march(n, hall);
            boolean arrived = n.attacking && hall != null && Math.hypot(n.x - hall.getX(), n.z - hall.getZ()) <= STOP + 10;
            if (n.waiting > 0 && arrived && FronteraHorde.isFrontera(level)) arrive(level, n, hall);
            else if (n.waiting > 0 && (arrived || playerNear(level, n.x, n.z, far - 24))) materialize(level, n);
        }
        setDirty();
    }

    private void explore(ServerLevel level, BlockPos hall, Dificultad dificultad) {
        List<net.minecraft.world.phys.Vec3> eyes = new ArrayList<>();
        VirtualArmy.get(level).positions(null, eyes);
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.level().dimension() == Level.OVERWORLD) eyes.add(p.position());
        }
        BlockPos base = hall != null ? hall : BlockPos.ZERO;
        var random = level.getRandom();
        for (var eye : eyes) {
            int cx = Math.floorDiv((int) eye.x, CELL), cz = Math.floorDiv((int) eye.z, CELL);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (nests.size() >= MAX_NESTS || !rolled.add(ChunkPos.asLong(cx + dx, cz + dz))) continue;
                    if (random.nextDouble() > CHANCE) continue;
                    int x = (cx + dx) * CELL + 64 + random.nextInt(CELL - 128);
                    int z = (cz + dz) * CELL + 64 + random.nextInt(CELL - 128);
                    double distance = Math.hypot(x - base.getX(), z - base.getZ());
                    if (distance < MIN_HALL || !level.getWorldBorder().isWithinBounds(new BlockPos(x, 64, z))) continue;
                    Nest n = new Nest();
                    n.id = ++sequence;
                    n.x = x;
                    n.z = z;
                    int rawSize = (int) Math.min(MAX_SIZE, 30 + distance / 20 + 3 * (level.getDayTime() / 24000L));
                    n.size = n.waiting = Math.min(MAX_SIZE, dificultad.hordeSize(rawSize));
                    nests.put(n.id, n);
                }
            }
        }
    }

    /** Si la ciudad crece hacia un nido dormido, este se retira: siempre queda espacio para expandirse. */
    private void keepAway(BlockPos hall, List<Colony.Site> sites) {
        for (Nest n : nests.values()) {
            if (n.attacking || n.out > 0) continue;
            BlockPos at = BlockPos.containing(n.x, hall.getY(), n.z);
            if (sites.stream().noneMatch(s -> s.distanceSqr(at) < MIN_CITY * MIN_CITY)) continue;
            double dx = n.x - hall.getX(), dz = n.z - hall.getZ(), d = Math.max(1, Math.hypot(dx, dz));
            double to = d + MIN_CITY;
            n.x = hall.getX() + dx / d * to;
            n.z = hall.getZ() + dz / d * to;
        }
    }

    private void schedule(ServerLevel level, BlockPos hall, long time, Dificultad dificultad) {
        if (nextAttack < 0) nextAttack = time + dificultad.hordeInterval(FIRST_ATTACK);
        if (time < nextAttack || nests.values().stream().anyMatch(n -> n.attacking)) return;
        List<Nest> options = nests.values().stream()
                .filter(n -> Math.hypot(n.x - hall.getX(), n.z - hall.getZ()) < 2500).toList();
        if (options.isEmpty()) return;
        Nest n = options.get(level.getRandom().nextInt(options.size()));
        n.attacking = true;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Mob m && m.getPersistentData().getInt(TAG) == n.id) {
                m.getPersistentData().putBoolean(ATTACK, true);
            }
        }
        FronteraDots.get(level).attackNest(n.id, hall);
        nextAttack = time + dificultad.hordeInterval(EVERY / 2 + level.getRandom().nextInt(EVERY));
        say(level, "¡Una horda de " + (n.waiting + n.out) + " marcha hacia la ciudad desde X "
                + (int) n.x + ", Z " + (int) n.z + "!", ChatFormatting.RED);
        Colony colony = Colony.get(level);
        colony.log(level, "Horda en marcha: " + (n.waiting + n.out)
                + " infectados avanzan hacia la colonia desde X " + (int) n.x + ", Z " + (int) n.z);
        colony.parteHorda();
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
        }
        AvisosVoz.horda(level, VozEpica.Aviso.HORDA_1);
    }

    /** Marcha virtual de un segundo; espera a las afueras hasta que la ciudad esté cargada. */
    private void march(Nest n, BlockPos hall) {
        double dx = hall.getX() - n.x, dz = hall.getZ() - n.z, d = Math.hypot(dx, dz);
        double stop = STOP;
        if (d <= stop) return;
        n.x += dx / d * Math.min(SPEED, d - stop);
        n.z += dz / d * Math.min(SPEED, d - stop);
    }

    /** Los zombis lejos de todo jugador vuelven a ser datos; de paso se actualiza la posición del grupo. */
    private void retire(ServerLevel level, double far) {
        Map<Nest, List<Mob>> alive = new LinkedHashMap<>();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Mob m) || !m.isAlive()) continue;
            Nest n = nests.get(m.getPersistentData().getInt(TAG));
            if (n != null) alive.computeIfAbsent(n, k -> new ArrayList<>()).add(m);
        }
        alive.forEach((n, mobs) -> {
            if (n.attacking) {
                n.x = mobs.stream().mapToDouble(Mob::getX).average().orElse(n.x);
                n.z = mobs.stream().mapToDouble(Mob::getZ).average().orElse(n.z);
            }
            for (Mob m : mobs) {
                if (playerNear(level, m.getX(), m.getZ(), far)) continue;
                m.discard();
                n.out = Math.max(0, n.out - 1);
                n.waiting++;
            }
        });
        // Lo mismo con los que ya eran puntos.
        for (int[] dot : FronteraDots.get(level).retireNests((x, z) -> !playerNear(level, x, z, far))) {
            Nest n = nests.get(dot[0]);
            if (n == null) continue;
            if (n.attacking && !alive.containsKey(n)) {
                n.x = dot[1];
                n.z = dot[2];
            }
            n.out = Math.max(0, n.out - 1);
            n.waiting++;
        }
    }

    /** La horda llega como puntos al borde de la zona segura y entra andando. */
    private void arrive(ServerLevel level, Nest n, BlockPos hall) {
        var random = level.getRandom();
        Colony colony = Colony.get(level);
        FronteraDots dots = FronteraDots.get(level);
        for (int tries = 0, done = 0; tries < 60 && done < 10 && n.waiting > 0; tries++) {
            int wide = 12 + tries * 2; // si cae todo en bosque, busca más lejos
            int x = (int) n.x + random.nextInt(wide * 2 + 1) - wide, z = (int) n.z + random.nextInt(wide * 2 + 1) - wide;
            if (colony.safe(x, z) || FronteraPaths.forest(level, x, z)) continue;
            dots.addNest(level, RuinZombies.pick(random, (float) Math.min(1, n.size / (double) MAX_SIZE)), x, z,
                    n.id, hall);
            n.waiting--;
            n.out++;
            done++;
        }
    }

    /** Pocos por segundo, para no dar tirones. */
    private void materialize(ServerLevel level, Nest n) {
        var random = level.getRandom();
        int done = 0;
        for (int tries = 0; tries < 60 && done < 10 && n.waiting > 0; tries++) {
            int wide = 24 + tries;
            int x = (int) n.x + random.nextInt(wide * 2 + 1) - wide, z = (int) n.z + random.nextInt(wide * 2 + 1) - wide;
            if (!level.isPositionEntityTicking(new BlockPos(x, 64, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos spot = new BlockPos(x, y, z);
            if (FronteraHorde.isFrontera(level) ? y != FronteraField.GROUND
                    : !level.getFluidState(spot.below()).isEmpty()) continue;
            if (Colony.get(level).safe(x, z)
                    || Colony.get(level).sites().stream().anyMatch(s -> s.distanceSqr(spot) < 32 * 32)) continue;
            Mob mob = RuinZombies.spawn(level, spot, (float) Math.min(1, n.size / (double) MAX_SIZE));
            if (mob == null) continue;
            mob.getPersistentData().remove(RuinZombies.TAG);
            mob.getPersistentData().putInt(TAG, n.id);
            mob.getPersistentData().putBoolean(ATTACK, n.attacking);
            mob.setPersistenceRequired();
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RtsColony.SUN_GUARD.get()));
            mob.setDropChance(EquipmentSlot.HEAD, 0);
            n.waiting--;
            n.out++;
            done++;
        }
    }

    /** Tropas virtuales combatiendo un nido sin cargar. Devuelve el peligro (0 a 1) o -1 si no hay nada. */
    public float assault(ServerLevel level, double x, double z, int dps) {
        for (Nest n : nests.values()) {
            if (n.waiting <= 0 || Math.hypot(n.x - x, n.z - z) > 48) continue;
            float danger = (float) Math.min(1, n.size / (double) MAX_SIZE);
            n.damage += dps;
            int kills = (int) (n.damage / 20);
            n.damage -= kills * 20;
            n.waiting = Math.max(0, n.waiting - kills);
            checkCleared(level, n);
            setDirty();
            return danger;
        }
        return -1;
    }

    private void checkCleared(ServerLevel level, Nest n) {
        if (n.waiting + n.out > 0 || nests.remove(n.id) == null) return;
        int wood = n.size, stone = n.size / 2, food = n.size / 2;
        Colony colony = Colony.get(level);
        colony.reward(wood, stone, food);
        colony.nestCleared(level, n.attacking);
        say(level, "Horda exterminada: +" + wood + " madera, +" + stone + " piedra, +" + food + " comida",
                ChatFormatting.GREEN);
        if (n.attacking) {
            AvisosVoz.hordaContenida(level);
            CombatFx.send(level, CombatFx.Kind.VICTORIA, new net.minecraft.world.phys.Vec3(n.x, 64, n.z));
        } else {
            AvisosVoz.nido(level);
        }
    }

    private static boolean playerNear(ServerLevel level, double x, double z, double range) {
        for (ServerPlayer p : level.players()) {
            if (Math.hypot(p.getX() - x, p.getZ() - z) <= range) return true;
        }
        return false;
    }

    private static void say(ServerLevel level, String text, ChatFormatting color) {
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(Component.literal(text).withStyle(color), false);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("seq", sequence);
        tag.putLong("next", nextAttack);
        tag.putLongArray("rolled", rolled.stream().mapToLong(Long::longValue).toArray());
        ListTag list = new ListTag();
        for (Nest n : nests.values()) {
            CompoundTag e = new CompoundTag();
            e.putInt("id", n.id);
            e.putInt("waiting", n.waiting);
            e.putInt("out", n.out);
            e.putInt("size", n.size);
            e.putDouble("x", n.x);
            e.putDouble("z", n.z);
            e.putBoolean("attacking", n.attacking);
            list.add(e);
        }
        tag.put("nests", list);
        return tag;
    }

    private static Nests load(CompoundTag tag, HolderLookup.Provider registries) {
        Nests all = new Nests();
        all.sequence = tag.getInt("seq");
        all.nextAttack = tag.getLong("next");
        for (long c : tag.getLongArray("rolled")) all.rolled.add(c);
        for (Tag t : tag.getList("nests", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Nest n = new Nest();
            n.id = e.getInt("id");
            n.waiting = e.getInt("waiting");
            n.out = e.getInt("out");
            n.size = e.getInt("size");
            n.x = e.getDouble("x");
            n.z = e.getDouble("z");
            n.attacking = e.getBoolean("attacking");
            all.nests.put(n.id, n);
        }
        return all;
    }
}
