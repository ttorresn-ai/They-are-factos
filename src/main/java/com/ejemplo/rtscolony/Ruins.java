package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.worldgen.FronteraCiudad;
import com.ejemplo.rtscolony.worldgen.FronteraDecor;
import com.ejemplo.rtscolony.worldgen.FronteraField;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Edificios abandonados de CityWorld, uno por chunk. Algunos tienen sobrevivientes (se rescatan con
 * tropas) y otros están infestados (las tropas los asaltan y al caer dan botín).
 */
public final class Ruins extends SavedData {
    public static final int EMPTY = 0, SURVIVORS = 1, INFECTED = 2, DONE = 3, OWNED = 4;
    public static final int SIDE = 16;

    private static final int INFECTED_PERCENT = 35, SURVIVOR_PERCENT = 20;
    private static final int SCAN_CHUNKS = 8;     // radio alrededor de cada jugador
    private static final int SCAN_BUDGET = 24;    // chunks nuevos consultados por pasada
    private static final int SIGHT = 32;          // bloques a los que una tropa descubre el estado
    private static final int REACH = 6;           // bloques a los que una tropa rescata
    private static final int MAX_HIT = 20;        // tope de daño de un solo golpe o disparo
    private static final int SAFE = 64;           // hasta esta distancia del Ayuntamiento el peligro es 0
    private static final int FAR = 640;           // bloques más allá de SAFE con peligro máximo

    private static final class Ruin {
        int x, z, y, height, state, hp, people;
        RuinKind kind;
        boolean known, scaled; // scaled: people ya incluye el aumento por distancia

        int maxHp() {
            return 100 + 10 * height;
        }

        BlockPos from() {
            return new BlockPos(x * SIDE, y, z * SIDE);
        }

        /** Distancia en el plano desde un punto al chunk. */
        double distance(double px, double pz) {
            double dx = Math.max(0, Math.max(x * SIDE - px, px - (x + 1) * SIDE));
            double dz = Math.max(0, Math.max(z * SIDE - pz, pz - (z + 1) * SIDE));
            return Math.sqrt(dx * dx + dz * dz);
        }
    }

    private final Map<Long, Ruin> ruins = new HashMap<>();
    private int rescued; // sobrevivientes que llegaron: amplían el cupo de población
    private final Map<Long, UUID[]> targets = new HashMap<>();  // puntos atacables de cada edificio

    public static Ruins get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Ruins::new, Ruins::load), "rtscolony_ruins");
    }

    private static Ruins load(CompoundTag tag, HolderLookup.Provider registries) {
        Ruins r = new Ruins();
        r.rescued = tag.getInt("rescued");
        for (Tag t : tag.getList("ruins", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Ruin ruin = new Ruin();
            ruin.x = e.getInt("x");
            ruin.z = e.getInt("z");
            ruin.y = e.getInt("y");
            ruin.height = e.getInt("height");
            ruin.state = e.getInt("state");
            ruin.hp = e.getInt("hp");
            ruin.people = e.getInt("people");
            ruin.kind = RuinKind.valueOf(e.getString("kind"));
            ruin.known = e.getBoolean("known");
            ruin.scaled = e.getBoolean("scaled");
            r.ruins.put(ChunkPos.asLong(ruin.x, ruin.z), ruin);
        }
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("rescued", rescued);
        ListTag list = new ListTag();
        for (Ruin ruin : ruins.values()) {
            CompoundTag e = new CompoundTag();
            e.putInt("x", ruin.x);
            e.putInt("z", ruin.z);
            e.putInt("y", ruin.y);
            e.putInt("height", ruin.height);
            e.putInt("state", ruin.state);
            e.putInt("hp", ruin.hp);
            e.putInt("people", ruin.people);
            e.putString("kind", ruin.kind.name());
            e.putBoolean("known", ruin.known);
            e.putBoolean("scaled", ruin.scaled);
            list.add(e);
        }
        tag.put("ruins", list);
        return tag;
    }

    /** Edificios de la ciudad caída que ya son de la colonia. */
    int owned() {
        return (int) ruins.values().stream().filter(r -> r.state == OWNED).count();
    }

    int rescued() {
        return rescued;
    }

    /** Un sobreviviente llegó al Ayuntamiento. */
    void arrived() {
        rescued++;
        setDirty();
    }

    // ---------- Ciclo ----------

    public void tick(ServerLevel level) {
        if (!CityWorldBridge.available() && !FronteraHorde.isFrontera(level)) return;
        long time = level.getGameTime();
        if (time % 40 == 0) scan(level);
        if (time % 20 != 0) return;
        List<Entity> troops = troops(level);
        Colony colony = Colony.get(level);
        for (var entry : ruins.entrySet()) {
            Ruin ruin = entry.getValue();
            if (ruin.state == OWNED) { // cada 30 s rinde una parte de su botín
                if (time % 600 == 0 && ruin.kind != RuinKind.HOUSE) {
                    int[] yield = ruin.kind.loot(ruin.height, 0, colony.difficulty());
                    for (int i = 0; i < yield.length; i++) yield[i] /= 20;
                    colony.addLoot(yield);
                }
                continue;
            }
            if (ruin.state == DONE) continue;
            boolean seen = false, watched = false, rescuer = false;
            for (Entity troop : troops) {
                if (Math.abs(troop.getY() - ruin.y) > 24) continue;
                double d = ruin.distance(troop.getX(), troop.getZ());
                seen |= d <= SIGHT;
                watched |= d <= 96;
                rescuer |= d <= REACH;
            }
            for (ServerPlayer player : level.players()) { // también a pie
                watched |= ruin.distance(player.getX(), player.getZ()) <= 96;
                seen |= !player.isSpectator() && Math.abs(player.getY() - ruin.y) <= 24
                        && ruin.distance(player.getX(), player.getZ()) <= REACH * 2;
                rescuer |= com.ejemplo.rtscolony.army.Possession.active(player)
                        && Math.abs(player.getY() - ruin.y) <= 24
                        && ruin.distance(player.getX(), player.getZ()) <= REACH;
            }
            if (seen && !ruin.known) reveal(level, ruin);
            if (ruin.state == SURVIVORS && rescuer) rescue(level, colony, ruin);
            // Con los puntos puestos, las tropas cercanas lo atacan como a cualquier enemigo.
            if (ruin.state == INFECTED && watched) placeTargets(level, entry.getKey(), ruin);
        }
        sync(level);
    }

    private void scan(ServerLevel level) {
        int budget = SCAN_BUDGET;
        Colony colony = Colony.get(level);
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int x = center.x - SCAN_CHUNKS; x <= center.x + SCAN_CHUNKS; x++) {
                for (int z = center.z - SCAN_CHUNKS; z <= center.z + SCAN_CHUNKS; z++) {
                    if (ruins.containsKey(ChunkPos.asLong(x, z)) || !level.hasChunk(x, z)) continue;
                    if (budget-- <= 0) return;
                    record(level, colony, x, z);
                }
            }
        }
    }

    private void record(ServerLevel level, Colony colony, int x, int z) {
        int street;
        RuinKind found;
        int infectados = INFECTED_PERCENT;
        if (FronteraHorde.isFrontera(level)) {
            long seed = FronteraDecor.seed(level);
            street = FronteraField.GROUND - 1;
            var plano = FronteraCiudad.lote(new FronteraField(seed), seed, x, z);
            found = kindOf(plano.tipo());
            if (plano.ruinas()) infectados = 55; // los distritos derrumbados están peor
        } else {
            var lot = CityWorldBridge.lot(level, new BlockPos(x * SIDE + 8, 64, z * SIDE + 8));
            if (lot.isEmpty()) return;
            street = lot.get().streetLevel();
            found = lot.get().style().equals("STRUCTURE") ? RuinKind.of(lot.get().lotClass()) : null;
        }
        Ruin ruin = new Ruin();
        ruin.x = x;
        ruin.z = z;
        ruin.y = street;
        ruin.kind = RuinKind.OTHER;
        ruin.state = DONE; // lo que no sea edificio queda anotado para no volver a mirarlo
        ruins.put(ChunkPos.asLong(x, z), ruin);
        setDirty();

        RuinKind kind = found;
        if (kind == null || colony.usesArea(ruin.from(), SIDE)) return;
        ruin.height = height(level, ruin);
        if (ruin.height < 5) return; // plano, o ya demolido
        ruin.kind = kind;
        RandomSource random = RandomSource.create(level.getSeed() ^ ChunkPos.asLong(x, z) * 31L);
        int roll = random.nextInt(100);
        boolean home = colony.nearTownHall(ruin.from().offset(8, 0, 8), 64);
        ruin.state = roll < infectados ? (home ? EMPTY : INFECTED)
                : roll < infectados + SURVIVOR_PERCENT ? SURVIVORS : EMPTY;
        ruin.hp = ruin.maxHp();
        ruin.people = ruin.state == SURVIVORS ? 2 + random.nextInt(4) : 0;
    }

    private static RuinKind kindOf(FronteraCiudad.Tipo tipo) {
        return switch (tipo) {
            case CASA, DEPARTAMENTOS -> RuinKind.HOUSE;
            case RASCACIELOS -> RuinKind.OFFICE;
            case SUPERMERCADO -> RuinKind.STORE;
            case GASOLINERA -> RuinKind.GAS;
            case ALMACEN -> RuinKind.WAREHOUSE;
            case HOSPITAL -> RuinKind.HOSPITAL;
            case COMISARIA -> RuinKind.POLICE;
            case CALLE, NADA -> null;
        };
    }

    private static int height(ServerLevel level, Ruin ruin) {
        int top = ruin.y;
        for (int x = ruin.x * SIDE; x < (ruin.x + 1) * SIDE; x++) {
            for (int z = ruin.z * SIDE; z < (ruin.z + 1) * SIDE; z++) {
                top = Math.max(top, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
            }
        }
        return top - ruin.y;
    }

    /** Las unidades reclutadas por la colonia . */
    private static List<Entity> troops(ServerLevel level) {
        List<Entity> list = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!e.isAlive()) continue;
            if (e instanceof com.ejemplo.rtscolony.army.SoldierEntity) {
                list.add(e);
            }
        }
        return list;
    }

    private void reveal(ServerLevel level, Ruin ruin) {
        ruin.known = true;
        setDirty();
        if (ruin.state == INFECTED) say(level, ruin.kind.label + " infestado avistado");
        if (ruin.state == SURVIVORS) say(level, "Hay " + ruin.people + " sobrevivientes en: " + ruin.kind.label);
    }

    private static void say(ServerLevel level, String message) {
        for (ServerPlayer player : level.players()) player.displayClientMessage(Component.literal(message), true);
    }

    // ---------- Rescate ----------

    private void rescue(ServerLevel level, Colony colony, Ruin ruin) {
        if (colony.townHallDoor() == null) {
            say(level, "Funda el Ayuntamiento antes de rescatar");
            return;
        }
        if (!ruin.scaled) {
            ruin.people = people(colony, ruin);
            ruin.scaled = true;
        }
        while (ruin.people > 0) {
            BlockPos spot = outside(level, ruin);
            if (spot == null) break;
            CivilEntity civil = RtsColony.CIVIL.get().spawn(level, spot, MobSpawnType.EVENT);
            if (civil == null) break;
            civil.flee(colony.townHallDoor());
            ruin.people--;
        }
        if (ruin.people == 0) {
            ruin.state = EMPTY;
            say(level, "Sobrevivientes en camino: escóltalos al Ayuntamiento");
        }
        setDirty();
    }

    /** Hueco de dos bloques junto al borde del chunk, a nivel de calle; null si no hay. */
    private static BlockPos outside(ServerLevel level, Ruin ruin) {
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < 40; attempt++) {
            int along = random.nextInt(SIDE);
            int x = ruin.x * SIDE, z = ruin.z * SIDE;
            BlockPos p = switch (random.nextInt(4)) {
                case 0 -> new BlockPos(x + along, ruin.y + 1, z - 1);
                case 1 -> new BlockPos(x + along, ruin.y + 1, z + SIDE);
                case 2 -> new BlockPos(x - 1, ruin.y + 1, z + along);
                default -> new BlockPos(x + SIDE, ruin.y + 1, z + along);
            };
            for (int up = 0; up < 4; up++, p = p.above()) {
                if (level.isLoaded(p) && !Colony.get(level).safe(p.getX(), p.getZ()) && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
                    return p;
                }
            }
        }
        return null;
    }

    // ---------- Peligro ----------

    /** De 0 (junto al Ayuntamiento) a 1 (muy lejos): más botín, civiles, zombis y mutantes. */
    private static float danger(Colony colony, Ruin ruin) {
        BlockPos hall = colony.townHallDoor();
        if (hall == null) return 0;
        double d = ruin.distance(hall.getX(), hall.getZ());
        return (float) Math.max(0, Math.min(1, (d - SAFE) / FAR));
    }

    private static int people(Colony colony, Ruin ruin) {
        return ruin.scaled ? ruin.people : Math.round(ruin.people * (1 + 1.5F * danger(colony, ruin)));
    }

    // ---------- Asalto ----------

    /** Crea los puntos atacables que falten, en el centro de cada lado. */
    private void placeTargets(ServerLevel level, long key, Ruin ruin) {
        if (!level.hasChunk(ruin.x, ruin.z)) return;
        UUID[] ids = targets.computeIfAbsent(key, k -> new UUID[4]);
        double x = ruin.x * SIDE, z = ruin.z * SIDE;
        double[][] spots = {{x + 8, z + 0.5}, {x + 8, z + 15.5}, {x + 0.5, z + 8}, {x + 15.5, z + 8}};
        for (int i = 0; i < 4; i++) {
            if (ids[i] != null && level.getEntity(ids[i]) != null) continue;
            RuinTargetEntity target = ruin.state == INFECTED
                    ? RtsColony.INFESTED_TARGET.get().create(level)
                    : RtsColony.RUIN_TARGET.get().create(level);
            if (target == null) return;
            target.ruin = key;
            target.moveTo(spots[i][0], ruin.y + 1, spots[i][1], 0, 0);
            level.addFreshEntity(target);
            ids[i] = target.getUUID();
        }
    }

    private List<Entity> targetsOf(ServerLevel level, long key) {
        List<Entity> list = new ArrayList<>();
        for (UUID id : targets.getOrDefault(key, new UUID[0])) {
            Entity e = id == null ? null : level.getEntity(id);
            if (e != null) list.add(e);
        }
        return list;
    }

    /** Golpe real de una tropa o de un jugador sobre un punto atacable. */
    boolean hit(ServerLevel level, RuinTargetEntity target, Entity attacker, float amount) {
        Ruin ruin = ruins.get(target.ruin);
        if (ruin == null || ruin.state != INFECTED && ruin.state != EMPTY || attacker == null) return false;
        List<Entity> troops = troops(level);
        if (!(attacker instanceof Player) && !troops.contains(attacker)) return false; // los zombis no
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.5, target.getZ(),
                6, 0.6, 0.6, 0.6, 0.1);
        damage(level, Colony.get(level), ruin, target.ruin, Math.max(1, Math.min(MAX_HIT, Math.round(amount))), troops);
        return true;
    }

    private void damage(ServerLevel level, Colony colony, Ruin ruin, long key, int amount, List<Entity> troops) {
        int before = ruin.hp;
        ruin.hp -= amount;
        setDirty();
        RandomSource random = level.getRandom();
        BlockPos hit = ruin.from().offset(random.nextInt(SIDE), 2 + random.nextInt(Math.max(1, Math.min(ruin.height, 12))),
                random.nextInt(SIDE));
        level.sendParticles(ParticleTypes.LARGE_SMOKE, hit.getX(), hit.getY(), hit.getZ(), 4, 1.0, 1.0, 1.0, 0.02);
        level.playSound(null, hit, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.8F, 0.8F);

        // Un edificio vacío solo se derriba: sin oleadas ni botín.
        boolean infested = ruin.state == INFECTED;

        // Sale una oleada con el primer golpe y con cada décimo de vida perdido.
        int step = ruin.maxHp() / 10;
        if (infested && (before == ruin.maxHp() || (before - 1) / step != (Math.max(1, ruin.hp) - 1) / step)) {
            wave(level, ruin, danger(colony, ruin), troops);
        }
        if (ruin.hp > 0) return;
        targetsOf(level, key).forEach(Entity::discard);
        targets.remove(key);
        if (infested) { // purgado: queda en pie, listo para reparar
            ruin.state = EMPTY;
            ruin.hp = ruin.maxHp();
            say(level, ruin.kind.label + " purgado: selecciónalo para repararlo"
                    + colony.addLoot(ruin.kind.loot(ruin.height, danger(colony, ruin), colony.difficulty())));
            return;
        }
        demolish(level, colony, ruin, key);
    }

    private void demolish(ServerLevel level, Colony colony, Ruin ruin, long key) {
        targetsOf(level, key).forEach(Entity::discard);
        targets.remove(key);
        ruin.state = DONE; // antes del golpe: así una reacción en cadena no lo repite
        setDirty();
        colony.collapse(level, ruin.from(), SIDE);
        say(level, ruin.kind.label + " demolido");
        Derrumbe.golpe(level, ruin.from(), SIDE, ruin.height, ruin.kind == RuinKind.GAS);
    }

    /** Daño de un derrumbe cercano. Los edificios con sobrevivientes se respetan. */
    void splash(ServerLevel level, double x, double z, double radius, int amount) {
        Colony colony = Colony.get(level);
        List<Long> near = ruins.entrySet().stream()
                .filter(e -> e.getValue().state != DONE && e.getValue().state != SURVIVORS
                        && e.getValue().distance(x, z) <= radius)
                .map(Map.Entry::getKey).toList();
        for (long key : near) {
            Ruin ruin = ruins.get(key);
            if (ruin.state == DONE) continue; // ya cayó en la cadena
            if (colony.usesArea(ruin.from(), SIDE)) continue; // ahí ya hay un edificio tuyo
            ruin.hp -= amount;
            setDirty();
            if (ruin.hp <= 0) demolish(level, colony, ruin, key);
        }
    }

    /** De 2 a 6 por oleada y de 16 a 40 vivos a la vez, según el peligro. */
    private void wave(ServerLevel level, Ruin ruin, float danger, List<Entity> troops) {
        AABB around = new AABB(ruin.from()).inflate(SIDE * 2, 24, SIDE * 2);
        int alive = level.getEntitiesOfClass(Mob.class, around,
                m -> m.getPersistentData().getBoolean(RuinZombies.TAG)).size()
                + FronteraDots.get(level).ruinDots(around.getCenter().x, around.getCenter().z, SIDE * 2);
        int size = 2 + Math.round(4 * danger), cap = 16 + Math.round(24 * danger);
        for (int i = 0; i < size && alive + i < cap; i++) {
            BlockPos spot = outside(level, ruin);
            if (spot == null) return;
            Mob zombie = RuinZombies.spawn(level, spot, danger);
            if (zombie == null) continue;
            troops.stream().filter(t -> t instanceof LivingEntity)
                    .min(Comparator.<Entity>comparingDouble(t -> zombie.distanceToSqr(t)))
                    .ifPresent(t -> zombie.setTarget((LivingEntity) t));
        }
    }

    // ---------- Unidades virtuales ----------

    /** Descubre los edificios a la vista de ese punto. */
    public void scout(ServerLevel level, double x, double z) {
        for (Ruin ruin : ruins.values()) {
            if (!ruin.known && ruin.state != DONE && ruin.distance(x, z) <= SIGHT) reveal(level, ruin);
        }
    }

    /** Daña el edificio infestado que esté pegado. Devuelve su peligro (0 a 1), o -1 si no hay ninguno. */
    public float assault(ServerLevel level, double px, double pz, int amount) {
        for (var entry : ruins.entrySet()) {
            Ruin ruin = entry.getValue();
            if (ruin.state != INFECTED || ruin.distance(px, pz) > REACH) continue;
            Colony colony = Colony.get(level);
            float danger = danger(colony, ruin);
            ruin.hp -= amount;
            if (ruin.hp <= 0) {
                targetsOf(level, entry.getKey()).forEach(Entity::discard);
                targets.remove(entry.getKey());
                ruin.state = EMPTY;
                ruin.hp = ruin.maxHp();
                say(level, ruin.kind.label + " purgado" + colony.addLoot(ruin.kind.loot(ruin.height, danger, colony.difficulty())));
            }
            setDirty();
            return danger;
        }
        return -1;
    }

    /** {x, z, personas} de los edificios con sobrevivientes a esa distancia, para el radar. */
    List<int[]> survivors(double px, double pz, int range) {
        return ruins.values().stream().filter(r -> r.state == SURVIVORS && r.distance(px, pz) <= range)
                .sorted(Comparator.comparingDouble(r -> r.distance(px, pz))).limit(3)
                .map(r -> new int[] {r.x * SIDE + 8, r.z * SIDE + 8, r.people}).toList();
    }

    // ---------- Recuperación ----------

    public static int repairWood(int height) {
        return 60 + 6 * height;
    }

    public static int repairStone(int height) {
        return 80 + 8 * height;
    }

    /** Paga y suma a la colonia un edificio vacío o purgado. null si ahí no hay ninguno. */
    String reclaim(ServerLevel level, int x, int z) {
        Ruin ruin = ruins.get(ChunkPos.asLong(x >> 4, z >> 4));
        if (ruin == null || ruin.state == DONE) return null;
        if (ruin.state == OWNED) return "Ya es de la colonia";
        if (ruin.state != EMPTY) return "Primero púrgalo o rescata a los sobrevivientes";
        Colony colony = Colony.get(level);
        if (colony.townHallDoor() == null) return "Funda el Ayuntamiento antes";
        if (colony.usesArea(ruin.from(), SIDE)) return "Ese lote ya está ocupado";
        int wood = repairWood(ruin.height), stone = repairStone(ruin.height);
        if (!colony.spend(wood, stone)) return "Necesitas " + wood + " de madera y " + stone + " de piedra";
        ruin.state = OWNED;
        ruin.hp = ruin.maxHp();
        ruin.known = true;
        long key = ChunkPos.asLong(ruin.x, ruin.z);
        targetsOf(level, key).forEach(Entity::discard);
        targets.remove(key);
        if (ruin.kind == RuinKind.HOUSE) rescued += 4 + ruin.height / 4; // más viviendas
        setDirty();
        sync(level);
        return ruin.kind.label + " recuperado para la colonia";
    }

    // ---------- Consultas de la colonia ----------

    /**
     * Motivo por el que no se puede limpiar esa zona, o null. Descubre el edificio que lo impide.
     */
    String blocks(ServerLevel level, BlockPos from, int side) {
        for (Ruin ruin : ruins.values()) {
            if (ruin.state != INFECTED && ruin.state != SURVIVORS && ruin.state != OWNED) continue;
            if (from.getX() >= (ruin.x + 1) * SIDE || from.getX() + side <= ruin.x * SIDE
                    || from.getZ() >= (ruin.z + 1) * SIDE || from.getZ() + side <= ruin.z * SIDE) continue;
            if (!ruin.known) reveal(level, ruin);
            return ruin.state == OWNED ? "Es un edificio de la colonia"
                    : ruin.state == INFECTED ? "Está infestado: asáltalo con tropas"
                    : "Hay sobrevivientes: rescátalos con una tropa";
        }
        return null;
    }

    /**
     * Orden de la vista RTS sobre una columna. Devuelve null si ahí no hay edificio; si no, el punto de la
     * calle del lado más cercano a las tropas y el punto que deben atacar: siempre si está infestado, y si está
     * vacío solo con orden de ataque.
     */
    Order command(ServerLevel level, BlockPos column, List<UUID> ids, boolean attack) {
        long key = ChunkPos.asLong(column.getX() >> 4, column.getZ() >> 4);
        Ruin ruin = ruins.get(key);
        if (ruin == null || ruin.state == DONE || ruin.state == OWNED) return null;
        double px = 0, pz = 0;
        int count = 0;
        for (UUID id : ids) {
            Entity e = level.getEntity(id);
            if (e == null) continue;
            px += e.getX();
            pz += e.getZ();
            count++;
        }
        if (count > 0) {
            px /= count;
            pz /= count;
        }
        int x = ruin.x * SIDE, z = ruin.z * SIDE;
        BlockPos[] sides = {new BlockPos(x - 1, ruin.y, z + 8), new BlockPos(x + SIDE, ruin.y, z + 8),
                new BlockPos(x + 8, ruin.y, z - 1), new BlockPos(x + 8, ruin.y, z + SIDE)};
        BlockPos best = sides[0];
        for (BlockPos side : sides) {
            if (Math.hypot(side.getX() - px, side.getZ() - pz) < Math.hypot(best.getX() - px, best.getZ() - pz)) {
                best = side;
            }
        }
        LivingEntity target = null;
        boolean demolish = attack && ruin.state == EMPTY;
        // La colonia pudo construir o limpiar ahí: ya no queda edificio que derribar.
        if (demolish && Colony.get(level).usesArea(ruin.from(), SIDE)) return null;
        if (demolish && level.hasChunk(ruin.x, ruin.z) && height(level, ruin) < 5) {
            targetsOf(level, key).forEach(Entity::discard);
            targets.remove(key);
            ruin.state = DONE;
            setDirty();
            return null;
        }
        if (ruin.state == INFECTED || demolish) {
            if (!ruin.known) reveal(level, ruin);
            placeTargets(level, key, ruin);
            BlockPos from = best;
            target = targetsOf(level, key).stream()
                    .min(Comparator.<Entity>comparingDouble(e -> e.distanceToSqr(Vec3.atCenterOf(from))))
                    .map(e -> (LivingEntity) e).orElse(null);
        }
        return new Order(best, target);
    }

    /** target no null: hay que atacarlo. */
    record Order(BlockPos ground, LivingEntity target) {}

    private void sync(ServerLevel level) {
        Colony colony = Colony.get(level);
        for (ServerPlayer player : level.players()) {
            List<RuinNet.Mark> marks = new ArrayList<>();
            for (Ruin ruin : ruins.values()) {
                if (ruin.state == DONE || ruin.distance(player.getX(), player.getZ()) > 400) continue;
                // Sin explorar solo se sabe el tipo.
                marks.add(new RuinNet.Mark(ruin.x, ruin.z, ruin.y, ruin.height, ruin.kind.ordinal(),
                        ruin.known ? ruin.state : -1, ruin.known && ruin.state == SURVIVORS ? people(colony, ruin) : 0,
                        ruin.known && (ruin.state == INFECTED || ruin.state == EMPTY && ruin.hp < ruin.maxHp())
                                ? Math.max(1, ruin.hp * 100 / ruin.maxHp()) : 0,
                        Math.round(100 * danger(colony, ruin))));
            }
            PacketDistributor.sendToPlayer(player, new RuinNet.Marks(marks));
        }
    }
}
