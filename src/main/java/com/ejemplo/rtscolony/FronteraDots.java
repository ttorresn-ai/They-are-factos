package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.army.SoldierEntity;
import com.ejemplo.rtscolony.army.VirtualArmy;
import com.ejemplo.rtscolony.worldgen.FronteraField;
import com.ejemplo.rtscolony.worldgen.FronteraPopulation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * La horda como puntos. Un zombi solo es entidad mientras alguien lo mira (en primera persona o con la
 * cámara RTS); si no, es un punto con IA sencilla. Como una niebla de guerra: los chunks se pueblan y los
 * puntos se mueven solo cerca de un jugador, una unidad (real o virtual) o un edificio, sin cargar chunks.
 */
public final class FronteraDots extends SavedData {
    private static final int LOAD_CHUNKS = 6;      // radio de chunks que puebla cada fuente
    private static final double ACTIVE = 192;      // más lejos de toda fuente, el punto queda congelado
    private static final double SHOW = 80, HIDE = 96; // margen para que no parpadeen
    private static final double CITY_CLEAR = 64;   // no aparecen puntos nuevos pegados a la ciudad
    private static final double SENSE = 24, SPEED = 1.5;
    private static final int MAX_DOTS = 20000, PER_PASS = 20, MAX_SENT = 1500, MAX_FAR = 3000;
    private static final int POPULATION = 3; // súbelo al cambiar FronteraPopulation
    private static final String ID = "rtscolony_punto";
    private static final String HOME_X = "rtscolony_casa_x", HOME_Z = "rtscolony_casa_z";
    private static final int ROAM = 20; // bloques que puede alejarse de su ancla al vagar

    static void anchor(Mob mob, int x, int z) {
        mob.getPersistentData().putInt(HOME_X, x);
        mob.getPersistentData().putInt(HOME_Z, z);
    }

    private static final class Dot {
        float x, z, health = 20;
        String type = ""; // vacío = se sortea al aparecer
        BlockPos goal;    // destino si oyó un ruido
        boolean wave;     // es de una oleada: marcha al Ayuntamiento
        int dx, dz;       // rumbo del vagabundeo
        int hx, hz;       // alrededor de dónde vagabundea, para que las zonas no se desparramen
        long stuck;       // desde cuándo no puede avanzar; 0 = avanza. No se guarda
        int id;           // para poder apuntarle; no se guarda
        CompoundTag data; // zombi especial (ruina, nido, transformado...): la entidad entera
    }

    private final Map<Long, List<Dot>> cells = new HashMap<>();
    private final Set<Long> done = new HashSet<>();
    private int count;
    // Identidad de cada zombi mientras pasa de punto a entidad y al revés. No se guarda.
    private final Map<Integer, Dot> byId = new HashMap<>();
    private final Map<Integer, UUID> shown = new HashMap<>(); // punto -> entidad en que se convirtió
    private final Map<UUID, Integer> hidden = new java.util.LinkedHashMap<>() { // entidad -> punto
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Integer> eldest) {
            return size() > MAX_DOTS;
        }
    };
    private int sequence;
    private long cleared = Long.MIN_VALUE; // Ayuntamiento cuya zona segura ya se limpió
    // Cachés de un tick: evitan repetir registros/atributos y búsquedas por cada punto.
    private final Map<String, Double> statHealth = new HashMap<>(), statDamage = new HashMap<>(), statSpeed = new HashMap<>();
    private final Map<String, Integer> lookCache = new HashMap<>();
    private final DotsIndex targetIndex = new DotsIndex(SENSE);

    /** Punto que mira la cámara RTS de cada jugador: {x, z, hasta cuándo}. No se guarda. */
    private static final Map<UUID, long[]> WATCH = new HashMap<>();
    /** Lado del cliente: x, z, aspecto e identificador de los puntos visibles en el mapa. */
    public static volatile int[] seen = new int[0];
    /** Lado del cliente: id, x*16, z*16 y tipo de los puntos que se dibujan como zombis en primera persona. */
    static volatile int[] far = new int[0];

    static void clearSession() {
        WATCH.clear();
        FronteraPaths.clear();
        seen = new int[0];
        far = new int[0];
    }

    public static FronteraDots get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FronteraDots::new, FronteraDots::load), "rtscolony_puntos");
    }

    /** Valor de un atributo base del tipo de zombi. */
    @SuppressWarnings("unchecked")
    private static double stat(String type, Holder<Attribute> attribute, double fallback) {
        if (type.isEmpty()) return fallback;
        var found = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(type));
        if (found.isEmpty() || !DefaultAttributes.hasSupplier(found.get())) return fallback;
        var supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) found.get());
        return supplier.hasAttribute(attribute) ? supplier.getValue(attribute) : fallback;
    }

    private void resetTickCaches() {
        statHealth.clear();
        statDamage.clear();
        statSpeed.clear();
        lookCache.clear();
    }

    private double cachedStat(String type, Holder<Attribute> attribute, double fallback) {
        Map<String, Double> cache = attribute == Attributes.MAX_HEALTH ? statHealth
                : attribute == Attributes.ATTACK_DAMAGE ? statDamage
                : attribute == Attributes.MOVEMENT_SPEED ? statSpeed : null;
        if (cache == null) return stat(type, attribute, fallback);
        Double value = cache.get(type);
        if (value == null) {
            value = stat(type, attribute, fallback);
            cache.put(type, value);
        }
        return value;
    }

    /** Tamaño (bits altos) según el peligro y color según el tipo. */
    private int look(String type) {
        Integer found = lookCache.get(type);
        if (found != null) return found;
        double health = cachedStat(type, Attributes.MAX_HEALTH, 20), hit = cachedStat(type, Attributes.ATTACK_DAMAGE, 3);
        int size = DotsRules.lookSize(health, hit);
        int color = type.isEmpty() || type.equals("minecraft:zombie") ? 0xE03030
                : COLORS[Math.floorMod(type.hashCode(), COLORS.length)];
        int value = size << 24 | color;
        lookCache.put(type, value);
        return value;
    }

    private static final int[] COLORS = {0xFF9020, 0xFFE040, 0xC050FF, 0xFF50B0, 0x40E0D0, 0xA0E030, 0xFFFFFF};

    private void add(Dot d) {
        if (d.id == 0) {
            d.id = ++sequence;
            if (d.hx == 0 && d.hz == 0) {
                d.hx = (int) Math.floor(d.x);
                d.hz = (int) Math.floor(d.z);
            }
        }
        byId.put(d.id, d);
        cells.computeIfAbsent(ChunkPos.asLong((int) Math.floor(d.x) >> 4, (int) Math.floor(d.z) >> 4),
                k -> new ArrayList<>()).add(d);
        count++;
    }

    private static boolean near(List<Vec3> points, double x, double z, double range) {
        for (Vec3 p : points) {
            double dx = p.x - x, dz = p.z - z;
            if (dx * dx + dz * dz < range * range) return true;
        }
        return false;
    }

    /** Una vez por segundo. */
    /** Dónde mira cada jugador: su cuerpo, o el punto de la cámara RTS si está lo bastante cerca. */
    private static List<Vec3> eyes(ServerLevel level) {
        long now = level.getGameTime();
        List<Vec3> eyes = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            long[] w = WATCH.get(p.getUUID());
            if (w == null || w[2] <= now) eyes.add(p.position());
            else if (w[3] == 1) eyes.add(new Vec3(w[0], 0, w[1]));
        }
        return eyes;
    }

    /**
     * ¿Algún cliente recibiría una entidad ahí? El juego solo las envía cerca del cuerpo del jugador, no
     * de la cámara. Si no, convertir el punto lo dejaría invisible.
     */
    private static boolean trackable(ServerLevel level, double x, double z, double margin) {
        int view = level.getServer().getPlayerList().getViewDistance();
        for (ServerPlayer p : level.players()) {
            double range = Math.min(8, Math.min(view, p.requestedViewDistance())) * 16 - 8 + margin;
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (dx * dx + dz * dz < range * range) return true;
        }
        return false;
    }

    /** Pasada rápida: solo convierte en entidad lo que se está mirando. */
    void aparecer(ServerLevel level) {
        List<SoldierEntity> soldiers = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof SoldierEntity s && s.isAlive()) soldiers.add(s);
        }
        int before = count;
        materialize(level, eyes(level), soldiers);
        if (count != before) sendFar(level); // que no se vea a la vez la silueta y la entidad
    }

    void tick(ServerLevel level, FronteraField field, long seed, double density) {
        resetTickCaches();
        List<Vec3> eyes = eyes(level), troops = new ArrayList<>(), city = new ArrayList<>();
        VirtualArmy.get(level).positions(null, troops);
        List<Mob> loaded = new ArrayList<>();
        List<SoldierEntity> soldiers = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof SoldierEntity s) {
                troops.add(s.position());
                if (s.isAlive()) soldiers.add(s);
            } else if (e instanceof Mob mob && mob.isAlive() && absorbable(mob)) loaded.add(mob);
        }
        Colony.get(level).buildingCenters(city);

        // La cámara RTS no puebla: solo hace visibles los puntos que ya existen.
        List<Vec3> sources = new ArrayList<>(troops);
        sources.addAll(city);
        for (ServerPlayer p : level.players()) if (!p.isSpectator()) sources.add(p.position());

        clearSafeZone(level);
        loaded.removeIf(Mob::isRemoved);
        populate(level.getRandom(), field, seed, density, sources, city, Colony.get(level));
        for (Mob mob : loaded) {
            if (!near(eyes, mob.getX(), mob.getZ(), HIDE) || !trackable(level, mob.getX(), mob.getZ(), 16)) absorb(level, mob);
        }
        List<Vec3> targets = new ArrayList<>(troops);
        targets.addAll(city);
        move(level, sources, targets);
        fight(level, soldiers);
        materialize(level, eyes, soldiers);
        send(level, sources);
        sendFar(level);
        setDirty();
    }

    private void populate(RandomSource random, FronteraField field, long seed, double density, List<Vec3> sources, List<Vec3> city, Colony colony) {
        int budget = 60;
        // De cerca a lejos, para que todas las fuentes avancen a la vez.
        for (int r = 0; r <= LOAD_CHUNKS && budget > 0; r++) {
            for (Vec3 s : sources) {
                int cx = (int) Math.floor(s.x) >> 4, cz = (int) Math.floor(s.z) >> 4;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r || budget <= 0
                                || !DotsRules.canAdd(count, MAX_DOTS)
                                || !done.add(ChunkPos.asLong(cx + dx, cz + dz))) continue;
                        budget--;
                        if (near(city, (cx + dx) * 16 + 8, (cz + dz) * 16 + 8, CITY_CLEAR)) continue;
                        for (var spot : FronteraPopulation.plan(field, seed, cx + dx, cz + dz, density)) {
                            if (colony.safe(spot.x(), spot.z())) continue;
                            Dot d = new Dot();
                            d.x = spot.x() + 0.5F;
                            d.z = spot.z() + 0.5F;
                            var kind = RuinZombies.pick(random, spot.danger());
                            d.type = BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString();
                            d.health = (float) cachedStat(d.type, Attributes.MAX_HEALTH, 20);
                            add(d);
                        }
                    }
                }
            }
        }
    }

    /**
     * Todo zombi puede ser punto: los del mapa, ruinas, nidos, transformados y mutantes. Quedan fuera los que
     * Hordes Overhaul lleva por su cuenta y los que van montados o atados.
     */
    private static boolean absorbable(Mob mob) {
        if (mob.isPassenger() || mob.isVehicle() || mob.isLeashed()) return false;
        if (FronteraHorde.isHorde(mob)) return true;
        CompoundTag data = mob.getPersistentData();
        if (data.contains("SomakeHordeMember") || data.contains("HordesOverhaulNestPos")) return false;
        return Nests.isNestMob(mob) || data.getBoolean(RuinZombies.TAG)
                || mob instanceof Zombie || mob.getType().is(StructureAnchorEntity.HORDE);
    }

    /** Al fundar la ciudad (o la primera vez en partidas ya fundadas) no queda ningún zombi en la zona. */
    private void clearSafeZone(ServerLevel level) {
        Colony colony = Colony.get(level);
        BlockPos center = colony.safeCenter();
        if (center == null || center.asLong() == cleared) return;
        cleared = center.asLong();
        List<Dot> inside = new ArrayList<>();
        for (Dot d : byId.values()) if (colony.safe(d.x, d.z)) inside.add(d);
        for (Dot d : inside) kill(level, d);
        List<Mob> near = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Mob mob && mob.isAlive() && absorbable(mob) && colony.safe(mob.getX(), mob.getZ())) {
                near.add(mob);
            }
        }
        for (Mob mob : near) {
            int nest = mob.getPersistentData().getInt(Nests.TAG);
            mob.discard();
            if (nest != 0) Nests.get(level).died(level, nest);
        }
    }

    /** Un zombi de una horda lejana que llega ya como punto, sin necesitar el terreno cargado. */
    void addNest(ServerLevel level, EntityType<?> type, int x, int z, int nest, BlockPos goal) {
        if (!(type.create(level) instanceof Mob mob)) return;
        mob.moveTo(x + 0.5, FronteraField.GROUND, z + 0.5, 0, 0);
        mob.getPersistentData().putInt(Nests.TAG, nest);
        mob.getPersistentData().putBoolean(Nests.ATTACK, true);
        mob.setPersistenceRequired();
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RtsColony.SUN_GUARD.get()));
        mob.setDropChance(EquipmentSlot.HEAD, 0);
        Dot d = new Dot();
        d.x = x + 0.5F;
        d.z = z + 0.5F;
        d.health = mob.getHealth();
        d.type = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        d.goal = goal;
        d.data = new CompoundTag();
        mob.saveWithoutId(d.data);
        add(d);
        setDirty();
    }

    /** Mete hasta `amount` zombis de oleada en un frente. Devuelve cuántos cupieron. */
    int addWave(ServerLevel level, BlockPos hall, double angle, int distance, int amount) {
        RandomSource random = level.getRandom();
        Colony colony = Colony.get(level);
        int added = 0;
        for (int tries = 0; tries < amount * 3 && added < amount && count < MAX_DOTS; tries++) {
            double a = angle + (random.nextDouble() - 0.5) * 0.7; // frente de unos 40 grados
            double r = distance + random.nextInt(24) - 12;
            int x = (int) Math.floor(hall.getX() + Math.cos(a) * r);
            int z = (int) Math.floor(hall.getZ() + Math.sin(a) * r);
            if (!FronteraPaths.open(level, x, z) || colony.solidAt(x, z) != null) continue;
            Dot d = new Dot();
            d.x = x + 0.5F;
            d.z = z + 0.5F;
            d.type = BuiltInRegistries.ENTITY_TYPE
                    .getKey(RuinZombies.pick(random, FronteraPopulation.danger(x, z))).toString();
            d.health = (float) stat(d.type, Attributes.MAX_HEALTH, 20);
            d.goal = hall;
            d.wave = true;
            add(d);
            added++;
        }
        if (added > 0) setDirty();
        return added;
    }

    private void absorb(ServerLevel level, Mob mob) {
        Dot d = new Dot();
        d.x = (float) mob.getX();
        d.z = (float) mob.getZ();
        d.health = mob.getHealth();
        d.type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        d.goal = FronteraNoise.goalOf(mob, level.getGameTime());
        if (!FronteraHorde.isHorde(mob)) { // conserva nombre, atributos y a qué nido o ruina pertenece
            d.data = new CompoundTag();
            mob.saveWithoutId(d.data);
        }
        d.wave = mob.getPersistentData().getBoolean(Oleadas.TAG);
        if (d.wave || Nests.isAttacking(mob)) {
            for (Colony.Site s : Colony.get(level).sites()) {
                if (s.townHall()) d.goal = s.center();
            }
        }
        if (mob.getPersistentData().contains(HOME_X)) {
            d.hx = mob.getPersistentData().getInt(HOME_X);
            d.hz = mob.getPersistentData().getInt(HOME_Z);
        }
        // Si ya fue punto, recupera su identidad: las órdenes de ataque lo siguen.
        int id = mob.getPersistentData().getInt(ID);
        if (id > 0 && id <= sequence && mob.getUUID().equals(shown.get(id)) && !byId.containsKey(id)) d.id = id;
        add(d);
        shown.remove(d.id);
        hidden.put(mob.getUUID(), d.id);
        mob.discard();
    }

    /** Punto en el que se convirtió esa entidad, o 0. */
    public int idOf(UUID mob) {
        int id = hidden.getOrDefault(mob, 0);
        return byId.containsKey(id) ? id : 0;
    }

    /** Dónde está ese punto, o null si ya no es un punto. */
    public Vec3 position(int id) {
        Dot d = byId.get(id);
        return d == null ? null : new Vec3(d.x, FronteraField.GROUND, d.z);
    }

    /** La entidad en que se convirtió ese punto, o null. */
    public Mob entity(ServerLevel level, int id) {
        UUID uuid = shown.get(id);
        return uuid != null && level.getEntity(uuid) instanceof Mob mob && mob.isAlive() ? mob : null;
    }

    /** Zombis de ruina guardados como puntos cerca de ahí: cuentan para el límite de las oleadas. */
    int ruinDots(double x, double z, double range) {
        int n = 0;
        double rangeSq = range * range;
        int r = (int) Math.ceil(range / 16), cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                List<Dot> list = cells.get(ChunkPos.asLong(cx + dx, cz + dz));
                if (list == null) continue;
                for (Dot d : list) {
                    double ddx = d.x - x, ddz = d.z - z;
                    if (ddx * ddx + ddz * ddz < rangeSq
                            && d.data != null && persistent(d).getBoolean(RuinZombies.TAG)) n++;
                }
            }
        }
        return n;
    }

    private static CompoundTag persistent(Dot d) {
        return d.data.getCompound("NeoForgeData");
    }

    private static int nestOf(Dot d) {
        return d.data == null ? 0 : persistent(d).getInt(Nests.TAG);
    }

    /** El nido sale a atacar: sus puntos marchan a la ciudad. */
    void attackNest(int nest, BlockPos hall) {
        for (Dot d : byId.values()) {
            if (nestOf(d) != nest) continue;
            persistent(d).putBoolean(Nests.ATTACK, true);
            d.goal = hall;
        }
        setDirty();
    }

    /** Saca los puntos de nido lejos de todo jugador: vuelven a ser datos del nido. Devuelve {nido, x, z}. */
    List<int[]> retireNests(java.util.function.BiPredicate<Double, Double> far) {
        List<Dot> gone = new ArrayList<>();
        for (Dot d : byId.values()) {
            if (nestOf(d) != 0 && !persistent(d).getBoolean(Nests.ATTACK)
                    && far.test((double) d.x, (double) d.z)) gone.add(d);
        }
        List<int[]> out = new ArrayList<>();
        for (Dot d : gone) {
            out.add(new int[] {nestOf(d), (int) d.x, (int) d.z});
            remove(d);
        }
        return out;
    }

    private Mob restore(ServerLevel level, Dot d) {
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(d.type));
        if (type.isEmpty() || !(type.get().create(level) instanceof Mob mob)) return null;
        mob.load(d.data);
        int x = (int) Math.floor(d.x), z = (int) Math.floor(d.z);
        mob.moveTo(d.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), d.z, mob.getYRot(), 0);
        if (!level.noCollision(mob)) return null;
        mob.setPersistenceRequired(); // lejos del jugador no debe desaparecer
        mob.setNoAi(false);
        return level.addFreshEntity(mob) ? mob : null;
    }

    /** IA moderada: van al ruido, persiguen lo que tienen cerca y, si no, vagan de a ratos. */
    private void move(ServerLevel level, List<Vec3> sources, List<Vec3> targets) {
        RandomSource random = level.getRandom();
        Colony colony = Colony.get(level);
        Map<BlockPos, Integer> hits = new HashMap<>(); // golpes a edificios, sumados
        List<Dot> moved = new ArrayList<>(), lost = new ArrayList<>();
        BlockPos hall = Oleadas.hall(level);
        targetIndex.clear();
        for (Vec3 t : targets) targetIndex.add(t.x, t.z);
        double[] nearTarget = new double[3];
        for (var entry : cells.entrySet()) {
            ChunkPos c = new ChunkPos(entry.getKey());
            if (!near(sources, c.getMiddleBlockX(), c.getMiddleBlockZ(), ACTIVE)) continue;
            for (var it = entry.getValue().iterator(); it.hasNext(); ) {
                Dot d = it.next();
                // Entró mientras el lote estaba abierto (infectado o sin construir): sale sin golpear desde dentro.
                if (colony.solidAt((int) Math.floor(d.x), (int) Math.floor(d.z)) != null) {
                    expel(level, colony, d);
                    if (((int) Math.floor(d.x) >> 4) != c.x || ((int) Math.floor(d.z) >> 4) != c.z) {
                        it.remove();
                        count--;
                        moved.add(d);
                    }
                    continue;
                }
                // Quedó dentro de un bosque (partidas anteriores): los comunes desaparecen, los demás salen.
                if (FronteraPaths.forest(level, (int) Math.floor(d.x), (int) Math.floor(d.z))) {
                    if (d.data == null) {
                        lost.add(d);
                        continue;
                    }
                    expel(level, colony, d);
                    if (((int) Math.floor(d.x) >> 4) != c.x || ((int) Math.floor(d.z) >> 4) != c.z) {
                        it.remove();
                        count--;
                        moved.add(d);
                    }
                    continue;
                }
                double tx = 0, tz = 0, best = SENSE * SENSE;
                boolean marching = d.wave && hall != null; // solo la oleada va siempre al Ayuntamiento
                if (marching) d.goal = hall;
                else if (targetIndex.nearest(d.x, d.z, SENSE, nearTarget) >= 0) {
                    tx = nearTarget[0];
                    tz = nearTarget[1];
                    best = nearTarget[2];
                }
                if (best >= SENSE * SENSE && d.goal != null) {
                    tx = d.goal.getX() - d.x;
                    tz = d.goal.getZ() - d.z;
                    if (!marching && tx * tx + tz * tz < 64) {
                        d.hx = d.goal.getX();
                        d.hz = d.goal.getZ();
                        d.goal = null;
                    }
                }
                double len = Math.hypot(tx, tz);
                double step = SPEED * cachedStat(d.type, Attributes.MOVEMENT_SPEED, 0.23) / 0.23;
                if (len < 2) { // sin objetivo (o ya encima): vagabundeo
                    if (best < 4) continue;
                    if (random.nextInt(8) == 0) {
                        d.dx = random.nextInt(3) - 1;
                        d.dz = random.nextInt(3) - 1;
                    }
                    tx = d.dx;
                    tz = d.dz;
                    if (Math.hypot(d.hx - d.x, d.hz - d.z) > ROAM) { // se alejó: vuelve
                        tx = Math.signum(d.hx - d.x);
                        tz = Math.signum(d.hz - d.z);
                    }
                    len = Math.hypot(tx, tz);
                    step = 0.5;
                    if (len == 0) continue;
                }
                if (!marching && (best < SENSE * SENSE || d.goal != null)) { // con destino: rodea bosques y edificios
                    var way = FronteraPaths.step(level, d.x, d.z, d.x + tx, d.z + tz);
                    if (way.waiting()) continue;
                    double wx = way.x() - d.x, wz = way.z() - d.z, wl = Math.hypot(wx, wz);
                    if (wl > 0.1) {
                        tx = wx;
                        tz = wz;
                        len = wl;
                    }
                }
                float x = (float) (d.x + tx / len * step), z = (float) (d.z + tz / len * step);
                BlockPos next = colony.solidAt((int) Math.floor(x), (int) Math.floor(z));
                if (next != null) { // un edificio o muralla corta el paso: lo golpean
                    if (level.isLoaded(next)) {
                        hits.merge(next, (int) cachedStat(d.type, Attributes.ATTACK_DAMAGE, 3), Integer::sum);
                    }
                    d.stuck = 0; // golpear no es estar atascado
                    continue;
                }
                // Vagando no entran en la zona segura; solo las hordas que vienen a atacar.
                boolean barred = d.goal == null && colony.safe(x, z) && !colony.safe(d.x, d.z);
                if (barred || Plano.blocked(level, x, z) || !FronteraPaths.open(level, (int) Math.floor(x), (int) Math.floor(z))) {
                    d.dx = -d.dx;
                    d.dz = -d.dz;
                    if (d.goal != null && d.data == null) {
                        if (d.stuck == 0) d.stuck = level.getGameTime();
                        else if (level.getGameTime() - d.stuck >= 1200) {
                            if (d.wave) lost.add(d);
                            else { // no llega: desiste y se queda donde está
                                d.goal = null;
                                d.hx = (int) Math.floor(d.x);
                                d.hz = (int) Math.floor(d.z);
                                d.stuck = 0;
                            }
                        }
                    }
                    continue;
                }
                d.stuck = 0;
                boolean changed = ((int) Math.floor(x) >> 4) != c.x || ((int) Math.floor(z) >> 4) != c.z;
                d.x = x;
                d.z = z;
                if (changed) {
                    it.remove();
                    count--;
                    moved.add(d);
                }
            }
        }
        hits.forEach((pos, amount) -> colony.damage(level, pos, Math.min(30, amount)));
        moved.forEach(this::add);
        lost.forEach(this::remove);
        cells.values().removeIf(List::isEmpty);
    }

    /** Lleva el punto a la columna libre más cercana fuera de los edificios. */
    private static void expel(ServerLevel level, Colony colony, Dot d) {
        int x = (int) Math.floor(d.x), z = (int) Math.floor(d.z);
        for (int r = 1; r <= 48; r++) {
            double best = Double.MAX_VALUE;
            float bx = 0, bz = 0;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r || colony.solidAt(x + dx, z + dz) != null
                            || !FronteraPaths.open(level, x + dx, z + dz)) continue;
                    float px = x + dx + 0.5F, pz = z + dz + 0.5F;
                    double dist = (px - d.x) * (px - d.x) + (pz - d.z) * (pz - d.z);
                    if (dist < best) {
                        best = dist;
                        bx = px;
                        bz = pz;
                    }
                }
            }
            if (best < Double.MAX_VALUE) {
                d.x = bx;
                d.z = bz;
                return;
            }
        }
    }

    private void materialize(ServerLevel level, List<Vec3> eyes, List<SoldierEntity> soldiers) {
        if (eyes.isEmpty()) return;
        int budget = DotsRules.spawnBudget(PER_PASS, FronteraHorde.room());
        List<Vec3> front = soldiers.stream().map(Entity::position).toList();
        var order = new ArrayList<>(cells.entrySet().stream().filter(e -> { // solo lo mirado, primero el frente
            ChunkPos p = new ChunkPos(e.getKey());
            return near(eyes, p.getMiddleBlockX(), p.getMiddleBlockZ(), SHOW);
        }).toList());
        if (!front.isEmpty()) order.sort(java.util.Comparator.comparingDouble(e -> {
            ChunkPos p = new ChunkPos(e.getKey());
            double best = Double.MAX_VALUE;
            for (Vec3 s : front) {
                double dx = s.x - p.getMiddleBlockX(), dz = s.z - p.getMiddleBlockZ();
                best = Math.min(best, dx * dx + dz * dz);
            }
            return best;
        }));
        for (var entry : order) {
            if (budget <= 0) return;
            ChunkPos c = new ChunkPos(entry.getKey());
            if (!near(eyes, c.getMiddleBlockX(), c.getMiddleBlockZ(), SHOW)
                    || !level.isPositionEntityTicking(c.getMiddleBlockPosition(0))
                    || !level.areEntitiesLoaded(entry.getKey())) continue;
            for (var it = entry.getValue().iterator(); it.hasNext() && budget > 0; ) {
                Dot d = it.next();
                if (!near(eyes, d.x, d.z, SHOW) || !trackable(level, d.x, d.z, 0)) continue;
                int x = (int) Math.floor(d.x), z = (int) Math.floor(d.z);
                FronteraHorde.allowSpawn = true;
                Mob mob = d.data != null ? restore(level, d)
                        : FronteraHorde.spawn(level, x, z, FronteraPopulation.danger(x, z), d.type);
                FronteraHorde.allowSpawn = false;
                if (mob == null) { // sitio ocupado: prueba al lado el próximo segundo
                    d.x += level.getRandom().nextInt(5) - 2;
                    d.z += level.getRandom().nextInt(5) - 2;
                    continue;
                }
                mob.setHealth(Math.min(mob.getMaxHealth(), Math.max(1, d.health)));
                if (d.goal != null && !Nests.isNestMob(mob)) FronteraNoise.march(level, mob, d.goal);
                // La oleada no pierde su objetivo al pasar de punto a entidad.
                if (d.wave) {
                    mob.getPersistentData().putBoolean(Oleadas.TAG, true);
                    mob.getPersistentData().putBoolean(Nests.ATTACK, true);
                }
                mob.getPersistentData().putInt(ID, d.id);
                anchor(mob, d.hx, d.hz);
                shown.put(d.id, mob.getUUID());
                byId.remove(d.id);
                it.remove();
                count--;
                budget--;
            }
        }
    }

    boolean any(double x, double z, double range) {
        double rangeSq = range * range;
        int r = (int) Math.ceil(range / 16), cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                List<Dot> list = cells.get(ChunkPos.asLong(cx + dx, cz + dz));
                if (list == null) continue;
                for (Dot d : list) {
                    double ddx = d.x - x, ddz = d.z - z;
                    if (ddx * ddx + ddz * ddz < rangeSq) return true;
                }
            }
        }
        return false;
    }

    private List<Dot> around(double x, double z, double range) {
        List<Dot> out = new ArrayList<>();
        addAround(x, z, range, out);
        return out;
    }

    private void addAround(double x, double z, double range, Collection<Dot> out) {
        double rangeSq = range * range;
        int r = (int) Math.ceil(range / 16), cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                List<Dot> list = cells.get(ChunkPos.asLong(cx + dx, cz + dz));
                if (list == null) continue;
                for (Dot d : list) {
                    double ddx = d.x - x, ddz = d.z - z;
                    if (ddx * ddx + ddz * ddz < rangeSq) out.add(d);
                }
            }
        }
    }

    private int countAround(double x, double z, double range) {
        int n = 0;
        double rangeSq = range * range;
        int r = (int) Math.ceil(range / 16), cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                List<Dot> list = cells.get(ChunkPos.asLong(cx + dx, cz + dz));
                if (list == null) continue;
                for (Dot d : list) {
                    double ddx = d.x - x, ddz = d.z - z;
                    if (ddx * ddx + ddz * ddz < rangeSq) n++;
                }
            }
        }
        return n;
    }

    /** Soldados cargados y ballestas pelean contra los puntos, que no son entidades. */
    private void fight(ServerLevel level, List<SoldierEntity> soldiers) {
        for (SoldierEntity s : soldiers) {
            var kind = s.kind();
            boolean support = kind.attack == UnitKind.Attack.HEAL || kind.attack == UnitKind.Attack.REPAIR
                    || kind.attack == UnitKind.Attack.BUFF || kind.attack == UnitKind.Attack.BOMB;
            Dot focus = byId.get(s.huntDot());
            if (!support && (s.posture() != 2 || focus != null)) {
                int dps = kind.attack == UnitKind.Attack.GUN ? 8
                        : Math.max(1, Math.min(15, Math.round(kind.damage * 20 / Math.max(1, kind.cooldown))));
                double range = Math.max(3, Math.min(48, s.alcance())); // incluye la ventaja del edificio
                if (focus != null && Math.hypot(focus.x - s.getX(), focus.z - s.getZ()) <= range) {
                    s.strike(focus.x, focus.z);
                    float hit = Math.min(dps, focus.health); // primero el elegido; lo que sobra, al resto
                    focus.health -= hit;
                    dps -= (int) hit;
                    Vec3 seen = ground(level, focus.x, focus.z, s.getY());
                    s.firma(seen);
                    if (focus.health <= 0) {
                        CombatFx.send(level, CombatFx.Kind.DEATH_INFECTED, seen);
                        kill(level, focus);
                    } else CombatFx.send(level, CombatFx.Kind.HIT_INFECTED, seen, s.getEyePosition(), 0);
                }
                show(level, s, shoot(level, s.getX(), s.getZ(), range, dps));
            }
            if (s.shelterPos() != null) continue; // los atrincherados disparan, pero no los muerden
            float bite = 0;
            int attackers = 0;
            double sx = s.getX(), sz = s.getZ();
            int r = (int) Math.ceil(2.5 / 16), cx = (int) Math.floor(sx) >> 4, cz = (int) Math.floor(sz) >> 4;
            outer:
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    List<Dot> list = cells.get(ChunkPos.asLong(cx + dx, cz + dz));
                    if (list == null) continue;
                    for (Dot d : list) {
                        double ddx = d.x - sx, ddz = d.z - sz;
                        if (ddx * ddx + ddz * ddz >= 2.5 * 2.5) continue;
                        bite += (float) cachedStat(d.type, Attributes.ATTACK_DAMAGE, 3);
                        if (++attackers == 3) break outer;
                    }
                }
            }
            if (bite > 0) s.hurt(level.damageSources().generic(), bite);
        }
        for (var tower : Colony.get(level).ballistas()) {
            shoot(level, tower.getX(), tower.getZ(), 32, 10 * tower.getY());
        }
    }

    /** {x, z} del punto más cercano, o null. */
    double[] nearest(double x, double z, double range) {
        Dot best = null;
        double near = range * range;
        int r = (int) Math.ceil(range / 16), cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                List<Dot> list = cells.get(ChunkPos.asLong(cx + dx, cz + dz));
                if (list == null) continue;
                for (Dot d : list) {
                    double ddx = d.x - x, ddz = d.z - z;
                    double q = ddx * ddx + ddz * ddz;
                    if (q < near) {
                        near = q;
                        best = d;
                    }
                }
            }
        }
        return best == null ? null : new double[] {best.x, best.z};
    }

    /** {x, z, cuántos} del grupo más denso entre min y max, o null. */
    double[] cluster(double x, double z, double min, double max, double radius) {
        double[] best = null;
        for (List<Dot> list : cells.values()) {
            if (list.isEmpty()) continue;
            Dot d = list.get(0);
            double ddx = d.x - x, ddz = d.z - z;
            double q = ddx * ddx + ddz * ddz;
            if (q < min * min || q > max * max) continue;
            int n = countAround(d.x, d.z, radius);
            if (best == null || n > best[2]) best = new double[] {d.x, d.z, n};
        }
        return best;
    }

    /** Daño completo a cada punto dentro del radio. */
    void blast(ServerLevel level, double x, double z, double radius, float damage) {
        for (Dot d : around(x, z, radius)) {
            d.health -= damage;
            if (d.health <= 0) kill(level, d);
        }
        setDirty();
    }

    private static Vec3 ground(ServerLevel level, double x, double z, double fallback) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        double y = level.hasChunk(bx >> 4, bz >> 4)
                ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) : fallback;
        return new Vec3(x, y + 1, z);
    }

    /** Lo que antes era daño invisible: el soldado encara, anima, dispara y el punto sangra o cae. */
    private void show(ServerLevel level, SoldierEntity s, List<Dot> hits) {
        if (hits.isEmpty()) return;
        Dot first = hits.get(0);
        Vec3 at = ground(level, first.x, first.z, s.getY());
        s.strike(first.x, first.z);
        if (s.kind().attack == UnitKind.Attack.GUN) {
            CombatFx.send(level, CombatFx.Kind.SHOT, s.getEyePosition(), at, s.kind().ordinal());
        } else {
            s.firma(at);
        }
        int shown = 0;
        for (Dot d : hits) {
            Vec3 p = ground(level, d.x, d.z, s.getY());
            if (d.health <= 0) CombatFx.send(level, CombatFx.Kind.DEATH_INFECTED, p);
            else CombatFx.send(level, CombatFx.Kind.HIT_INFECTED, p, s.getEyePosition(), 0);
            if (++shown == 2) break; // CombatFx tiene un tope por tick
        }
    }

    private List<Dot> shoot(ServerLevel level, double x, double z, double range, int dps) {
        List<Dot> hits = new ArrayList<>();
        List<Dot> close = around(x, z, range);
        close.sort(java.util.Comparator.comparingDouble(d -> (d.x - x) * (d.x - x) + (d.z - z) * (d.z - z)));
        float damage = dps;
        for (Dot d : close) {
            if (damage <= 0) break;
            float hit = Math.min(damage, d.health);
            d.health -= hit;
            damage -= hit;
            hits.add(d);
            if (d.health <= 0) kill(level, d);
        }
        return hits;
    }

    private void kill(ServerLevel level, Dot d) {
        int nest = nestOf(d);
        remove(d);
        if (nest != 0) Nests.get(level).died(level, nest);
    }

    private void remove(Dot d) {
        byId.remove(d.id);
        List<Dot> list = cells.get(ChunkPos.asLong((int) Math.floor(d.x) >> 4, (int) Math.floor(d.z) >> 4));
        if (list != null && list.remove(d)) count--;
        else for (List<Dot> other : cells.values()) { // se movió sin cambiar de casilla
            if (other.remove(d)) {
                count--;
                return;
            }
        }
    }

    /** Una unidad virtual dispara a los puntos cercanos. Devuelve el peligro (0 a 1) o -1 si no hay. */
    public float assault(ServerLevel level, double x, double z, int dps) {
        if (!any(x, z, 16)) return -1;
        shoot(level, x, z, 16, dps);
        setDirty();
        return Math.min(1, countAround(x, z, 4) / 6F);
    }

    /** Gente que se transforma: sale por los bordes del lote. */
    void outbreak(BlockPos corner, int side, int people) {
        for (int i = 0; i < people; i++) {
            double along = (i + 0.5) / people * 4;
            int edge = (int) along;
            float t = (float) ((along - edge) * side);
            Dot d = new Dot();
            d.type = "minecraft:zombie";
            d.x = corner.getX() + (edge == 0 ? t : edge == 1 ? side + 1 : edge == 2 ? side - t : -1);
            d.z = corner.getZ() + (edge == 0 ? -1 : edge == 1 ? t : edge == 2 ? side + 1 : side - t);
            add(d);
        }
        setDirty();
    }

    /** Un ruido fuerte: los puntos cercanos marchan hacia él. */
    int call(BlockPos source, double radius, int max) {
        int called = 0;
        double x = source.getX(), z = source.getZ(), rangeSq = radius * radius;
        int r = (int) Math.ceil(radius / 16), cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        outer:
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                List<Dot> list = cells.get(ChunkPos.asLong(cx + dx, cz + dz));
                if (list == null) continue;
                for (Dot d : list) {
                    double ddx = d.x - x, ddz = d.z - z;
                    if (ddx * ddx + ddz * ddz >= rangeSq) continue;
                    if (d.wave || d.goal != null) continue;
                    if (max-- <= 0) break outer;
                    d.goal = source.immutable();
                    called++;
                }
            }
        }
        setDirty();
        return called;
    }

    private void send(ServerLevel level, List<Vec3> sources) {
        var players = level.players();
        if (players.isEmpty()) return;
        // Lo visible es igual para todos los jugadores: se calcula una vez por tick.
        Set<Dot> visible = new java.util.LinkedHashSet<>();
        List<Vec3> around = new ArrayList<>();
        for (ServerPlayer p : players) { // primero lo que mira la cámara RTS
            long[] w = WATCH.get(p.getUUID());
            if (w != null && w[2] > level.getGameTime()) around.add(new Vec3(w[0], 0, w[1]));
        }
        around.addAll(sources);
        for (Vec3 at : around) {
            if (visible.size() >= MAX_SENT) break;
            addAround(at.x, at.z, 48, visible);
        }
        int[] out = new int[visible.size() * 4];
        int n = 0;
        for (Dot d : visible) {
            out[n++] = (int) d.x;
            out[n++] = (int) d.z;
            out[n++] = look(d.type);
            out[n++] = d.id;
        }
        Dots packet = new Dots(out);
        for (ServerPlayer p : players) PacketDistributor.sendToPlayer(p, packet);
    }

    /** En primera persona se mandan todos los puntos a la distancia de visión, en todas las direcciones. */
    private void sendFar(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            long[] w = WATCH.get(p.getUUID());
            List<Dot> list = new ArrayList<>();
            boolean rts = w != null && w[2] > level.getGameTime();
            if (!rts || w[3] == 1) { // primera persona, o cámara RTS cercana
                int chunks = Math.min(p.requestedViewDistance(), level.getServer().getPlayerList().getViewDistance());
                double x = rts ? w[0] : p.getX(), z = rts ? w[1] : p.getZ();
                list = around(x, z, rts ? SHOW : chunks * 16);
                list.sort(java.util.Comparator.comparingDouble(d -> (d.x - x) * (d.x - x) + (d.z - z) * (d.z - z)));
            }
            int size = Math.min(MAX_FAR, list.size());
            int[] out = new int[size * 4];
            for (int i = 0; i < size; i++) {
                Dot d = list.get(i);
                out[i * 4] = d.id;
                out[i * 4 + 1] = Math.round(d.x * 16);
                out[i * 4 + 2] = Math.round(d.z * 16);
                out[i * 4 + 3] = BuiltInRegistries.ENTITY_TYPE.getId(
                        BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(
                                d.type.isEmpty() ? "minecraft:zombie" : d.type)));
            }
            PacketDistributor.sendToPlayer(p, new Far(out));
        }
    }

    // ---------- Red ----------
    public record Far(int[] data) implements CustomPacketPayload {
        public static final Type<Far> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "puntos_lejanos"));
        static final StreamCodec<RegistryFriendlyByteBuf, Far> CODEC = StreamCodec.of(
                (buf, f) -> buf.writeVarIntArray(f.data),
                buf -> new Far(buf.readVarIntArray()));

        @Override
        public Type<Far> type() {
            return TYPE;
        }
    }

    public record Watch(int x, int z, boolean close) implements CustomPacketPayload {
        public static final Type<Watch> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "mirar"));
        static final StreamCodec<RegistryFriendlyByteBuf, Watch> CODEC = StreamCodec.of(
                (buf, w) -> {
                    buf.writeInt(w.x);
                    buf.writeInt(w.z);
                    buf.writeBoolean(w.close);
                },
                buf -> new Watch(buf.readInt(), buf.readInt(), buf.readBoolean()));

        @Override
        public Type<Watch> type() {
            return TYPE;
        }
    }

    public record Dots(int[] xz) implements CustomPacketPayload {
        public static final Type<Dots> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "puntos"));
        static final StreamCodec<RegistryFriendlyByteBuf, Dots> CODEC = StreamCodec.of(
                (buf, d) -> buf.writeVarIntArray(d.xz),
                buf -> new Dots(buf.readVarIntArray()));

        @Override
        public Type<Dots> type() {
            return TYPE;
        }
    }

    static void payloads(PayloadRegistrar registrar) {
        registrar.playToServer(Watch.TYPE, Watch.CODEC, (payload, context) -> context.enqueueWork(() ->
                WATCH.put(context.player().getUUID(),
                        new long[] {payload.x(), payload.z(), context.player().level().getGameTime() + 60,
                                payload.close() ? 1 : 0})));
        registrar.playToClient(Far.TYPE, Far.CODEC,
                (payload, context) -> context.enqueueWork(() -> far = payload.data()));
        registrar.playToClient(Dots.TYPE, Dots.CODEC,
                (payload, context) -> context.enqueueWork(() -> seen = payload.xz()));
    }

    private static boolean hasMutants() {
        return net.neoforged.fml.ModList.get().isLoaded("mutantszombies");
    }

    // ---------- Guardado ----------
    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        List<String> types = new ArrayList<>();
        Map<String, Integer> typeIds = new HashMap<>();
        int[] data = new int[count * 6];
        int i = 0;
        ListTag special = new ListTag();
        List<Integer> wave = new ArrayList<>(); // cuáles son de una oleada
        for (List<Dot> list : cells.values()) {
            for (Dot d : list) {
                Integer typeId = typeIds.get(d.type);
                if (typeId == null) {
                    typeId = types.size();
                    typeIds.put(d.type, typeId);
                    types.add(d.type);
                }
                if (d.data != null) {
                    CompoundTag e = new CompoundTag();
                    e.putInt("i", i / 6);
                    e.put("e", d.data);
                    special.add(e);
                }
                if (d.wave) wave.add(i / 6);
                data[i++] = Float.floatToIntBits(d.x);
                data[i++] = Float.floatToIntBits(d.z);
                data[i++] = Float.floatToIntBits(d.health);
                data[i++] = typeId;
                data[i++] = d.goal == null ? Integer.MIN_VALUE : d.goal.getX();
                data[i++] = d.goal == null ? 0 : d.goal.getZ();
            }
        }
        ListTag names = new ListTag();
        types.forEach(t -> names.add(StringTag.valueOf(t)));
        tag.putInt("version", POPULATION);
        tag.putBoolean("mutants", hasMutants());
        tag.putLong("cleared", cleared);
        tag.put("types", names);
        tag.put("special", special);
        tag.putIntArray("dots", data);
        tag.putIntArray("wave", wave);
        int[] homes = new int[count * 2];
        int h = 0;
        for (List<Dot> list : cells.values()) {
            for (Dot d : list) {
                homes[h++] = d.hx;
                homes[h++] = d.hz;
            }
        }
        tag.putIntArray("homes", homes);
        tag.putLongArray("done", done.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }

    private static FronteraDots load(CompoundTag tag, HolderLookup.Provider registries) {
        FronteraDots dots = new FronteraDots();
        ListTag names = tag.getList("types", Tag.TAG_STRING);
        int[] data = tag.getIntArray("dots");
        Map<Integer, CompoundTag> special = new HashMap<>();
        for (Tag t : tag.getList("special", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            special.put(e.getInt("i"), e.getCompound("e"));
        }
        Set<Integer> wave = new HashSet<>();
        for (int i : tag.getIntArray("wave")) wave.add(i);
        // Partidas guardadas antes: todos tenían de destino el Ayuntamiento; los comunes lo olvidan.
        boolean oldGoals = !tag.contains("wave");
        for (int i = 0; i + 5 < data.length; i += 6) {
            Dot d = new Dot();
            d.x = Float.intBitsToFloat(data[i]);
            d.z = Float.intBitsToFloat(data[i + 1]);
            d.health = Float.intBitsToFloat(data[i + 2]);
            d.type = names.getString(data[i + 3]);
            if (data[i + 4] != Integer.MIN_VALUE) d.goal = new BlockPos(data[i + 4], FronteraField.GROUND, data[i + 5]);
            d.data = special.get(i / 6);
            d.wave = wave.contains(i / 6);
            if (oldGoals && d.data == null) d.goal = null;
            int[] homes = tag.getIntArray("homes");
            if (i / 3 + 1 < homes.length) {
                d.hx = homes[i / 3];
                d.hz = homes[i / 3 + 1];
            }
            // Los comunes de la población desperdigada se quitan; las zonas los reemplazan.
            if (tag.getInt("version") < 3 && d.data == null && !d.wave) continue;
            dots.add(d);
        }
        if (tag.contains("cleared")) dots.cleared = tag.getLong("cleared");
        // Los puntos creados sin el mod de mutantes (o cuando salían muy pocos) se vuelven a sortear una vez.
        if (hasMutants() && !tag.getBoolean("mutants")) {
            RandomSource random = RandomSource.create();
            for (Dot d : dots.byId.values()) {
                if (d.data != null || !d.type.equals("minecraft:zombie")) continue;
                var kind = RuinZombies.pick(random, FronteraPopulation.danger((int) d.x, (int) d.z));
                if (kind == EntityType.ZOMBIE) continue;
                d.type = BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString();
                d.health = (float) stat(d.type, Attributes.MAX_HEALTH, 20);
            }
            dots.setDirty();
        }
        // Si cambió la población, los chunks ya visitados se vuelven a llenar una sola vez.
        if (tag.getInt("version") >= POPULATION) {
            for (long c : tag.getLongArray("done")) dots.done.add(c);
        }
        return dots;
    }
}
