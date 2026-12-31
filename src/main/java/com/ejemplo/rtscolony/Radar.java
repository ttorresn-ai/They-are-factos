package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.army.SoldierEntity;
import com.ejemplo.rtscolony.army.VirtualArmy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * El edificio Radar. Todo es virtual: no carga ni genera chunks. De vez en cuando capta señales de civiles
 * lejanos y sigue las hordas; los exploradores contratados averiguan cuántos son y de qué tipo.
 */
public final class Radar extends SavedData {
    /** Por nivel 1, 2 y 3. */
    private static final int[] RANGE = {400, 650, 900};
    private static final int[] SIGNAL_EVERY = {9600, 7200, 4800}; // ticks entre señales de civiles
    private static final int FIRST_SIGNAL = 1200, SIGNAL_LIFE = 48000, MAX_SIGNALS = 3, NEAREST = 250;
    private static final int REACH = 24;         // a esta distancia una tropa rescata
    private static final int SCOUT_SIGHT = 64;   // un explorador aquí identifica al instante
    private static final double SCOUT_SPEED = 5.5, CONVOY_SPEED = 3;
    private static final int CELL = 32, MIN_CELL = 4, MIN_GROUP = 12, MIN_MARCH = 5;
    private static final int MAX_HORDES = 5;

    /** Una horda vista desde fuera. approaching: se sabe que va hacia la ciudad. */
    public record Sighting(String id, double x, double z, int count, List<RadarNet.Part> parts,
                           boolean approaching, boolean estimated) {}

    private static final class Signal {
        int x, z, people;
        long expires;
        double progress;
        boolean identified;
    }

    private record Convoy(long arrives, int people) {}

    /** Seguimiento de una horda entre pasadas. */
    private static final class Track {
        Sighting seen;
        double distance, speed, progress;
        long time;
        boolean identified, incoming, warned, warnedClose;
    }

    private final List<Signal> signals = new ArrayList<>();
    private final List<Convoy> convoys = new ArrayList<>();
    private long nextSignal = -1;
    private Map<String, Track> tracks = new LinkedHashMap<>(); // no se guarda
    private int sequence;
    private boolean wasOnline;

    public static Radar get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Radar::new, Radar::load), "rtscolony_radar");
    }

    private static Radar load(CompoundTag tag, HolderLookup.Provider registries) {
        Radar r = new Radar();
        r.nextSignal = tag.getLong("next");
        for (Tag t : tag.getList("signals", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Signal s = new Signal();
            s.x = e.getInt("x");
            s.z = e.getInt("z");
            s.people = e.getInt("people");
            s.expires = e.getLong("expires");
            s.progress = e.getDouble("progress");
            s.identified = e.getBoolean("identified");
            r.signals.add(s);
        }
        for (Tag t : tag.getList("convoys", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            r.convoys.add(new Convoy(e.getLong("arrives"), e.getInt("people")));
        }
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("next", nextSignal);
        ListTag list = new ListTag();
        for (Signal s : signals) {
            CompoundTag e = new CompoundTag();
            e.putInt("x", s.x);
            e.putInt("z", s.z);
            e.putInt("people", s.people);
            e.putLong("expires", s.expires);
            e.putDouble("progress", s.progress);
            e.putBoolean("identified", s.identified);
            list.add(e);
        }
        tag.put("signals", list);
        ListTag coming = new ListTag();
        for (Convoy c : convoys) {
            CompoundTag e = new CompoundTag();
            e.putLong("arrives", c.arrives());
            e.putInt("people", c.people());
            coming.add(e);
        }
        tag.put("convoys", coming);
        return tag;
    }

    public void tick(ServerLevel level) {
        long time = level.getGameTime();
        if (time % 20 != 0) return;
        Colony colony = Colony.get(level);
        BlockPos hall = colony.townHallDoor();
        if (hall == null) {
            PacketDistributor.sendToAllPlayers(RadarNet.OFF);
            return;
        }
        arrivals(level, colony, time);
        rescue(level, hall, time); // las señales ya captadas valen aunque el radar esté apagado
        Colony.RadarSite radar = colony.radar();
        if (radar == null) {
            if (wasOnline) say(level, "Radar sin servicio", ChatFormatting.GRAY);
            wasOnline = false;
            tracks.clear();
            PacketDistributor.sendToAllPlayers(RadarNet.OFF);
            return;
        }
        wasOnline = true;
        int tier = Math.max(1, Math.min(3, radar.level())) - 1, range = RANGE[tier];

        if (nextSignal < 0) {
            nextSignal = time + FIRST_SIGNAL;
            setDirty();
        }
        if (time >= nextSignal) {
            if (signals.size() < MAX_SIGNALS) signal(level, hall, range, time);
            int every = SIGNAL_EVERY[tier];
            nextSignal = time + every / 2 + level.getRandom().nextInt(every);
            setDirty();
        }
        if (time % 40 == 0) scan(level, radar.center(), hall, range, time);
        report(level, colony, hall, range);
    }

    // ---------- Civiles ----------

    private void signal(ServerLevel level, BlockPos hall, int range, long time) {
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < 20; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int far = NEAREST + random.nextInt(range - NEAREST + 1);
            int x = hall.getX() + (int) (Math.cos(angle) * far), z = hall.getZ() + (int) (Math.sin(angle) * far);
            if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, hall.getY(), z))
                    || signals.stream().anyMatch(s -> Math.hypot(s.x - x, s.z - z) < 128)) {
                continue;
            }
            Signal s = new Signal();
            s.x = x;
            s.z = z;
            s.people = 2 + random.nextInt(3) + far / 200; // más lejos, grupos mayores
            s.expires = time + SIGNAL_LIFE;
            signals.add(s);
            say(level, "Radar: señal de civiles al " + bearing(hall, x, z) + " (X " + x + ", Z " + z + "). "
                    + "Envía una tropa", ChatFormatting.AQUA);
            sound(level, SoundEvents.NOTE_BLOCK_CHIME.value());
            return;
        }
    }

    private void rescue(ServerLevel level, BlockPos hall, long time) {
        if (signals.isEmpty()) return;
        List<Vec3> own = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof SoldierEntity s && s.isAlive()) own.add(s.position());
        }
        VirtualArmy.get(level).positions(null, own);
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator()) own.add(p.position());
        }
        for (var it = signals.iterator(); it.hasNext(); ) {
            Signal s = it.next();
            if (own.stream().anyMatch(v -> Math.hypot(v.x - s.x, v.z - s.z) <= REACH)) {
                long walk = (long) (Math.hypot(s.x - hall.getX(), s.z - hall.getZ()) / CONVOY_SPEED);
                convoys.add(new Convoy(time + walk * 20, s.people));
                say(level, s.people + " civiles rescatados: llegarán en " + clock((int) walk), ChatFormatting.GREEN);
                it.remove();
                setDirty();
            } else if (time >= s.expires) {
                say(level, "Radar: se perdió una señal de civiles", ChatFormatting.GRAY);
                it.remove();
                setDirty();
            }
        }
    }

    private void arrivals(ServerLevel level, Colony colony, long time) {
        for (var it = convoys.iterator(); it.hasNext(); ) {
            Convoy c = it.next();
            if (time < c.arrives()) continue;
            Ruins ruins = Ruins.get(level);
            for (int i = 0; i < c.people(); i++) ruins.arrived(); // amplía el cupo
            colony.welcome(c.people());
            say(level, c.people() + " sobrevivientes llegaron a la ciudad", ChatFormatting.GREEN);
            it.remove();
            setDirty();
        }
    }

    // ---------- Hordas ----------

    private void scan(ServerLevel level, BlockPos radar, BlockPos hall, int range, long time) {
        List<Sighting> seen = new ArrayList<>(groups(level, hall));
        if (ModList.get().isLoaded("hordes_overhaul")) {
            seen.addAll(com.ejemplo.rtscolony.compat.HordeRadar.waves(level, hall));
        }
        seen.addAll(Nests.get(level).sightings());
        seen.removeIf(s -> Math.hypot(s.x() - radar.getX(), s.z() - radar.getZ()) > range);

        Map<String, Track> before = tracks;
        tracks = new LinkedHashMap<>();
        for (Sighting s : seen) {
            String id = s.id();
            Track t = id != null ? before.remove(id) : null;
            if (id == null) { // los grupos sueltos se reconocen por cercanía
                String best = before.entrySet().stream()
                        .filter(e -> e.getKey().startsWith("g"))
                        .filter(e -> Math.hypot(e.getValue().seen.x() - s.x(), e.getValue().seen.z() - s.z()) < 64)
                        .min(Comparator.comparingDouble(
                                e -> Math.hypot(e.getValue().seen.x() - s.x(), e.getValue().seen.z() - s.z())))
                        .map(Map.Entry::getKey).orElse(null);
                if (best != null) t = before.remove(best);
                id = best != null ? best : "g" + sequence++;
            }
            double distance = Math.hypot(s.x() - hall.getX(), s.z() - hall.getZ());
            if (t == null) {
                t = new Track();
            } else if (time > t.time) {
                double speed = (t.distance - distance) * 20 / (time - t.time);
                t.speed = t.speed * 0.6 + speed * 0.4;
            }
            t.seen = s;
            t.distance = distance;
            t.time = time;
            t.incoming = s.approaching() || t.speed > 0.4 || distance < 64;
            tracks.put(id, t);
            warn(level, hall, t);
        }
    }

    /** Grupos de infectados en zonas cargadas: nidos, hordas en marcha y atacantes. */
    private static List<Sighting> groups(ServerLevel level, BlockPos hall) {
        long now = level.getGameTime();
        Map<Long, List<Mob>> cells = new HashMap<>();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Mob m) || !m.isAlive() || m instanceof StructureAnchorEntity || Nests.isNestMob(m)
                    || !(m instanceof Zombie || m.getType().is(StructureAnchorEntity.HORDE))) {
                continue;
            }
            cells.computeIfAbsent(cell(Math.floorDiv(m.getBlockX(), CELL), Math.floorDiv(m.getBlockZ(), CELL)),
                    k -> new ArrayList<>()).add(m);
        }
        cells.values().removeIf(list -> list.size() < MIN_CELL
                && list.stream().noneMatch(m -> FronteraNoise.isMarching(m, now)));

        List<Sighting> out = new ArrayList<>();
        while (!cells.isEmpty()) { // une las celdas vecinas
            ArrayDeque<Long> open = new ArrayDeque<>();
            List<Mob> group = new ArrayList<>();
            Long first = cells.keySet().iterator().next();
            group.addAll(cells.remove(first));
            open.add(first);
            while (!open.isEmpty()) {
                long at = open.poll();
                int cx = (int) (at >> 32), cz = (int) at;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long next = cell(cx + dx, cz + dz);
                        List<Mob> more = cells.remove(next);
                        if (more == null) continue;
                        group.addAll(more);
                        open.add(next);
                    }
                }
            }
            long marching = group.stream().filter(m -> FronteraNoise.isMarching(m, now)).count();
            if (group.size() < MIN_GROUP && marching < MIN_MARCH) continue;
            double x = 0, z = 0;
            Map<RadarNet.Part, Integer> kinds = new LinkedHashMap<>();
            for (Mob m : group) {
                x += m.getX();
                z += m.getZ();
                Component custom = m.getCustomName();
                kinds.merge(new RadarNet.Part(custom != null ? custom.getString() : m.getType().getDescriptionId(),
                        custom != null, 0), 1, Integer::sum);
            }
            List<RadarNet.Part> parts = kinds.entrySet().stream()
                    .sorted(Map.Entry.<RadarNet.Part, Integer>comparingByValue().reversed()).limit(5)
                    .map(e -> new RadarNet.Part(e.getKey().name(), e.getKey().literal(), e.getValue())).toList();
            out.add(new Sighting(null, x / group.size(), z / group.size(), group.size(), parts,
                    group.stream().anyMatch(m -> FronteraNoise.headingTo(m, hall, now)), false));
        }
        return out;
    }

    private static long cell(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    private void warn(ServerLevel level, BlockPos hall, Track t) {
        if (!t.incoming) return;
        int eta = eta(t);
        String where = "al " + bearing(hall, t.seen.x(), t.seen.z()) + " a " + Math.round(t.distance) + " m";
        if (!t.warned) {
            t.warned = true;
            say(level, "Radar: una horda " + where + " se dirige a la ciudad", ChatFormatting.RED);
            sound(level, SoundEvents.RAID_HORN.value());
            AvisosVoz.horda(level, VozEpica.Aviso.HORDA_1);
        } else if (!t.warnedClose && eta >= 0 && eta <= 60) {
            t.warnedClose = true;
            say(level, "Radar: la horda " + where + " llega en menos de un minuto", ChatFormatting.RED);
            sound(level, SoundEvents.RAID_HORN.value());
            AvisosVoz.horda(level, VozEpica.Aviso.HORDA_2);
        }
    }

    private static int eta(Track t) {
        return t.incoming && t.speed > 0.2 ? (int) (Math.max(0, t.distance - 32) / t.speed) : -1;
    }

    // ---------- Reconocimiento e informe ----------

    /** Cada explorador contratado investiga un contacto a la vez, empezando por el más cercano. */
    private void report(ServerLevel level, Colony colony, BlockPos hall, int range) {
        int scouts = colony.hired(UnitKind.SCOUT);
        List<Vec3> eyes = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof SoldierEntity s && s.isAlive() && s.kind() == UnitKind.SCOUT) eyes.add(s.position());
        }
        VirtualArmy.get(level).positions(UnitKind.SCOUT, eyes);

        int free = scouts;
        List<Track> hordes = tracks.values().stream()
                .sorted(Comparator.comparing((Track t) -> !t.incoming).thenComparingDouble(t -> t.distance)).toList();
        for (Track t : hordes) {
            if (t.identified) continue;
            if (seenBy(eyes, t.seen.x(), t.seen.z())) {
                t.identified = true;
            } else if (free > 0) {
                free--;
                t.identified = ++t.progress >= needed(t.distance);
            }
            if (t.identified) {
                say(level, "Exploradores: horda al " + bearing(hall, t.seen.x(), t.seen.z()) + " identificada, "
                        + t.seen.count() + " infectados", ChatFormatting.YELLOW);
            }
        }
        for (Signal s : signals) {
            if (s.identified) continue;
            if (seenBy(eyes, s.x, s.z)) {
                s.identified = true;
            } else if (free > 0) {
                free--;
                s.identified = ++s.progress >= needed(Math.hypot(s.x - hall.getX(), s.z - hall.getZ()));
            }
            setDirty();
        }

        List<RadarNet.Contact> contacts = new ArrayList<>();
        hordes.stream().limit(MAX_HORDES).forEach(t -> contacts.add(new RadarNet.Contact(RadarNet.HORDE,
                (int) t.seen.x(), (int) t.seen.z(), t.identified ? t.seen.count() : -1, eta(t), t.incoming,
                t.seen.estimated(), percent(t.progress, t.distance, t.identified),
                t.identified ? t.seen.parts() : List.of())));
        for (Signal s : signals) {
            contacts.add(new RadarNet.Contact(RadarNet.CIVILS, s.x, s.z, s.identified ? s.people : -1, -1, false,
                    false, percent(s.progress, Math.hypot(s.x - hall.getX(), s.z - hall.getZ()), s.identified),
                    List.of()));
        }
        // Sobrevivientes de CityWorld que caen dentro del alcance.
        for (int[] r : Ruins.get(level).survivors(hall.getX(), hall.getZ(), range)) {
            contacts.add(new RadarNet.Contact(RadarNet.CIVILS, r[0], r[1], r[2], -1, false, false, 100, List.of()));
        }
        PacketDistributor.sendToAllPlayers(
                new RadarNet.State(true, range, hall.getX(), hall.getZ(), scouts, contacts));
    }

    private static boolean seenBy(List<Vec3> eyes, double x, double z) {
        return eyes.stream().anyMatch(v -> Math.hypot(v.x - x, v.z - z) <= SCOUT_SIGHT);
    }

    /** Segundos que tarda un explorador en llegar y contar. */
    private static double needed(double distance) {
        return Math.max(10, distance / SCOUT_SPEED);
    }

    private static int percent(double progress, double distance, boolean done) {
        return done ? 100 : (int) Math.min(99, progress * 100 / needed(distance));
    }

    // ---------- Texto ----------

    private static String bearing(BlockPos hall, double x, double z) {
        return Command.direction((int) (x - hall.getX()), (int) (z - hall.getZ())).name()
                .toLowerCase(java.util.Locale.ROOT);
    }

    private static String clock(int seconds) {
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private static void say(ServerLevel level, String text, ChatFormatting color) {
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(Component.literal(text).withStyle(color), false);
        }
    }

    private static void sound(ServerLevel level, net.minecraft.sounds.SoundEvent sound) {
        for (ServerPlayer p : level.players()) p.playNotifySound(sound, SoundSource.MASTER, 1.0F, 1.0F);
    }
}
