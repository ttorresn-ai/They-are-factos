package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.ai.AiData;
import com.ejemplo.rtscolony.ai.AiService;
import com.ejemplo.rtscolony.ai.Structures;
import com.ejemplo.rtscolony.sbw.SwBridge;
import com.ejemplo.rtscolony.sbw.SwNet;
import com.ejemplo.rtscolony.sbw.SwProduct;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ciudad sobre una cuadrícula de 15x15. El origen y la altura los fija el Ayuntamiento.
 * Una colonia por mundo, solo en el Overworld.
 */
public class Colony extends SavedData {
    private static final int CELL = BuildingType.CELL;
    private static final int BASE_STORAGE = 100_000;
    private static final int PLANT_STORAGE = 200_000;
    private static final int TOWN_HALL_OUTPUT = 40; // FE/t gratis para arrancar
    private static final int PLANT_OUTPUT = 120; // FE/t por nivel, sin combustible ni otros mods
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final int[][] LAMP_COLUMNS = {
            {7, 1}, {7, 2}, {7, 12}, {7, 13}, {1, 7}, {2, 7}, {12, 7}, {13, 7},
            {1, 1}, {13, 1}, {1, 13}, {13, 13}};

    private static final class Building {
        final BuildingType type;
        final int cx, cz;
        final Rotation rotation;
        int style;      // variante de casa
        int level = 1;
        int layer; // siguiente capa por construir
        boolean complete;
        boolean renovating; // se reemplaza una versión anterior (incluye el aire)
        boolean infected;
        int biomass, frozen, cure; // purga de un edificio infectado
        int health, defense;
        UUID anchor;
        int[] spent;        // recursos pagados, como Economy.Resource; null en partidas anteriores
        String arms = "ew"; // murallas: salidas; puertas: eje
        boolean closed;     // puertas
        boolean swept;      // puertas: ya se vació lo que hubiera antes en el lote
        SwProduct order;    // vehículo en fabricación
        int orderLeft;      // segundos que faltan
        UUID buyer;

        Building(BuildingType type, int cx, int cz, Rotation rotation) {
            this.type = type;
            this.cx = cx;
            this.cz = cz;
            this.rotation = rotation;
        }

        boolean usable() {
            return !infected && (complete || renovating);
        }

        int maxHealth() {
            return type.baseHealth() * level;
        }

        int maxDefense() {
            return type.baseDefense() * level;
        }

        void restore() {
            health = maxHealth();
            defense = maxDefense();
        }

        String templateName() {
            String name = type.isDefensive() || type == BuildingType.RUNWAY
                    ? type.template + "_" + arms + "_" + level
                    : type.templateName(style, level);
            return name + (infected && type != BuildingType.SHELTER ? "_inf" : "");
        }
    }

    private record Cell(int x, int z) {}

    private static final int CLEAR_SLICE = 5;  // capas que derriba cada paso de limpieza
    private static final int CLEAR_BLASTS = 4; // máximo de explosiones por paso, entre todas las limpiezas
    private static final int RESOURCES = Economy.Resource.values().length;

    /** Limpieza en curso: from es la esquina a nivel del suelo. */
    private static final class Clearing {
        final BlockPos from;
        int side = CELL; // los edificios de CityWorld ocupan 16x16
        int layer, stoneRest, leaves; // layer: capa más alta que falta

        Clearing(BlockPos from) {
            this.from = from;
        }
    }

    /** Lugar al que acuden los civiles. */
    private record Work(BlockPos from, int side) {
        BlockPos center() {
            return from.offset(side / 2, 0, side / 2);
        }
    }

    /** Demolición en curso: cae desde arriba, por tramos. */
    private static final class Demolition {
        final BlockPos from;
        final int side;
        int layer;

        Demolition(BlockPos from, int side, int layer) {
            this.from = from;
            this.side = side;
            this.layer = layer;
        }
    }

    private final List<Demolition> demolitions = new ArrayList<>();
    private final List<Clearing> clearings = new ArrayList<>();
    private final Map<Work, Long> recent = new HashMap<>(); // obras instantáneas (calles, postes)

    private final Map<String, StructureTemplate> planCache = new HashMap<>();

    private int wood = 400, stone = 600, food = 100, gold = 0;
    private int iron, coal, copper, diamond;
    private int population, cycleSeconds;
    private final Garrison garrison = new Garrison();
    private int rescued; // sobrevivientes acogidos; lo guarda Ruins
    private final Map<Cell, int[]> surveys = new HashMap<>(); // conteo de terreno por módulo
    private int surveyCursor;
    private long day = -1;   // último día de Minecraft cobrado
    private boolean unpaid;  // no alcanzó el oro: producción a la mitad hasta el próximo cobro
    private int coalPower; // FE/t de las carboneras con obreros y carbón
    private int timer = 0;
    private long researched; // máscara de bits de Research
    private final Defenses defenses = new Defenses();
    private Research studying;
    private int studiedPoints; // centésimas de segundo base de investigación (100 = 1 s)
    private int schoolBonus;   // % de velocidad de la mejor Escuela con obreros (se recalcula cada segundo)
    private BlockPos origin; // null hasta fundar la ciudad
    private final List<Building> buildings = new ArrayList<>();
    private final Map<Cell, Boolean> roads = new HashMap<>(); // valor: tiene paso peatonal
    private final List<UUID> civils = new ArrayList<>();
    private final Map<Cell, BuildingType> poles = new HashMap<>();
    private int energy = BASE_STORAGE; // FE almacenada

    public static Colony get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Colony::new, Colony::load), "rtscolony_grid");
    }

    private static Colony load(CompoundTag tag, HolderLookup.Provider registries) {
        Colony c = new Colony();
        c.wood = tag.getInt("wood");
        c.stone = tag.getInt("stone");
        c.food = tag.getInt("food");
        c.gold = tag.getInt("gold");
        c.iron = tag.getInt("iron");
        c.coal = tag.getInt("coal");
        c.copper = tag.getInt("copper");
        c.diamond = tag.getInt("diamond");
        c.population = tag.contains("population") ? tag.getInt("population") : tag.getList("civils", Tag.TAG_COMPOUND).size();
        c.cycleSeconds = tag.getInt("cycle");
        c.day = tag.contains("day") ? tag.getLong("day") : -1;
        c.unpaid = tag.getBoolean("unpaid");
        for (Tag t : tag.getList("surveys", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            int[] count = e.getIntArray("count");
            if (count.length == Economy.Terrain.values().length) c.surveys.put(new Cell(e.getInt("x"), e.getInt("z")), count);
        }
        c.garrison.load(tag.getCompound("garrison"));
        // Las partidas anteriores lo guardaron como int: sin esto, el bit 31 se extendería a los nuevos.
        c.researched = Research.migrate(tag.contains("researched", Tag.TAG_INT)
                ? tag.getInt("researched") & 0xFFFFFFFFL : tag.getLong("researched"));
        if (tag.hasUUID("mayor")) c.officials[0] = tag.getUUID("mayor");
        if (tag.hasUUID("commander")) c.officials[1] = tag.getUUID("commander");
        tag.getList("events", Tag.TAG_STRING).forEach(t -> c.events.add(t.getAsString()));
        tag.getList("notes", Tag.TAG_STRING).forEach(t -> c.notes.add(t.getAsString()));
        if (tag.contains("studying")) c.studying = Research.saved(tag.getString("studying"));
        c.studiedPoints = tag.contains("studiedPts")
                ? tag.getInt("studiedPts") : Services.migrateStudyPoints(tag.getInt("studied"));
        if (tag.contains("energy")) c.energy = tag.getInt("energy");
        for (Tag t : tag.getList("poles", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            c.poles.put(new Cell(e.getInt("x"), e.getInt("z")), BuildingType.valueOf(e.getString("type")));
        }
        if (tag.contains("origin")) c.origin = BlockPos.of(tag.getLong("origin"));
        for (Tag t : tag.getList("buildings", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Building b = new Building(BuildingType.valueOf(e.getString("type")),
                    e.getInt("x"), e.getInt("z"), Rotation.valueOf(e.getString("rotation")));
            b.layer = e.getInt("layer");
            b.style = e.getInt("style");
            b.level = e.getInt("level");
            b.complete = e.getBoolean("complete");
            b.renovating = e.getBoolean("renovating");
            b.infected = e.getBoolean("infected");
            b.biomass = e.contains("biomass") ? e.getInt("biomass") : b.infected ? biomassOf(b) : 0;
            b.cure = e.getInt("cure");
            b.health = e.getInt("health");
            b.defense = e.getInt("defense");
            if (e.hasUUID("anchor")) b.anchor = e.getUUID("anchor");
            if (e.contains("arms")) b.arms = e.getString("arms");
            if (e.getIntArray("spent").length == RESOURCES) b.spent = e.getIntArray("spent");
            b.closed = e.getBoolean("closed");
            b.swept = e.getBoolean("swept");
            if (!b.type.hasDefense()) { // partidas anteriores: la defensa pasa a ser vida
                if (b.health > 0) b.health = Math.min(b.maxHealth(), b.health + b.defense);
                b.defense = 0;
                if (b.infected) {
                    b.infected = false;
                    b.biomass = b.frozen = b.cure = 0;
                    b.layer = 1;
                    b.complete = false;
                    b.renovating = true;
                }
            }
            // La torre pasó de 300 a 800 de vida por nivel: las ya construidas suben igual.
            if (b.type == BuildingType.TOWER && b.health > 0 && !e.getBoolean("tower800")) {
                b.health = Math.min(b.maxHealth(), b.health + 500 * b.level);
            }
            if (b.type == BuildingType.GATE && !b.swept) { // puertas que quedaron tapiadas
                b.layer = 0;
                b.complete = false;
                b.renovating = true;
            }
            if (e.contains("order")) {
                for (SwProduct p : SwProduct.values()) {
                    if (p.name().equals(e.getString("order"))) b.order = p;
                }
                b.orderLeft = e.getInt("orderLeft");
                if (e.hasUUID("buyer")) b.buyer = e.getUUID("buyer");
            }
            c.buildings.add(b);
        }
        for (Tag t : tag.getList("roads", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            c.roads.put(new Cell(e.getInt("x"), e.getInt("z")), e.getBoolean("crosswalk"));
        }
        for (Tag t : tag.getList("clearings", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Clearing job = new Clearing(BlockPos.of(e.getLong("from")));
            job.layer = e.getInt("layer");
            if (e.contains("side")) job.side = e.getInt("side");
            job.stoneRest = e.getInt("stone");
            job.leaves = e.getInt("leaves");
            c.clearings.add(job);
        }
        c.transit.load(tag.getCompound("transit"));
        for (Tag t : tag.getList("demolitions", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            c.demolitions.add(new Demolition(BlockPos.of(e.getLong("from")), e.getInt("side"), e.getInt("layer")));
        }
        for (Tag t : tag.getList("civils", Tag.TAG_COMPOUND)) {
            c.civils.add(((CompoundTag) t).getUUID("id"));
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("garrison", garrison.save());
        tag.putLong("researched", researched);
        if (officials[0] != null) tag.putUUID("mayor", officials[0]);
        if (officials[1] != null) tag.putUUID("commander", officials[1]);
        ListTag eventList = new ListTag(), noteList = new ListTag();
        events.forEach(e -> eventList.add(net.minecraft.nbt.StringTag.valueOf(e)));
        notes.forEach(e -> noteList.add(net.minecraft.nbt.StringTag.valueOf(e)));
        tag.put("events", eventList);
        tag.put("notes", noteList);
        if (studying != null) tag.putString("studying", studying.name());
        tag.putInt("studiedPts", studiedPoints);
        tag.putInt("studied", Services.studiedSeconds(studiedPoints)); // compatible con versiones anteriores
        tag.putInt("wood", wood);
        tag.putInt("stone", stone);
        tag.putInt("food", food);
        tag.putInt("gold", gold);
        tag.putInt("iron", iron);
        tag.putInt("coal", coal);
        tag.putInt("copper", copper);
        tag.putInt("diamond", diamond);
        tag.putInt("population", population);
        tag.putInt("cycle", cycleSeconds);
        tag.putLong("day", day);
        tag.putBoolean("unpaid", unpaid);
        ListTag ground = new ListTag();
        surveys.forEach((cell, count) -> {
            CompoundTag e = new CompoundTag();
            e.putInt("x", cell.x());
            e.putInt("z", cell.z());
            e.putIntArray("count", count);
            ground.add(e);
        });
        tag.put("surveys", ground);
        if (origin != null) tag.putLong("origin", origin.asLong());
        ListTag list = new ListTag();
        for (Building b : buildings) {
            CompoundTag e = new CompoundTag();
            e.putString("type", b.type.name());
            e.putInt("x", b.cx);
            e.putInt("z", b.cz);
            e.putString("rotation", b.rotation.name());
            e.putInt("layer", b.layer);
            e.putInt("style", b.style);
            e.putInt("level", b.level);
            e.putBoolean("complete", b.complete);
            e.putBoolean("renovating", b.renovating);
            e.putBoolean("infected", b.infected);
            e.putInt("biomass", b.biomass);
            e.putInt("cure", b.cure);
            e.putInt("health", b.health);
            e.putInt("defense", b.defense);
            if (b.anchor != null) e.putUUID("anchor", b.anchor);
            e.putString("arms", b.arms);
            if (b.spent != null) e.putIntArray("spent", b.spent.clone());
            e.putBoolean("closed", b.closed);
            e.putBoolean("swept", b.swept);
            e.putBoolean("tower800", true);
            if (b.order != null) {
                e.putString("order", b.order.name());
                e.putInt("orderLeft", b.orderLeft);
                if (b.buyer != null) e.putUUID("buyer", b.buyer);
            }
            list.add(e);
        }
        tag.put("buildings", list);
        ListTag streets = new ListTag();
        roads.forEach((cell, crosswalk) -> {
            CompoundTag e = new CompoundTag();
            e.putInt("x", cell.x());
            e.putInt("z", cell.z());
            e.putBoolean("crosswalk", crosswalk);
            streets.add(e);
        });
        tag.put("roads", streets);
        ListTag ids = new ListTag();
        for (UUID id : civils) {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            ids.add(e);
        }
        tag.put("civils", ids);
        ListTag jobs = new ListTag();
        for (Clearing job : clearings) {
            CompoundTag e = new CompoundTag();
            e.putLong("from", job.from.asLong());
            e.putInt("layer", job.layer);
            e.putInt("side", job.side);
            e.putInt("stone", job.stoneRest);
            e.putInt("leaves", job.leaves);
            jobs.add(e);
        }
        tag.put("clearings", jobs);
        ListTag falling = new ListTag();
        for (Demolition job : demolitions) {
            CompoundTag e = new CompoundTag();
            e.putLong("from", job.from.asLong());
            e.putInt("side", job.side);
            e.putInt("layer", job.layer);
            falling.add(e);
        }
        tag.put("demolitions", falling);
        tag.putInt("energy", energy);
        tag.put("transit", transit.save());
        ListTag posts = new ListTag();
        poles.forEach((cell, type) -> {
            CompoundTag e = new CompoundTag();
            e.putInt("x", cell.x());
            e.putInt("z", cell.z());
            e.putString("type", type.name());
            posts.add(e);
        });
        tag.put("poles", posts);
        return tag;
    }

    private final Transit transit = new Transit();

    private final Transit.Ground ground = new Transit.Ground() {
        @Override
        public BlockPos corner(int cx, int cz) {
            return Colony.this.corner(cx, cz);
        }

        @Override
        public boolean surfaceTaken(int cx, int cz) {
            return occupied(cx, cz) || poles.containsKey(new Cell(cx, cz));
        }

        @Override
        public boolean clearSurface(ServerLevel level, BlockPos from) {
            return isClear(level, from, CELL, 7, false);
        }
    };

    private BlockPos corner(int cx, int cz) {
        return origin.offset(cx * CELL, 0, cz * CELL);
    }

    private boolean occupied(int cx, int cz) {
        if (roads.containsKey(new Cell(cx, cz))) return true;
        if (transit.takesSurface(new Transit.Cell(cx, cz))) return true;
        if (origin != null && demolitions.stream().anyMatch(job -> overlaps(job.from, job.side, corner(cx, cz), CELL))) {
            return true;
        }
        return buildings.stream().anyMatch(b -> cx >= b.cx && cx < b.cx + b.type.size
                && cz >= b.cz && cz < b.cz + b.type.size);
    }

    private StructureTemplate template(ServerLevel level, String name) {
        if (name.startsWith("diseno_")) return planCache.computeIfAbsent(name, n -> Structures.template(level, n));
        return level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, name))
                .orElseThrow(() -> new IllegalStateException("Falta la estructura " + name));
    }

    /** El suelo debe ser sólido y plano, y el espacio de encima estar libre. */
    private boolean isClear(ServerLevel level, BlockPos from, int side, int height, boolean keepPole) {
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) return false;
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                BlockPos ground = from.offset(x, 0, z);
                if (level.getBlockState(ground).canBeReplaced() || level.getBlockEntity(ground) != null) {
                    return false;
                }
                if (keepPole && x < 3 && z == 0) continue;
                for (int y = 1; y < height; y++) {
                    BlockState above = level.getBlockState(ground.above(y));
                    if (!above.canBeReplaced() && !ClearRules.isVegetation(above)) return false;
                }
            }
        }
        // Quita hierba, nieve y agua superficial antes de construir.
        for (BlockPos p : BlockPos.betweenClosed(from.above(), from.offset(side - 1, height - 1, side - 1))) {
            if (keepPole && p.getX() - from.getX() < 3 && p.getZ() == from.getZ()) continue;
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        return true;
    }

    /** Valida y paga. Devuelve el mensaje para el jugador. */
    public String place(ServerLevel level, BuildingType type, BlockPos clicked) {
        return place(level, type, clicked, null);
    }

    /** plan: solo para los edificios diseñados por la IA. */
    public String place(ServerLevel level, BuildingType type, BlockPos clicked, AiData.Plan plan) {
        if (type == BuildingType.CLEAR) return startClearing(level, clicked);
        if (type.isDesign() != (plan != null)) return "Elige un plano de la pestaña Planos";
        int woodCost = plan == null ? type.wood : plan.wood();
        int stoneCost = plan == null ? type.stone : plan.stone();
        if (origin == null && type != BuildingType.TOWN_HALL) return "Primero coloca el Ayuntamiento";
        // Si se demolió, se puede volver a levantar en cualquier lote libre de la cuadrícula.
        if (type == BuildingType.TOWN_HALL && buildings.stream().anyMatch(b -> b.type == BuildingType.TOWN_HALL)) {
            return "Ya tienes un Ayuntamiento";
        }
        if (type == BuildingType.PLANNING && buildings.stream().anyMatch(b -> b.type == BuildingType.PLANNING)) {
            return "Ya tienes una Sala de mando";
        }
        if (type == BuildingType.DEMOLISH) return demolish(level, clicked);
        if (type == BuildingType.UPGRADE) return upgrade(level, clicked);
        if (type == BuildingType.REPAIR) return repair(clicked);
        if (type == BuildingType.TOGGLE) return toggleGate(level, clicked);
        if (type.isWarfare() && !SwBridge.available()) return "Falta Superb Warfare";
        if (type == BuildingType.WAR_LAB && !hasActive(BuildingType.LABORATORY)) {
            return "Necesitas un Laboratorio activo";
        }
        if (type == BuildingType.ARSENAL && !hasActive(BuildingType.WAR_LAB)) {
            return "Necesitas un Laboratorio de guerra activo";
        }
        if (!has(type.requires())) {
            return "Investiga " + type.requires().label + " en el " + type.requires().lab().label;
        }
        if (wood < woodCost || stone < stoneCost) return "Recursos insuficientes";
        int[] extra = Economy.extraCost(type);
        int[] stock = stock();
        for (Economy.Resource r : Economy.Resource.values()) {
            if (stock[r.ordinal()] < extra[r.ordinal()]) return "Falta " + r.label + ": " + extra[r.ordinal()];
        }

        BlockPos ground = ClearRules.ground(level, clicked, false);
        int cx = origin == null ? 0 : Math.floorDiv(clicked.getX() - origin.getX(), CELL);
        int cz = origin == null ? 0 : Math.floorDiv(clicked.getZ() - origin.getZ(), CELL);
        if (type.isTransit()) {
            return placeTransit(level, type, new Transit.Cell(cx, cz));
        }

        if (type == BuildingType.CROSSWALK) {
            Cell cell = new Cell(cx, cz);
            if (!roads.containsKey(cell)) return "El paso peatonal va sobre una calle";
            String arms = arms(cell);
            if (!arms.equals("ns") && !arms.equals("ew")) return "Solo en tramos rectos";
            roads.put(cell, !roads.get(cell));
            paintRoad(level, cell);
            setDirty();
            return "Paso peatonal actualizado";
        }

        BlockPos target = origin == null ? ground : corner(cx, cz);
        if (beingCleared(target, type.size * CELL)) return "Aún se está limpiando ahí";

        if (type.isPole()) return placePole(level, type, new Cell(cx, cz), ground);
        if (origin != null && type != BuildingType.TOWN_HALL && type != BuildingType.RUNWAY) {
            Grid grid = grid();
            for (int x = 0; x < type.size; x++) {
                for (int z = 0; z < type.size; z++) {
                    if (!grid.covered().contains(new Cell(cx + x, cz + z))) {
                        return "Sin electricidad: extiende la red con postes";
                    }
                }
            }
            if (blackout() && type != BuildingType.PLANT && type != BuildingType.MILL
                    && type != BuildingType.COAL_PLANT) {
                return "Apagón: construye o mejora una Planta, un Molino o una Carbonera";
            }
        }
        if (type == BuildingType.GATE) {
            Building wall = at(clicked);
            if (wall != null && wall.type == BuildingType.WALL) return wallToGate(level, wall);
        }
        if ((type == BuildingType.WALL || type == BuildingType.GATE) && roads.containsKey(new Cell(cx, cz))) {
            return roadToGate(level, new Cell(cx, cz));
        }

        for (int x = 0; x < type.size; x++) {
            for (int z = 0; z < type.size; z++) {
                if (occupied(cx + x, cz + z)
                        || type != BuildingType.ROAD && poles.containsKey(new Cell(cx + x, cz + z))) {
                    return "Ese lote ya está ocupado";
                }
            }
        }

        Rotation rotation = Rotation.NONE;
        if (type != BuildingType.ROAD && type != BuildingType.TOWN_HALL && type != BuildingType.RUNWAY
                && !type.isDefensive()) {
            rotation = facingRoad(cx, cz, type.size);
            // Los productores pueden ir en campo abierto, junto a su recurso.
            if (rotation == null) {
                // El depósito remoto no necesita calle: le basta con las vías.
                if (!Economy.isProducer(type) && type != BuildingType.DEPOSIT) return "El lote debe tocar una calle";
                rotation = Rotation.NONE;
            }
        }

        BlockPos from = origin == null ? ground : corner(cx, cz);
        int style = plan != null ? plan.id()
                : type == BuildingType.HOUSE ? level.getRandom().nextInt(BuildingType.HOUSE_STYLES) : 0;
        String name = type == BuildingType.ROAD ? "calle_ew"
                : type == BuildingType.RUNWAY ? "pista_ew_1" : type.templateName(style, 1);
        int height = template(level, name).getSize().getY();
        BuildingType post = type == BuildingType.ROAD ? poles.get(new Cell(cx, cz)) : null;
        if (!isClear(level, from, type.size * CELL, height, post != null)) return "El terreno debe ser plano y estar libre";

        if (origin != null && infestedOutside(level, from, type.size * CELL)) {
            return "Fuera de la zona segura: primero elimina los zombis cercanos";
        }
        if (origin == null) origin = ground.immutable();
        for (int i = 0; i < stock.length; i++) stock[i] -= extra[i];
        setStock(stock);
        wood -= woodCost;
        stone -= stoneCost;
        remember(level, from, type.size * CELL);
        if (type == BuildingType.ROAD) {
            Cell cell = new Cell(cx, cz);
            roads.put(cell, false);
            paintRoad(level, cell);
            paintRoad(level, new Cell(cx, cz - 1));
            paintRoad(level, new Cell(cx, cz + 1));
            paintRoad(level, new Cell(cx + 1, cz));
            paintRoad(level, new Cell(cx - 1, cz));
        } else {
            Building building = new Building(type, cx, cz, rotation);
            building.style = style;
            building.spent = cost(woodCost, stoneCost, extra);
            building.restore();
            buildings.add(building);
            if (type == BuildingType.RUNWAY) alignRunways(cx, cz);
            if (Economy.isProducer(type)) surveyAround(level, building);
            if (type.isDefensive()) {
                connectWalls(cx, cz);
                repaintAround(level, cx, cz);
            }
        }
        setDirty();
        return "Construyendo: " + (plan == null ? type.label : plan.name());
    }

    /** Sube de nivel el edificio bajo el clic; la obra se ve capa por capa. */
    private String upgrade(ServerLevel level, BlockPos clicked) {
        Building b = at(clicked);
        if (b == null) return "Haz clic sobre un edificio";
        if (!b.complete) return "Aún está en obra";
        if (b.infected) return "Está infectado: repáralo primero";
        if (b.type.isDesign()) return "Los planos propios no se mejoran";
        if (b.type == BuildingType.RUNWAY) return "La pista no tiene niveles";
        if (b.level >= BuildingType.MAX_LEVEL) return "Ya tiene el nivel máximo";

        BuildingType needs = Economy.upgradeNeeds(b.type, b.level + 1);
        if (needs != null && !hasActive(needs)) return "Necesitas: " + needs.label + " activa";

        // El Ayuntamiento es gratis de fundar pero no de mejorar.
        int woodCost = (b.type == BuildingType.TOWN_HALL ? 100 : b.type.wood) * b.level;
        int stoneCost = (b.type == BuildingType.TOWN_HALL ? 100 : b.type.stone) * b.level;
        // Solo las viviendas tienen costo de comida.
        int foodCost = Economy.extraCost(b.type)[Economy.Resource.FOOD.ordinal()] * b.level;
        if (wood < woodCost || stone < stoneCost || food < foodCost) {
            return "Necesitas " + woodCost + " madera, " + stoneCost + " piedra"
                    + (foodCost > 0 ? " y " + foodCost + " comida" : "");
        }

        // Nada del jugador debe quedar donde crece el edificio.
        BlockPos from = corner(b.cx, b.cz);
        int side = b.type.size * CELL;
        int oldHeight = template(level, b.templateName()).getSize().getY();
        int newHeight = template(level, b.type.templateName(b.style, b.level + 1)).getSize().getY();
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) {
            return "Acércate al edificio";
        }
        for (BlockPos p : BlockPos.betweenClosed(from.above(oldHeight), from.offset(side - 1, newHeight - 1, side - 1))) {
            if (!level.getBlockState(p).canBeReplaced()) return "Hay bloques encima del edificio";
        }

        int[] spent = spent(level, b);
        spent[Economy.Resource.WOOD.ordinal()] += woodCost;
        spent[Economy.Resource.STONE.ordinal()] += stoneCost;
        spent[Economy.Resource.FOOD.ordinal()] += foodCost;
        wood -= woodCost;
        stone -= stoneCost;
        food -= foodCost;
        b.level++;
        b.layer = 1; // el suelo se conserva
        b.complete = false;
        b.renovating = true;
        b.restore();
        refresh(level, b);
        if (Economy.isProducer(b.type)) surveyAround(level, b);
        setDirty();
        return "Mejorando a nivel " + b.level + ": " + b.type.label;
    }

    private record Node(int cx, int cz, int size, BuildingType type, BlockPos top) {
        int distance(int x, int z) {
            int dx = Math.max(0, Math.max(cx - x, x - (cx + size - 1)));
            int dz = Math.max(0, Math.max(cz - z, z - (cz + size - 1)));
            return Math.max(dx, dz);
        }
    }

    private record Grid(List<Node> nodes, Set<Cell> covered, List<Network.Wire> wires) {}

    private BlockPos poleBase(Cell c, BuildingType type) {
        BlockPos corner = corner(c.x(), c.z());
        return type == BuildingType.PYLON ? corner.offset(5, 0, 5) : corner;
    }

    private BlockPos poleTop(Cell c, BuildingType type) {
        BlockPos base = poleBase(c, type);
        return switch (type) {
            case PYLON -> base.offset(2, 19, 2);
            case POLE_CONCRETE -> base.offset(0, 10, 0);
            default -> base.offset(0, 8, 0);
        };
    }

    private boolean isSource(Building b) {
        return !b.infected && (b.type == BuildingType.TOWN_HALL
                || b.type == BuildingType.PLANT && b.usable());
    }

    /** Parte de las fuentes y va sumando los postes que quedan al alcance. */
    private Grid grid() {
        List<Node> nodes = new ArrayList<>();
        List<Network.Wire> wires = new ArrayList<>();
        for (Building b : buildings) {
            if (!isSource(b)) continue;
            int mid = b.type.size * CELL / 2;
            nodes.add(new Node(b.cx, b.cz, b.type.size, b.type, corner(b.cx, b.cz).offset(mid, 8, mid)));
        }
        Map<Cell, BuildingType> pending = new HashMap<>(poles);
        boolean grew = true;
        while (grew) {
            grew = false;
            for (var it = pending.entrySet().iterator(); it.hasNext(); ) {
                var pole = it.next();
                Node parent = link(nodes, pole.getKey(), pole.getValue());
                if (parent == null) continue;
                Cell c = pole.getKey();
                Node node = new Node(c.x(), c.z(), 1, pole.getValue(), poleTop(c, pole.getValue()));
                nodes.add(node);
                wires.add(new Network.Wire(parent.top(), node.top()));
                it.remove();
                grew = true;
            }
        }
        Set<Cell> covered = new HashSet<>();
        for (Node n : nodes) {
            int r = n.type().powerRadius();
            for (int x = n.cx() - r; x < n.cx() + n.size() + r; x++) {
                for (int z = n.cz() - r; z < n.cz() + n.size() + r; z++) covered.add(new Cell(x, z));
            }
        }
        return new Grid(nodes, covered, wires);
    }

    /** Nodo energizado más cercano al que llega el cable, o null. */
    private Node link(List<Node> nodes, Cell cell, BuildingType type) {
        return nodes.stream()
                .filter(n -> n.distance(cell.x(), cell.z()) <= Math.max(type.cableReach(), n.type().cableReach()))
                .min(Comparator.comparingInt(n -> n.distance(cell.x(), cell.z())))
                .orElse(null);
    }

    private String placePole(ServerLevel level, BuildingType type, Cell cell, BlockPos ground) {
        if (origin == null) return "Primero coloca el Ayuntamiento";
        if (wood < type.wood || stone < type.stone) return "Recursos insuficientes";
        boolean onRoad = roads.containsKey(cell);
        if (poles.containsKey(cell) || buildings.stream().anyMatch(b -> at(corner(cell.x(), cell.z())) == b)
                || onRoad && type == BuildingType.PYLON) {
            return type == BuildingType.PYLON ? "La torre necesita un módulo libre" : "Ahí no cabe un poste";
        }

        BlockPos base = poleBase(cell, type);
        if (!level.isLoaded(base)) return "Acércate";
        StructureTemplate template = template(level, type.template);
        Vec3i size = template.getSize();
        for (BlockPos p : BlockPos.betweenClosed(base.above(),
                base.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
            if (!level.getBlockState(p).canBeReplaced()) return "Hay bloques en medio";
        }
        if (level.getBlockState(base).canBeReplaced()) return "No hay suelo";
        template.placeInWorld(level, base, base, settings(Rotation.NONE), level.getRandom(), FLAGS);
        wood -= type.wood;
        stone -= type.stone;
        poles.put(cell, type);
        remember(level, corner(cell.x(), cell.z()), CELL);
        setDirty();
        // Un poste suelto no da energía hasta que la red llegue hasta él (ver grid()).
        boolean connected = grid().nodes().stream().anyMatch(n -> n.cx() == cell.x() && n.cz() == cell.z());
        return (onRoad ? "Poste instalado en la acera" : "Poste instalado")
                + (connected ? "" : " (sin conexión todavía)");
    }

    // ---------- Trenes ----------
    private String placeTransit(ServerLevel level, BuildingType type, Transit.Cell c) {
        if (wood < type.wood || stone < type.stone) return "Recursos insuficientes";
        int[] extra = Economy.extraCost(type);
        int[] stock = stock();
        for (Economy.Resource r : Economy.Resource.values()) {
            if (stock[r.ordinal()] < extra[r.ordinal()]) return "Falta " + r.label + ": " + extra[r.ordinal()];
        }
        int before = transit.rails.size() + transit.stations.size() + transit.tunnels.size()
                + transit.ramps() + transit.trains.size();
        String message = type.isTrain() ? transit.placeTrain(level, this.ground, c, type) : switch (type) {
            case RAIL -> transit.placeRail(level, this.ground, c);
            case STATION -> transit.placeStation(level, this.ground, c);
            case MOUTH -> transit.placeMouth(level, this.ground, c);
            case MOUNTAIN -> transit.placeMountain(level, this.ground, c);
            default -> transit.placeTunnel(level, this.ground, c);
        };
        // Solo se cobra si algo se construyó.
        int after = transit.rails.size() + transit.stations.size() + transit.tunnels.size()
                + transit.ramps() + transit.trains.size();
        if (before != after) {
            for (int i = 0; i < stock.length; i++) stock[i] -= extra[i];
            setStock(stock);
            wood -= type.wood;
            stone -= type.stone;
            setDirty();
        }
        return message;
    }

    List<int[]> tunnelCells() {
        List<int[]> cells = new ArrayList<>(); // x, z, altura de la vía respecto a la ciudad
        transit.tunnels.keySet().forEach(c -> cells.add(new int[] {c.x(), c.z(), -7}));
        transit.mountains.forEach(c -> cells.add(new int[] {c.x(), c.z(), 1}));
        return cells;
    }

    /** El bloque a golpear si ahí hay un edificio en pie que corta el paso, o null. */
    BlockPos solidAt(int x, int z) {
        if (origin == null) return null;
        BlockPos pos = new BlockPos(x, origin.getY() + 1, z);
        Building b = at(pos);
        return b == null || b.infected || b.type == BuildingType.RUNWAY || b.health <= 0 ? null : pos;
    }

    /** Ballestas activas; en la y va el nivel. */
    List<BlockPos> ballistas() {
        if (origin == null || blackout()) return List.of();
        return buildings.stream().filter(b -> b.type == BuildingType.BALLISTA && b.usable() && b.complete)
                .map(b -> corner(b.cx, b.cz).offset(CELL / 2, 0, CELL / 2).atY(b.level)).toList();
    }

    /** Centro de cada edificio: la horda los siente y alrededor se simula. */
    void buildingCenters(List<net.minecraft.world.phys.Vec3> out) {
        for (Building b : buildings) {
            BlockPos c = corner(b.cx, b.cz);
            int half = b.type.size * CELL / 2;
            out.add(new net.minecraft.world.phys.Vec3(c.getX() + half, c.getY(), c.getZ() + half));
        }
    }

    BlockPos originOrNull() {
        return origin;
    }

    /** Un depósito es remoto si no hay calles que lo unan con el Ayuntamiento. */
    private boolean remote(Building depot) {
        Building hall = buildings.stream().filter(b -> b.type == BuildingType.TOWN_HALL).findFirst().orElse(null);
        if (hall == null) return false;
        java.util.ArrayDeque<Cell> open = new java.util.ArrayDeque<>(ring(hall));
        Set<Cell> seen = new HashSet<>(open);
        Set<Cell> goal = new HashSet<>(ring(depot));
        while (!open.isEmpty()) {
            Cell c = open.poll();
            if (!passable(c)) continue;
            if (goal.contains(c)) return false;
            for (Cell n : List.of(new Cell(c.x() + 1, c.z()), new Cell(c.x() - 1, c.z()),
                    new Cell(c.x(), c.z() + 1), new Cell(c.x(), c.z() - 1))) {
                if (seen.add(n)) open.add(n);
            }
        }
        return true;
    }

    /** Calle, o puerta de muralla levantada sobre ella. */
    private boolean passable(Cell c) {
        Building b = defenseAt(c.x(), c.z());
        return roads.containsKey(c) || b != null && b.type == BuildingType.GATE;
    }

    private List<Cell> ring(Building b) {
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < b.type.size; i++) {
            cells.add(new Cell(b.cx + i, b.cz - 1));
            cells.add(new Cell(b.cx + i, b.cz + b.type.size));
            cells.add(new Cell(b.cx - 1, b.cz + i));
            cells.add(new Cell(b.cx + b.type.size, b.cz + i));
        }
        return cells;
    }

    /** Lo que producen los edificios junto a un depósito remoto (4 módulos) se queda en él. */
    private int[] divert(List<Building> active, Economy.Report report) {
        int[] net = report.net().clone();
        List<Building> stores = active.stream().filter(b -> b.type == BuildingType.DEPOSIT).toList();
        Set<Building> far = new HashSet<>(stores.stream().filter(this::remote).toList());
        if (far.isEmpty()) return net;
        for (int i = 0; i < active.size(); i++) {
            Building p = active.get(i);
            if (!Economy.isProducer(p.type)) continue;
            Building near = stores.stream()
                    .min(Comparator.comparingInt(d -> Math.max(Math.abs(d.cx - p.cx), Math.abs(d.cz - p.cz))))
                    .orElse(null);
            if (near == null || !far.contains(near)
                    || Math.max(Math.abs(near.cx - p.cx), Math.abs(near.cz - p.cz)) > 4) continue;
            int[] out = report.output().get(i), store = transit.depot(new Transit.Cell(near.cx, near.cz));
            for (int r = 0; r < net.length; r++) {
                if (out[r] <= 0) continue;
                net[r] -= out[r];
                store[r] = Math.min(Economy.DEPOSIT_CAP * near.level, store[r] + out[r]);
            }
        }
        return net;
    }

    /** El depósito del muelle: el de su lote o, si está en campo o sobre las vías, uno a un módulo o menos. */
    private Building depotAt(BlockPos pos) {
        Building b = at(pos);
        if (b == null && origin != null && Math.abs(pos.getY() - origin.getY()) <= 8) {
            b = buildings.stream()
                    .filter(d -> d.type == BuildingType.DEPOSIT && distance(d, pos) <= CELL)
                    .min(Comparator.comparingInt(d -> distance(d, pos)))
                    .orElse(null);
        }
        return b != null && b.type == BuildingType.DEPOSIT && b.usable() && b.complete ? b : null;
    }

    /** Bloques en horizontal hasta el borde del lote. */
    private int distance(Building b, BlockPos p) {
        BlockPos from = corner(b.cx, b.cz);
        int side = b.type.size * CELL;
        int dx = Math.max(0, Math.max(from.getX() - p.getX(), p.getX() - (from.getX() + side - 1)));
        int dz = Math.max(0, Math.max(from.getZ() - p.getZ(), p.getZ() - (from.getZ() + side - 1)));
        return Math.max(dx, dz);
    }

    /** Al conectar un depósito con calles, lo que tenía en el muelle vuelve a la ciudad. */
    private void reclaim(int[] stock, int cap) {
        if (buildings.stream().noneMatch(b -> b.type == BuildingType.TOWN_HALL)) return;
        for (Building b : buildings) {
            if (b.type != BuildingType.DEPOSIT || !b.usable() || !b.complete || remote(b)) continue;
            int[] store = transit.depot(new Transit.Cell(b.cx, b.cz));
            for (int r = 0; r < stock.length; r++) {
                int n = r == Economy.Resource.GOLD.ordinal() ? store[r] : Math.max(0, Math.min(store[r], cap - stock[r]));
                stock[r] += n;
                store[r] -= n;
            }
        }
    }

    int cargoStored(BlockPos pos, int resource) {
        Building b = depotAt(pos);
        return b == null || !remote(b) ? 0 : transit.available(new Transit.Cell(b.cx, b.cz), resource);
    }

    void cargoTake(BlockPos pos, int resource, int amount) {
        Building b = depotAt(pos);
        if (b == null) return;
        transit.take(new Transit.Cell(b.cx, b.cz), resource, amount);
        setDirty();
    }

    /** what: 0 cambia el recurso, 1 la cantidad, 2 reinicia el envío. */
    void setCargo(int cx, int cz, int what) {
        if (buildings.stream().noneMatch(b -> b.cx == cx && b.cz == cz && b.type == BuildingType.DEPOSIT)) return;
        int[] order = transit.order(new Transit.Cell(cx, cz));
        if (what == 0) order[0] = order[0] + 1 >= Economy.Resource.values().length ? -1 : order[0] + 1;
        else if (what == 1) order[1] = (order[1] + 1) % Transit.AMOUNTS.length;
        order[2] = 0;
        setDirty();
        sendCargo();
    }

    /** Por depósito: x, z, remoto, recurso, cantidad pedida, entregado y las reservas. */
    private void sendCargo() {
        List<int[]> list = new ArrayList<>();
        for (Building b : buildings) {
            if (b.type != BuildingType.DEPOSIT) continue;
            Transit.Cell c = new Transit.Cell(b.cx, b.cz);
            int[] order = transit.order(c), stock = transit.depot(c);
            int[] info = new int[6 + stock.length];
            info[0] = b.cx;
            info[1] = b.cz;
            info[2] = remote(b) ? 1 : 0;
            info[3] = order[0];
            info[4] = Transit.AMOUNTS[order[1]];
            info[5] = order[2];
            System.arraycopy(stock, 0, info, 6, stock.length);
            list.add(info);
        }
        PacketDistributor.sendToAllPlayers(new Network.Cargo(list));
    }

    /** Devuelve cuánto se aceptó. El tope es el almacén base más el de los depósitos. */
    int cargoAdd(BlockPos pos, int resource, int amount, boolean simulate) {
        Building b = depotAt(pos);
        if (b == null || remote(b)) return 0;
        int[] stock = stock();
        int cap = storageCap();
        boolean gold = resource == Economy.Resource.GOLD.ordinal();
        int n = gold ? amount : Math.max(0, Math.min(amount, cap - stock[resource]));
        if (!simulate && n > 0) {
            stock[resource] += n;
            setStock(stock);
            setDirty();
        }
        return n;
    }

    private int storageCap() {
        return Economy.BASE_CAP + buildings.stream()
                .filter(d -> d.type == BuildingType.DEPOSIT && d.usable() && d.complete)
                .mapToInt(d -> Economy.DEPOSIT_CAP * d.level).sum();
    }

    private int demand() {
        return buildings.stream().filter(Building::usable).mapToInt(b -> b.type.energyUse() * b.level).sum();
    }

    private int generation() {
        int total = buildings.stream().anyMatch(b -> b.type == BuildingType.TOWN_HALL && !b.infected)
                ? TOWN_HALL_OUTPUT : 0;
        for (Building b : buildings) {
            if (!b.usable()) continue;
            if (b.type == BuildingType.MILL) total += 30 * b.level;
            if (b.type == BuildingType.PLANT) total += PLANT_OUTPUT * b.level;
            }
        return total + coalPower;
    }

    private int storage() {
        return BASE_STORAGE + PLANT_STORAGE * (int) buildings.stream()
                .filter(b -> b.type == BuildingType.PLANT && b.usable()).count();
    }

    private boolean blackout() {
        return energy <= 0 && demand() > generation();
    }

    /** FE que entra por la acometida de una planta. */
    public int receiveEnergy(BlockPos pos, int amount, boolean simulate) {
        Building b = at(pos);
        if (b == null || b.type != BuildingType.PLANT || !b.usable()) return 0;
        int accepted = Math.max(0, Math.min(amount, storage() - energy));
        if (!simulate && accepted > 0) {
            energy += accepted;
            setDirty();
        }
        return accepted;
    }

    public int energyStored() {
        return energy;
    }

    public int energyCapacity() {
        return storage();
    }

    private Building defenseAt(int cx, int cz) {
        return buildings.stream()
                .filter(b -> b.type.isDefensive() && b.cx == cx && b.cz == cz)
                .findFirst().orElse(null);
    }

    /** ¿Hay muralla o puerta alineada en esa dirección? */
    private boolean linksTo(int cx, int cz, String axis) {
        Building b = defenseAt(cx, cz);
        return b != null && (b.type == BuildingType.WALL || b.arms.equals(axis));
    }

    /** Recalcula la forma de la muralla en la celda y sus vecinas. */
    private void connectWalls(int cx, int cz) {
        for (int[] o : new int[][] {{0, 0}, {0, -1}, {0, 1}, {1, 0}, {-1, 0}}) {
            Building b = defenseAt(cx + o[0], cz + o[1]);
            if (b == null || b.type != BuildingType.WALL) continue;
            String arms = "";
            if (linksTo(b.cx, b.cz - 1, "ns")) arms += "n";
            if (linksTo(b.cx, b.cz + 1, "ns")) arms += "s";
            if (linksTo(b.cx + 1, b.cz, "ew")) arms += "e";
            if (linksTo(b.cx - 1, b.cz, "ew")) arms += "w";
            if (arms.isEmpty()) arms = "ew";
            if (!arms.equals(b.arms)) {
                b.arms = arms;
                rebuild(b);
            }
        }
    }

    private void rebuild(Building b) {
        b.swept = false;
        b.layer = 0;
        b.complete = false;
        b.renovating = true;
    }

    private void repaintAround(ServerLevel level, int cx, int cz) {
        paintRoad(level, new Cell(cx, cz - 1));
        paintRoad(level, new Cell(cx, cz + 1));
        paintRoad(level, new Cell(cx + 1, cz));
        paintRoad(level, new Cell(cx - 1, cz));
    }

    private String wallToGate(ServerLevel level, Building wall) {
        if (!wall.arms.equals("ns") && !wall.arms.equals("ew")) return "La puerta va en un tramo recto";
        if (!wall.complete || wall.infected) return "La muralla debe estar terminada y sana";
        if (wood < BuildingType.GATE.wood || stone < BuildingType.GATE.stone) return "Recursos insuficientes";
        wood -= BuildingType.GATE.wood;
        stone -= BuildingType.GATE.stone;
        int[] spent = spent(level, wall).clone();
        spent[Economy.Resource.WOOD.ordinal()] += BuildingType.GATE.wood;
        spent[Economy.Resource.STONE.ordinal()] += BuildingType.GATE.stone;
        buildings.remove(wall);
        addGate(level, wall.cx, wall.cz, wall.arms, wall.level, wall.anchor, spent);
        return "Construyendo: Puerta";
    }

    /** Al trazar una muralla sobre una calle recta se crea una puerta. */
    private String roadToGate(ServerLevel level, Cell cell) {
        if (poles.containsKey(cell)) return "Hay un poste en esa calle";
        String road = arms(cell);
        boolean alongZ = road.equals("ns") || road.equals("n") || road.equals("s");
        boolean alongX = road.equals("ew") || road.equals("e") || road.equals("w");
        if (!alongZ && !alongX) return "La puerta va sobre una calle recta";
        if (wood < BuildingType.GATE.wood || stone < BuildingType.GATE.stone) return "Recursos insuficientes";
        BlockPos from = corner(cell.x(), cell.z());
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(CELL - 1, 0, CELL - 1))) return "Acércate";
        wood -= BuildingType.GATE.wood;
        stone -= BuildingType.GATE.stone;
        roads.remove(cell);
        addGate(level, cell.x(), cell.z(), alongZ ? "ew" : "ns", 1, null,
                cost(BuildingType.GATE.wood, BuildingType.GATE.stone, null));
        return "Construyendo: Puerta";
    }

    private void addGate(ServerLevel level, int cx, int cz, String axis, int gateLevel, UUID anchor, int[] spent) {
        Building gate = new Building(BuildingType.GATE, cx, cz, Rotation.NONE);
        gate.arms = axis;
        gate.level = gateLevel;
        gate.anchor = anchor;
        gate.spent = spent;
        gate.restore();
        rebuild(gate);
        buildings.add(gate);
        connectWalls(cx, cz);
        repaintAround(level, cx, cz);
        setDirty();
    }

    private String toggleGate(ServerLevel level, BlockPos clicked) {
        Building b = at(clicked);
        if (b == null || b.type != BuildingType.GATE) return "Selecciona una puerta";
        if (!b.usable() || !b.complete) return "La puerta no está operativa";
        b.closed = !b.closed;
        applyGate(level, b);
        setDirty();
        return b.closed ? "Puerta cerrada" : "Puerta abierta";
    }

    /** Reja en el centro del paso: 9 de ancho por 4 de alto. */
    private void applyGate(ServerLevel level, Building b) {
        boolean ew = b.arms.equals("ew");
        BlockState bars = Blocks.IRON_BARS.defaultBlockState()
                .setValue(ew ? BlockStateProperties.EAST : BlockStateProperties.NORTH, true)
                .setValue(ew ? BlockStateProperties.WEST : BlockStateProperties.SOUTH, true);
        BlockPos from = corner(b.cx, b.cz);
        for (int u = 3; u <= 11; u++) {
            for (int y = 1; y <= 4; y++) {
                BlockPos p = ew ? from.offset(u, y, 7) : from.offset(7, y, u);
                BlockState now = level.getBlockState(p);
                if (b.closed && now.canBeReplaced()) level.setBlock(p, bars, FLAGS);
                else if (!b.closed && now.is(Blocks.IRON_BARS)) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
    }

    /** La escalera va solo en la cara que mira al Ayuntamiento, para que la horda no trepe. */
    private void applyLadder(ServerLevel level, Building b) {
        boolean ew = b.arms.equals("ew");
        if (!ew && !b.arms.equals("ns")) return;
        BlockPos from = corner(b.cx, b.cz);
        BlockPos center = origin.offset(CELL, 0, CELL);
        Direction inward = ew
                ? (center.getZ() >= from.getZ() + 7 ? Direction.SOUTH : Direction.NORTH)
                : (center.getX() >= from.getX() + 7 ? Direction.EAST : Direction.WEST);
        int height = 3 + b.level * 2;
        BlockPos base = from.offset(7, 0, 7);
        BlockState ladder = Blocks.LADDER.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, inward);
        for (int y = 1; y <= height; y++) {
            BlockPos p = base.relative(inward, 3).above(y);
            if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, ladder, FLAGS);
        }
        // Abre el antepecho para poder subir.
        for (int y = height + 1; y <= height + 2; y++) {
            level.setBlock(base.relative(inward, 2).above(y), Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    /** Los zombis que empujan contra una muralla o puerta la dañan, por cualquier lado. */
    private void besiege(ServerLevel level) {
        for (Building b : List.copyOf(buildings)) {
            if (!b.type.isDefensive() || b.health <= 0) continue;
            BlockPos from = corner(b.cx, b.cz);
            if (!level.isLoaded(from)) continue;
            AABB area = new AABB(from.getX(), from.getY(), from.getZ(),
                    from.getX() + CELL, from.getY() + 4, from.getZ() + CELL);
            int attackers = level.getEntitiesOfClass(Mob.class, area, m -> m.horizontalCollision
                    && (m instanceof Zombie || m.getType().is(StructureAnchorEntity.HORDE))).size();
            if (attackers > 0) damage(level, from.offset(CELL / 2, 0, CELL / 2), attackers * 3);
        }
    }

    private Building at(BlockPos pos) {
        if (origin == null) return null;
        int cx = Math.floorDiv(pos.getX() - origin.getX(), CELL);
        int cz = Math.floorDiv(pos.getZ() - origin.getZ(), CELL);
        return buildings.stream()
                .filter(b -> cx >= b.cx && cx < b.cx + b.type.size && cz >= b.cz && cz < b.cz + b.type.size)
                .findFirst().orElse(null);
    }

    // ---------- Guarnición ----------
    /** Edificio donde pueden atrincherarse las tropas. from: esquina a nivel del suelo. */
    public record Shelter(BlockPos from, int side, BuildingType type, int level) {
        public int slots() {
            return type.garrisonSlots() + 2 * (level - 1);
        }

        public int rangeBonus() {
            return type.rangeBonus() + 2 * (level - 1);
        }
    }

    /** El edificio militar o de defensa activo en esa columna, o null. */
    public Shelter shelter(BlockPos pos) {
        Building b = at(pos);
        if (b == null || b.type.garrisonSlots() == 0 || !b.usable() || b.health <= 0) return null;
        return new Shelter(corner(b.cx, b.cz), b.type.size * CELL, b.type, b.level);
    }

    /** Si el bloque pertenece a una construcción del mod (por encima del suelo). */
    public boolean isStructureBlock(BlockPos pos) {
        return origin != null && pos.getY() > origin.getY() && at(pos) != null;
    }

    // ---------- Demoler ----------
    private String demolish(ServerLevel level, BlockPos clicked) {
        if (origin == null) return "No hay nada que demoler";
        int cx = Math.floorDiv(clicked.getX() - origin.getX(), CELL);
        int cz = Math.floorDiv(clicked.getZ() - origin.getZ(), CELL);
        Building b = at(clicked);
        if (b != null) return demolishBuilding(level, b);

        Cell cell = new Cell(cx, cz);
        BlockPos from = corner(cx, cz);
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(CELL - 1, 0, CELL - 1))) return "Acércate";
        if (poles.containsKey(cell)) return demolishPole(level, cell);
        if (roads.containsKey(cell)) return demolishRoad(level, cell);
        Transit.Cell tc = new Transit.Cell(cx, cz);
        BuildingType trainBefore = transit.trainAt(tc);
        int stations = transit.stations.size(), rails = transit.rails.size();
        String message = transit.demolish(level, ground, tc);
        if (message == null) return "Ahí no hay nada que demoler";
        if (trainBefore != null && transit.trainAt(tc) == null) message += refund(cost(trainBefore));
        else if (transit.stations.size() < stations) message += refund(cost(BuildingType.STATION));
        else if (transit.rails.size() < rails) message += refund(cost(BuildingType.RAIL));
        setDirty();
        return message;
    }

    // ---------- Reembolso ----------
    private static final int REFUND_PERCENT = 40;

    private static int[] cost(int wood, int stone, int[] extra) {
        int[] c = extra == null ? new int[RESOURCES] : extra.clone();
        c[Economy.Resource.WOOD.ordinal()] += wood;
        c[Economy.Resource.STONE.ordinal()] += stone;
        return c;
    }

    private static int[] cost(BuildingType type) {
        return cost(type.wood, type.stone, Economy.extraCost(type));
    }

    /**
     * Lo pagado por un edificio (obra y mejoras; las reparaciones no cuentan). Si viene de una
     * partida anterior no está anotado y se calcula según su tipo y nivel.
     */
    private int[] spent(ServerLevel level, Building b) {
        if (b.spent != null) return b.spent;
        int[] c = cost(b.type);
        if (b.type.isDesign()) {
            AiData.Plan plan = AiData.get(level).plan(b.style);
            if (plan != null) c = cost(plan.wood(), plan.stone(), null);
        }
        int food = Economy.extraCost(b.type)[Economy.Resource.FOOD.ordinal()];
        for (int l = 1; l < b.level; l++) {
            c[Economy.Resource.WOOD.ordinal()] += (b.type == BuildingType.TOWN_HALL ? 100 : b.type.wood) * l;
            c[Economy.Resource.STONE.ordinal()] += (b.type == BuildingType.TOWN_HALL ? 100 : b.type.stone) * l;
            c[Economy.Resource.FOOD.ordinal()] += food * l;
        }
        return b.spent = c;
    }

    /** Devuelve parte de lo gastado, hasta donde quepa en el almacén. Devuelve el texto para el aviso. */
    private String refund(int[] spent) {
        int[] stock = stock();
        int cap = storageCap();
        List<String> parts = new ArrayList<>();
        for (Economy.Resource r : Economy.Resource.values()) {
            int back = spent[r.ordinal()] * REFUND_PERCENT / 100;
            if (r != Economy.Resource.GOLD) back = Math.max(0, Math.min(back, cap - stock[r.ordinal()]));
            if (back <= 0) continue;
            stock[r.ordinal()] += back;
            parts.add(back + " " + r.label.toLowerCase(java.util.Locale.ROOT));
        }
        setStock(stock);
        return parts.isEmpty() ? "" : ". Recuperas " + String.join(", ", parts);
    }

    private String demolishBuilding(ServerLevel level, Building b) {
        BlockPos from = corner(b.cx, b.cz);
        int side = b.type.size * CELL;
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) return "Acércate";

        // La escalera y el antepecho de las murallas pueden pasar la altura de la plantilla.
        int top = Math.max(template(level, b.templateName()).getSize().getY(), b.type.isDefensive() ? 6 + b.level * 2 : 1);
        int[] spent = spent(level, b).clone();
        if (b.order != null) { // el pedido sin entregar también se reembolsa en parte
            int[] pending = b.order.cost();
            for (int i = 0; i < spent.length; i++) spent[i] += pending[i];
        }
        buildings.remove(b);
        if (b.anchor != null && level.getEntity(b.anchor) instanceof StructureAnchorEntity anchor) anchor.discard();

        String lost = "";
        if (b.type == BuildingType.DEPOSIT) {
            Transit.Cell c = new Transit.Cell(b.cx, b.cz);
            int total = java.util.Arrays.stream(transit.depot(c)).sum();
            if (total > 0) lost = ". Se perdieron " + total + " recursos de su muelle";
            transit.depots.remove(c);
            transit.orders.remove(c);
        }
        if (b.type.isDefensive()) {
            connectWalls(b.cx, b.cz);
            repaintAround(level, b.cx, b.cz);
        }
        if (b.type == BuildingType.RUNWAY) alignRunways(b.cx, b.cz);
        demolitions.add(new Demolition(from, side, top));
        setDirty();
        return "Demoliendo: " + b.type.label + refund(spent) + lost;
    }

    private String demolishPole(ServerLevel level, Cell cell) {
        BuildingType type = poles.remove(cell);
        BlockPos base = poleBase(cell, type);
        Vec3i size = template(level, type.template).getSize();
        // El poste no ocupa la capa del suelo.
        for (int y = size.getY() - 1; y >= 1; y--) {
            for (int x = 0; x < size.getX(); x++) {
                for (int z = 0; z < size.getZ(); z++) Blast.remove(level, base.offset(x, y, z));
            }
        }
        Blast.explode(level, base.above(size.getY() / 2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        paintRoad(level, cell); // restaura la acera si estaba sobre una calle
        String back = refund(cost(type));
        setDirty();
        return "Poste demolido" + back;
    }

    private String demolishRoad(ServerLevel level, Cell cell) {
        roads.remove(cell);
        BlockPos from = corner(cell.x(), cell.z());
        for (int[] column : LAMP_COLUMNS) {
            for (int y = 6; y >= 1; y--) Blast.remove(level, from.offset(column[0], y, column[1]));
        }
        for (int x = 0; x < CELL; x++) {
            for (int z = 0; z < CELL; z++) level.setBlock(from.offset(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState(), FLAGS);
        }
        Blast.explode(level, from.offset(CELL / 2, 1, CELL / 2), Blocks.GRAY_CONCRETE.defaultBlockState());
        repaintAround(level, cell.x(), cell.z());
        String back = refund(cost(BuildingType.ROAD));
        setDirty();
        return "Calle demolida" + back;
    }

    /** Derriba cada obra de arriba abajo, en tramos de 3 capas, con explosiones. */
    private void demolishStep(ServerLevel level) {
        for (var it = demolitions.iterator(); it.hasNext(); ) {
            Demolition job = it.next();
            BlockPos from = job.from;
            if (!level.isLoaded(from) || !level.isLoaded(from.offset(job.side - 1, 0, job.side - 1))) continue;

            int low = Math.max(1, job.layer - 2);
            BlockState debris = Blocks.AIR.defaultBlockState();
            List<BlockPos> hits = new ArrayList<>();
            for (int y = job.layer; y >= low; y--) {
                for (int x = 0; x < job.side; x++) {
                    for (int z = 0; z < job.side; z++) {
                        BlockPos p = from.offset(x, y, z);
                        BlockState state = level.getBlockState(p);
                        if (state.isAir()) continue;
                        if (level.getRandom().nextInt(12) == 0 || hits.isEmpty()) {
                            hits.add(p);
                            debris = state;
                        }
                        Blast.remove(level, p);
                    }
                }
            }
            for (int i = 0; i < job.side / CELL * 2 && !hits.isEmpty(); i++) {
                Blast.explode(level, hits.get(level.getRandom().nextInt(hits.size())), debris);
            }
            job.layer = low - 1;

            if (job.layer <= 0) { // escombros a ras de suelo: el lote queda listo para construir
                for (int x = 0; x < job.side; x++) {
                    for (int z = 0; z < job.side; z++) {
                        int roll = level.getRandom().nextInt(10);
                        Block rubble = roll < 5 ? Blocks.COARSE_DIRT : roll < 8 ? Blocks.GRAVEL : Blocks.COBBLESTONE;
                        level.setBlock(from.offset(x, 0, z), rubble.defaultBlockState(), FLAGS);
                    }
                }
                Blast.explode(level, from.offset(job.side / 2, 1, job.side / 2), Blocks.COBBLESTONE.defaultBlockState());
                Blast.smoke(level, from, job.side);
                it.remove();
            }
            setDirty();
        }
    }

    private String repair(BlockPos clicked) {
        Building b = at(clicked);
        if (b == null) return "Haz clic sobre un edificio";
        if (!b.complete) return "Aún está en obra";
        int missing = b.maxHealth() - b.health + b.maxDefense() - b.defense;
        if (missing == 0 && !b.infected) return "No necesita reparación";
        int cost = (missing / 4 + (b.infected ? 50 : 0)) * (b.infected && b.biomass > 0 ? 3 : 1);
        if (wood < cost || stone < cost) return "Necesitas " + cost + " de madera y de piedra";
        wood -= cost;
        stone -= cost;
        b.restore();
        if (b.infected) {
            b.infected = false;
            b.biomass = b.frozen = b.cure = 0;
            startRenovation(b);
        }
        setDirty();
        return "Reparando: " + b.type.label;
    }

    private void startRenovation(Building b) {
        b.swept = false;
        b.layer = 1;
        b.complete = false;
        b.renovating = true;
    }

    /** Punto de entrada para la horda. Devuelve false si no hay nada que dañar ahí. */
    public boolean damage(ServerLevel level, BlockPos pos, int amount) {
        Building b = at(pos);
        if (b == null || b.type == BuildingType.RUNWAY || b.health <= 0 || amount <= 0) return false;
        int healthBefore = b.health;
        if (b.type.isDefensive() || b.type == BuildingType.TOWN_HALL) { // una alarma cada 3 minutos por sitio
            String place = b.type.label + " " + where(b);
            Long last = lastAlarm.get(place);
            if (last == null || level.getGameTime() - last > 3600) {
                lastAlarm.put(place, level.getGameTime());
                log("Atacaron " + place);
            }
        }
        boolean townHallLost = false;
        int absorbed = Math.min(b.defense, amount);
        b.defense -= absorbed;
        b.health = Math.max(0, b.health - (amount - absorbed));
        if (healthBefore > 0 && b.health == 0) {
            log("Destruido: " + b.type.label + " " + where(b));
            turnOccupants(level, b);
            if (b.type == BuildingType.TOWN_HALL) townHallLost = true;
            if (!b.type.hasDefense()) {
                BlockPos at = corner(b.cx, b.cz).offset(CELL / 2, 2, CELL / 2);
                CombatFx.send(level, CombatFx.Kind.COLLAPSE, at, Block.getId(Blocks.STONE_BRICKS.defaultBlockState()));
                collapse(level, b);
                if (townHallLost) AvisosVoz.derrota(level);
                return true;
            }
        }
        if (b.type.hasDefense() && b.defense == 0 && !b.infected) {
            log("Infectado: " + b.type.label + " " + where(b));
            if (b.type == BuildingType.TOWN_HALL) townHallLost = true;
            b.infected = true;
            b.biomass = biomassOf(b);
            b.cure = 0;
            startRenovation(b);
            NeoForge.EVENT_BUS.post(new StructureInfectedEvent(level, corner(b.cx, b.cz), b.type));
            // Sus residentes y trabajadores pasan a la horda.
            int turned = Math.min(population, b.type.housing * b.level) + Economy.jobs(b.type);
            if (turned > 0 && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                    && FronteraHorde.isFrontera(level)) {
                FronteraDots.get(level).outbreak(corner(b.cx, b.cz), b.type.size * CELL, turned);
                log(turned + " infectados salieron de " + b.type.label);
            }
        }
        // Efectos: en el punto del golpe y, si cae o se infecta, en el centro del edificio.
        BlockPos middle = corner(b.cx, b.cz).offset(b.type.size * CELL / 2, 2, b.type.size * CELL / 2);
        BlockState material = (b.type.isDefensive() ? Blocks.STONE_BRICKS : Blocks.BRICKS).defaultBlockState();
        if (healthBefore > 0 && b.health == 0) {
            CombatFx.send(level, CombatFx.Kind.COLLAPSE, middle, Block.getId(material));
        } else if (b.infected && absorbed > 0 && b.defense == 0) {
            CombatFx.send(level, CombatFx.Kind.INFECTED, middle, 0);
        } else {
            CombatFx.send(level, CombatFx.Kind.STRUCTURE_HIT, pos.above(2), Block.getId(material));
        }
        refresh(level, b);
        if (townHallLost) AvisosVoz.derrota(level);
        setDirty();
        return true;
    }

    /** La muralla, puerta o torre sin vida se viene abajo y deja el lote libre, sin reembolso. */
    private void collapse(ServerLevel level, Building b) {
        int top = Math.max(template(level, b.templateName()).getSize().getY(), b.type.isDefensive() ? 6 + b.level * 2 : 1);
        buildings.remove(b);
        if (b.anchor != null && level.getEntity(b.anchor) instanceof StructureAnchorEntity anchor) anchor.discard();
        if (b.type.isDefensive()) repaintAround(level, b.cx, b.cz);
        demolitions.add(new Demolition(corner(b.cx, b.cz), b.type.size * CELL, top));
        setDirty();
    }

    public boolean isInfected(BlockPos pos) {
        Building b = at(pos);
        return b != null && b.infected;
    }

    /** El ancla va al frente del lote, del lado de la calle. */
    private BlockPos anchorPos(Building b) {
        int side = b.type.size * CELL;
        int mid = side / 2, far = side - 2;
        BlockPos from = corner(b.cx, b.cz).above();
        if (b.type.isDefensive()) { // sobre la muralla, para que la barra se vea
            return from.offset(mid, (b.type == BuildingType.GATE ? 4 : 3) + b.level * 2, mid);
        }
        // En los edificios de vehículos el ancla va a un lado, para no tapar la salida.
        if (b.type.isWarfare()) return corner(b.cx, b.cz).offset(local(b, 2, side - 2)).above();
        return switch (b.rotation) {
            case CLOCKWISE_90 -> from.offset(1, 0, mid);
            case CLOCKWISE_180 -> from.offset(mid, 0, 1);
            case COUNTERCLOCKWISE_90 -> from.offset(far, 0, mid);
            default -> from.offset(mid, 0, far);
        };
    }

    private static String bar(int value, int max) {
        int filled = max == 0 ? 0 : (int) Math.ceil(10.0 * value / max);
        return "|".repeat(filled) + ".".repeat(10 - filled);
    }

    /** Crea el ancla si falta y actualiza su barra. */
    private void refresh(ServerLevel level, Building b) {
        if (b.type == BuildingType.RUNWAY) return;
        BlockPos pos = anchorPos(b);
        if (!level.isLoaded(pos)) return;
        StructureAnchorEntity anchor = null;
        if (b.anchor == null) {
            anchor = RtsColony.ANCHOR.get().spawn(level, pos, MobSpawnType.EVENT);
            if (anchor == null) return;
        if (!anchor.blockPosition().equals(pos)) anchor.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            b.anchor = anchor.getUUID();
            setDirty();
        } else if (level.getEntity(b.anchor) instanceof StructureAnchorEntity found) {
            anchor = found;
        }
        if (anchor == null) return;
        anchor.ruined = b.health <= 0;
        String state = anchor.ruined ? " §4EN RUINAS" : !b.infected ? "" : b.biomass == 0
                ? " §ePURGADO " + b.cure * 100 / CURE_SECONDS + "%"
                : " §2INFECTADO " + b.biomass + (b.frozen > 0 ? " §3HIELO" : "");
        anchor.setCustomName(Component.literal(b.type.label + " " + b.level + state
                + (b.type.hasDefense() ? " §b" + bar(b.defense, b.maxDefense()) : "") + " §c" + bar(b.health, b.maxHealth())));
        anchor.setCustomNameVisible(true);
    }

    public void forgetAnchor(UUID id) {
        for (Building b : buildings) {
            if (id.equals(b.anchor)) {
                b.anchor = null;
                setDirty();
            }
        }
    }

    /** La puerta de las plantillas mira al sur; se gira hacia la calle que toque el lote. */
    private Rotation facingRoad(int cx, int cz, int size) {
        for (int i = 0; i < size; i++) {
            if (roads.containsKey(new Cell(cx + i, cz + size))) return Rotation.NONE;
        }
        for (int i = 0; i < size; i++) {
            if (roads.containsKey(new Cell(cx + i, cz - 1))) return Rotation.CLOCKWISE_180;
        }
        for (int i = 0; i < size; i++) {
            if (roads.containsKey(new Cell(cx - 1, cz + i))) return Rotation.CLOCKWISE_90;
            if (roads.containsKey(new Cell(cx + size, cz + i))) return Rotation.COUNTERCLOCKWISE_90;
        }
        return null;
    }

    private boolean roadOrGate(int cx, int cz, String gateAxis) {
        Building b = defenseAt(cx, cz);
        return roads.containsKey(new Cell(cx, cz))
                || b != null && b.type == BuildingType.GATE && b.arms.equals(gateAxis);
    }

    private String arms(Cell c) {
        String arms = "";
        if (roadOrGate(c.x(), c.z() - 1, "ew")) arms += "n";
        if (roadOrGate(c.x(), c.z() + 1, "ew")) arms += "s";
        if (roadOrGate(c.x() + 1, c.z(), "ns")) arms += "e";
        if (roadOrGate(c.x() - 1, c.z(), "ns")) arms += "w";
        return arms;
    }

    /** Elige la pieza según las calles vecinas. */
    private void paintRoad(ServerLevel level, Cell cell) {
        Boolean crosswalk = roads.get(cell);
        if (crosswalk == null) return;
        String arms = arms(cell);
        if (arms.isEmpty()) arms = "ew";
        String name = "calle_" + arms;
        if (crosswalk && (arms.equals("ns") || arms.equals("ew"))) name += "_paso";

        BlockPos from = corner(cell.x(), cell.z());
        StructureTemplate template = template(level, name);
        // Retira las farolas anteriores mirando solo las columnas donde pueden estar.
        for (int[] column : LAMP_COLUMNS) {
            for (int y = 1; y <= 5; y++) {
                BlockPos p = from.offset(column[0], y, column[1]);
                BlockState state = level.getBlockState(p);
                String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
                if (id.equals("createdeco") || state.is(Blocks.POLISHED_ANDESITE)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
        }
        template.placeInWorld(level, from, from, settings(Rotation.NONE), level.getRandom(), FLAGS);
    }

    private StructurePlaceSettings baseSettings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setKnownShape(true);
    }

    private StructurePlaceSettings settings(Rotation rotation) {
        return baseSettings(rotation).addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
    }

    /** Al reconstruir o reparar no se pisan embudos, cintas, tolvas ni muelles. */
    private static final StructureProcessor KEEP_GEAR = new StructureProcessor() {
        @Override
        public StructureTemplate.StructureBlockInfo process(LevelReader level, BlockPos offset, BlockPos pos,
                StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo placed,
                StructurePlaceSettings settings, StructureTemplate template) {
            return Blast.isPlayerGear(level.getBlockState(placed.pos())) ? null : placed;
        }

        @Override
        protected StructureProcessorType<?> getType() {
            return StructureProcessorType.NOP;
        }
    };

    private static boolean overlaps(BlockPos a, int aSide, BlockPos b, int bSide) {
        return a.getX() < b.getX() + bSide && b.getX() < a.getX() + aSide
                && a.getZ() < b.getZ() + bSide && b.getZ() < a.getZ() + aSide;
    }

    private boolean beingCleared(BlockPos from, int side) {
        return clearings.stream().anyMatch(job -> from.getX() < job.from.getX() + job.side && job.from.getX() < from.getX() + side
                && from.getZ() < job.from.getZ() + job.side && job.from.getZ() < from.getZ() + side);
    }

    private String startClearing(ServerLevel level, BlockPos clicked) {
        BlockPos from = ClearRules.ground(level, clicked, true);
        if (origin != null) {
            int cx = Math.floorDiv(clicked.getX() - origin.getX(), CELL);
            int cz = Math.floorDiv(clicked.getZ() - origin.getZ(), CELL);
            if (occupied(cx, cz) || poles.containsKey(new Cell(cx, cz))) return "Ese lote está ocupado";
            from = corner(cx, cz);
        }
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(CELL - 1, 0, CELL - 1))) return "Acércate";
        if (beingCleared(from, CELL)) return "Ya se está limpiando";
        String refusal = Ruins.get(level).blocks(level, from, CELL);
        if (refusal == null) refusal = Outposts.get(level).blocks(from, CELL);
        if (refusal == null) refusal = ClearRules.refusal(level, from);
        if (refusal != null) return refusal;
        Clearing job = new Clearing(from);
        job.layer = highestLayer(level, from, CELL);
        clearings.add(job);
        setDirty();
        return "Limpiando el terreno";
    }

    /** Capa (sobre el suelo del módulo) del bloque más alto que hay en él. */
    private static int highestLayer(ServerLevel level, BlockPos from, int side) {
        int top = from.getY();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                top = Math.max(top, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                        from.getX() + x, from.getZ() + z) - 1);
            }
        }
        return top - from.getY();
    }

    /** Derriba de arriba abajo por tramos; al final rellena los huecos del suelo. */
    private void clearStep(ServerLevel level) {
        List<BlockPos> hits = new ArrayList<>();
        List<BlockState> debris = new ArrayList<>();
        for (var it = clearings.iterator(); it.hasNext(); ) {
            Clearing job = it.next();
            BlockPos from = job.from;
            if (!level.isLoaded(from) || !level.isLoaded(from.offset(job.side - 1, 0, job.side - 1))) continue;
            List<BlockPos> broken = new ArrayList<>();
            BlockState material = null;
            // Las capas vacías o de solo vegetación no cuentan para el tramo.
            for (int slice = 0; job.layer > 0 && slice < CLEAR_SLICE; job.layer--) {
                boolean removed = false;
                for (int x = 0; x < job.side; x++) {
                    for (int z = 0; z < job.side; z++) {
                        BlockPos p = from.offset(x, job.layer, z);
                        BlockState state = level.getBlockState(p);
                        if (harvest(level, job, p)) {
                            removed = true;
                            broken.add(p);
                            if (state.getFluidState().isEmpty()) material = state;
                        }
                    }
                }
                if (removed) slice++;
            }
            if (material != null) {
                hits.add(broken.get(level.getRandom().nextInt(broken.size())));
                debris.add(material);
            }
            if (job.layer <= 0 && broken.isEmpty()) {
                for (int x = 0; x < job.side; x++) {
                    for (int z = 0; z < job.side; z++) {
                        BlockPos p = from.offset(x, 0, z);
                        if (level.getBlockState(p).canBeReplaced()) {
                            level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), FLAGS);
                        }
                    }
                }
                Blast.smoke(level, from, job.side);
                remember(level, from, job.side);
                it.remove();
            }
            setDirty();
        }
        for (int i = 0; i < CLEAR_BLASTS && !hits.isEmpty(); i++) {
            int n = level.getRandom().nextInt(hits.size());
            Blast.explode(level, hits.remove(n), debris.remove(n));
        }
    }

    /** Quita un bloque y suma lo que da. No toca bloques irrompibles. */
    private boolean harvest(ServerLevel level, Clearing job, BlockPos p) {
        BlockState state = level.getBlockState(p);
        if (state.isAir() || state.getDestroySpeed(level, p) < 0
                && state.getFluidState().isEmpty()) return false;
        if (state.hasBlockEntity()) {
            level.destroyBlock(p, true); // suelta el bloque y lo que guardaba
            return true;
        }
        var kind = TerrainSurvey.classify(state);
        // Las menas sobre el suelo se recogen; si quedaran, el lote no se podría construir.
        if (kind == Economy.Terrain.IRON) {
            iron++;
        } else if (kind == Economy.Terrain.COAL) {
            coal++;
        } else if (kind == Economy.Terrain.COPPER) {
            copper++;
        } else if (kind == Economy.Terrain.GOLD) {
            gold++;
        } else if (kind == Economy.Terrain.DIAMOND) {
            diamond++;
        } else if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)) {
            wood++;
        } else if (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.SANDSTONE) || state.is(BlockTags.STONE_BRICKS)) {
            if (++job.stoneRest >= 4) { // 1 de piedra por cada 4 bloques
                job.stoneRest = 0;
                stone++;
            }
        } else if (state.is(BlockTags.LEAVES)) {
            if (++job.leaves >= 12) {
                job.leaves = 0;
                food++;
            }
        } else if (state.is(BlockTags.CROPS) || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)) {
            food += 2;
        }
        level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        return !ClearRules.isVegetation(state);
    }

    private void remember(ServerLevel level, BlockPos from, int side) {
        recent.put(new Work(from.immutable(), side), level.getGameTime() + 300);
    }

    /**
     * Manda a las obras solo a civiles libres y cercanos (ver {@link CrewPlan}). Quien no tiene
     * obra se queda quieto. Es solo apariencia: no acelera nada.
     */
    private void sendWorkers(ServerLevel level) {
        recent.values().removeIf(until -> until < level.getGameTime());
        Set<Work> found = new java.util.LinkedHashSet<>();
        for (Building b : buildings) {
            if (!b.complete && !b.infected) found.add(new Work(corner(b.cx, b.cz), b.type.size * CELL));
        }
        for (Clearing job : clearings) found.add(new Work(job.from, job.side));
        found.addAll(recent.keySet());
        List<Work> works = new ArrayList<>(found);

        int[] crew = new int[works.size()];
        List<CivilEntity> free = new ArrayList<>();
        for (UUID id : civils) {
            if (!(level.getEntity(id) instanceof CivilEntity civil) || civil.fleeing() || civil.sick()) continue;
            BlockPos job = civil.workCenter();
            int at = -1;
            for (int i = 0; job != null && i < works.size(); i++) {
                if (works.get(i).center().equals(job)) at = i;
            }
            if (at >= 0) {
                crew[at]++; // ya está ocupado: se queda en su obra
            } else {
                civil.stopWork();
                free.add(civil);
            }
        }
        List<CrewPlan.Site> sites = new ArrayList<>();
        for (int i = 0; i < works.size(); i++) {
            BlockPos c = works.get(i).center();
            sites.add(new CrewPlan.Site(new CrewPlan.Spot(c.getX(), c.getZ()),
                    CrewPlan.size(works.get(i).side()), crew[i]));
        }
        int[] plan = CrewPlan.assign(free.stream()
                .map(c -> new CrewPlan.Spot(c.getX(), c.getZ())).toList(), sites);
        for (int i = 0; i < plan.length; i++) {
            if (plan[i] >= 0) free.get(i).work(works.get(plan[i]).from(), works.get(plan[i]).side());
        }
    }

    /** Quita todo lo que sobresale del suelo en un módulo (muralla vieja, escalera, rejas). */
    private void sweep(ServerLevel level, BlockPos from) {
        for (int x = 0; x < CELL; x++) {
            for (int z = 0; z < CELL; z++) {
                for (int y = 1; y <= 16; y++) {
                    BlockPos p = from.offset(x, y, z);
                    BlockState state = level.getBlockState(p);
                    // Se conservan cofres y máquinas; las carcasas de Create de la muralla sí se quitan.
                    if (!state.isAir() && !state.hasBlockEntity()) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
        }
    }

    /** Levanta una capa de cada obra. */
    private void build(ServerLevel level) {
        for (Building b : buildings) {
            if (b.complete) continue;
            BlockPos from = corner(b.cx, b.cz);
            int side = b.type.size * CELL;
            if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) continue;

            if (b.type == BuildingType.GATE && !b.swept) {
                sweep(level, from);
                b.swept = true;
            }
            StructureTemplate template = template(level, b.templateName());
            BlockPos pos = switch (b.rotation) {
                case CLOCKWISE_90 -> from.offset(side - 1, 0, 0);
                case CLOCKWISE_180 -> from.offset(side - 1, 0, side - 1);
                case COUNTERCLOCKWISE_90 -> from.offset(0, 0, side - 1);
                default -> from;
            };
            BoundingBox slice = new BoundingBox(from.getX(), from.getY() + b.layer, from.getZ(),
                    from.getX() + side - 1, from.getY() + b.layer, from.getZ() + side - 1);
            // Al mejorar, el aire de la plantilla sí se coloca para borrar la versión anterior.
            StructurePlaceSettings settings = b.renovating ? baseSettings(b.rotation) : settings(b.rotation);
            settings.addProcessor(KEEP_GEAR);
            template.placeInWorld(level, pos, pos, settings.setBoundingBox(slice),
                    level.getRandom(), FLAGS);
            b.layer++;
            b.complete = b.layer >= template.getSize().getY();
            if (b.complete) {
                if (!b.infected) log((b.renovating ? "Reparado o mejorado: " : "Terminado: ") + b.type.label + " " + where(b));
                b.renovating = false;
                if (b.type == BuildingType.GATE && b.closed && !b.infected) applyGate(level, b);
                if (b.type == BuildingType.WALL && !b.infected) applyLadder(level, b);
            }
            setDirty();
        }
    }

    /** Pasa materiales del inventario a los recursos globales. */
    public String deposit(ServerPlayer player) {
        if (buildings.stream().noneMatch(b -> b.type == BuildingType.DEPOSIT && b.usable())) {
            return "Necesitas un Depósito terminado";
        }
        int total = 0;
        for (ItemStack stack : player.getInventory().items) {
            int n = stack.getCount();
            if (stack.is(ItemTags.LOGS)) wood += n;
            else if (stack.is(Items.STONE) || stack.is(Items.COBBLESTONE)) stone += n;
            else if (stack.is(Items.GOLD_INGOT)) gold += n;
            else if (stack.is(Items.IRON_INGOT)) iron += n;
            else if (stack.is(Items.COPPER_INGOT)) copper += n;
            else if (stack.is(ItemTags.COALS)) coal += n;
            else if (stack.is(Items.DIAMOND)) diamond += n;
            else if (stack.has(DataComponents.FOOD)) food += n;
            else continue;
            total += n;
            stack.shrink(n);
        }
        setDirty();
        return "Depositados: " + total;
    }

    private int housing() {
        return buildings.stream().filter(Building::usable).mapToInt(b -> b.type.housing * b.level).sum()
                + rescued;
    }

    public void tick(ServerLevel level) {
        rescued = Ruins.get(level).rescued();
        timer++;
        if (timer % 20 == 0) {
            advanceResearch();
            PacketDistributor.sendToAllPlayers(new TroopNet.Progress(
                    researched, studying == null ? -1 : studying.ordinal(), Services.studiedSeconds(studiedPoints)));
        }
        if (timer % 20 == 0 && origin != null) {
            for (Building b : List.copyOf(buildings)) {
                if (!b.type.hasDefense() && b.health <= 0 && level.isLoaded(corner(b.cx, b.cz))) collapse(level, b);
            }
        }
        if (timer % 10 == 0) {
            build(level);
            clearStep(level);
        }
        if (timer % 4 == 0) demolishStep(level);
        if (timer % 20 == 0) sendWorkers(level);
        if (timer % 100 == 0 && origin != null) appointOfficials(level);
        if (timer % 20 == 0 && origin != null) {
            PacketDistributor.sendToAllPlayers(new Network.Tunnels(tunnelCells()));
            sendCargo();
        }
        if (timer % 40 == 0) AiService.sync(level.getServer());
        if (timer % 20 == 0) {
            besiege(level);
            purgeTick(level);
            boolean dark = blackout();
            energy = (int) Math.max(0, Math.min(storage(), energy + 20L * (generation() - demand())));
            if (!dark && blackout()) log("Apagón");
            Grid grid = grid();
            PacketDistributor.sendToAllPlayers(new Network.Power(energy, storage(), generation(), demand(),
                    grid.covered().stream().map(c -> new int[] {c.x(), c.z()}).toList(), grid.wires()));
        }
        if (timer % 20 == 0) {
            buildings.stream().filter(b -> b.complete || b.renovating).forEach(b -> refresh(level, b));
        }
        // La población es un número; solo unos pocos civiles se ven, para ahorrar recursos.
        if (timer % 100 == 0 && origin != null) {
            int room = Math.max(0, housing() - garrison.used()); // las tropas ocupan vivienda
            if (population > room) population = room;
            else if (population < room && !blackout()) population++;
            if (civils.size() < Math.min(population, Economy.MAX_VISIBLE_CIVILS)) spawnCivil(level);
            setDirty();
        }
        if (timer % 20 == 0 && origin != null) economyTick(level);
        if (timer % 20 == 0 && origin != null) trainTick(level);
        if (timer % 40 == 0) shoot(level);
        if (timer % 10 == 0 && origin != null) defenses.tick(level, emplacements(), this::pay);
        if (timer % 20 == 0) {
            PacketDistributor.sendToAllPlayers(new Network.Buildings(buildings.stream()
                    .map(b -> new Network.Info(b.type.ordinal(), b.cx, b.cz, b.level,
                            template(level, b.templateName()).getSize().getY(),
                            b.defense, b.maxDefense(), b.health, b.maxHealth(), b.complete, b.infected))
                    .toList()));
            PacketDistributor.sendToAllPlayers(new Network.Roads(roads.keySet().stream()
                    .map(c -> new int[] {c.x(), c.z()}).toList()));
            PacketDistributor.sendToAllPlayers(new Network.Sync(wood, stone, food, gold,
                    population, housing(), origin != null, origin == null ? BlockPos.ZERO : origin));
        }
    }

    // ---------- Economía ----------
    private int[] stock() {
        return new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
    }

    private void setStock(int[] s) {
        wood = s[0];
        stone = s[1];
        food = s[2];
        gold = s[3];
        iron = s[4];
        coal = s[5];
        copper = s[6];
        diamond = s[7];
    }

    private List<Cell> area(Building b) {
        int r = Economy.radius(b.type, b.level);
        List<Cell> cells = new ArrayList<>();
        for (int x = b.cx - r; x < b.cx + b.type.size + r; x++) {
            for (int z = b.cz - r; z < b.cz + b.type.size + r; z++) cells.add(new Cell(x, z));
        }
        return cells;
    }

    private void survey(ServerLevel level, Cell cell) {
        int[] count = TerrainSurvey.scan(level, corner(cell.x(), cell.z()));
        if (count != null) surveys.put(cell, count);
    }

    private void surveyAround(ServerLevel level, Building b) {
        area(b).forEach(cell -> survey(level, cell));
    }

    /** Cada módulo lo explota un solo edificio de cada tipo, como en TAB. */
    private List<Economy.Unit> units(List<Building> active) {
        Map<BuildingType, Set<Cell>> claimed = new HashMap<>();
        List<Economy.Unit> units = new ArrayList<>();
        for (Building b : active) {
            int[] terrain = new int[Economy.Terrain.values().length];
            if (Economy.isProducer(b.type)) {
                for (Cell cell : area(b)) {
                    if (occupied(cell.x(), cell.z())
                            || !claimed.computeIfAbsent(b.type, t -> new HashSet<>()).add(cell)) continue;
                    int[] count = surveys.get(cell);
                    if (count != null) for (int i = 0; i < terrain.length; i++) terrain[i] += count[i];
                }
            }
            units.add(new Economy.Unit(b.type, b.level, terrain));
        }
        return units;
    }

    /** Se llama una vez por segundo. */
    private void economyTick(ServerLevel level) {
        // Vuelve a medir un módulo por segundo: talar o explotar cambia la producción.
        List<Cell> wanted = buildings.stream().filter(b -> Economy.isProducer(b.type))
                .flatMap(b -> area(b).stream()).distinct().toList();
        if (!wanted.isEmpty()) survey(level, wanted.get(Math.floorMod(surveyCursor++, wanted.size())));

        List<Building> active = buildings.stream().filter(b -> b.usable() && b.complete).toList();
        int[] stock = stock();
        Economy.Report report = Economy.cycle(units(active), population, stock, unpaid);
        int bonus = 0;
        for (int i = 0; i < active.size(); i++) {
            Building b = active.get(i);
            if (b.type == BuildingType.SCHOOL && report.staffed()[i]) {
                bonus = Math.max(bonus, Services.schoolBonus(b.level, true));
            }
        }
        schoolBonus = bonus;
        if (timer % (Services.HOSPITAL_PERIOD_SECONDS * 20) == 0) hospitalTick(level, active, report);
        if (++cycleSeconds >= Economy.CYCLE_SECONDS) {
            cycleSeconds = 0;
            Economy.apply(stock, divert(active, report), report.cap());
            reclaim(stock, report.cap());
            setStock(stock);
            setDirty();
        }

        coalPower = 0;
        for (int i = 0; i < active.size(); i++) {
            if (active.get(i).type == BuildingType.COAL_PLANT && report.staffed()[i]) {
                coalPower += 200 * active.get(i).level;
            }
        }

        // Impuestos y gastos: una vez por día de Minecraft (dormir también cambia de día).
        long today = level.getDayTime() / 24000L;
        if (day >= 0 && today > day) {
            int army = garrison.upkeep();
            var paid = Economy.settle(gold - army, report);
            gold = stock[Economy.Resource.GOLD.ordinal()] = paid.gold();
            unpaid = paid.unpaid();
            if (unpaid) log("No alcanzó el oro para pagar los gastos");
            Component message = Component.literal("Nuevo día: impuestos +" + report.income() + " oro, gastos -"
                    + (report.expenses() + army) + (unpaid ? ". No alcanzó: producción a la mitad" : ""));
            level.players().forEach(p -> p.displayClientMessage(message, false));
        }
        if (day != today) {
            day = today;
            setDirty();
        }

        List<Network.Yield> yields = new ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            Building b = active.get(i);
                        StringBuilder text = new StringBuilder();
            int[] out = report.output().get(i);
            for (Economy.Resource r : Economy.Resource.values()) {
                int v = out[r.ordinal()];
                if (v != 0) text.append(v > 0 ? "+" : "").append(v).append(' ').append(r.label).append('\n');
            }
            if (!report.staffed()[i]) text.append(b.type == BuildingType.COAL_PLANT ? "Sin obreros o carbón" : "Faltan obreros");
            else if (text.isEmpty() && Economy.isProducer(b.type)) text.append("Sin recursos cerca\n");
            if (report.taxes()[i] > 0) text.append("\n+").append(report.taxes()[i]).append(" oro/día");
            if (report.costs()[i] > 0) text.append("\n-").append(report.costs()[i]).append(" oro/día");
            if (b.type.housing > 0 && report.taxes()[i] == 0) text.append("\nSin habitantes");
            if (b.type == BuildingType.SCHOOL && report.staffed()[i]) {
                text.append("\n+").append(Services.schoolBonus(b.level, true))
                        .append("% velocidad de investigación");
            }
            if (b.type == BuildingType.HOSPITAL && report.staffed()[i]) {
                text.append("\nCura ").append(Services.hospitalHeal(b.level, true)).append(" vida cada ")
                        .append(Services.HOSPITAL_PERIOD_SECONDS).append(" s a tropas cercanas");
            }
            yields.add(new Network.Yield(b.cx, b.cz, text.toString().strip()));
        }
        if (SwBridge.available()) warfareTick(level, active, report);
        PacketDistributor.sendToAllPlayers(new Network.Econ(stock(), report.net(), report.cap(), population,
                report.jobs(), Economy.CYCLE_SECONDS - cycleSeconds, report.income(), report.expenses() + garrison.upkeep(),
                DayCycle.secondsLeft(level), yields));
    }

    /** Una vez cada 5 s: los Hospitales activos y con obreros curan a las tropas vivas de su entorno. */
    private void hospitalTick(ServerLevel level, List<Building> active, Economy.Report report) {
        for (int i = 0; i < active.size(); i++) {
            Building b = active.get(i);
            if (b.type != BuildingType.HOSPITAL || !report.staffed()[i]) continue;
            int heal = Services.hospitalHeal(b.level, true);
            if (heal <= 0) continue;
            AABB area = lot(b).inflate(Services.HOSPITAL_RADIUS);
            for (var s : level.getEntitiesOfClass(com.ejemplo.rtscolony.army.SoldierEntity.class, area,
                    e -> e.isAlive() && !e.kind().isMachine() && e.getHealth() < e.getMaxHealth())) {
                s.heal(heal);
            }
        }
    }

    // ---------- Superb Warfare ----------
    private static final int CHARGE_SECONDS = 5;
    private static final int CHARGE_PER_LEVEL = 50_000; // energía de vehículo por recarga
    private static final int CHARGE_RATIO = 20;         // 1 FE de la colonia = 20 del vehículo

    /** Encarga un vehículo (tarda) o entrega suministros al jugador (al momento). */
    public String produce(ServerPlayer player, int cx, int cz, SwProduct p) {
        if (!SwBridge.available()) return "Falta Superb Warfare";
        Building b = buildings.stream()
                .filter(x -> x.cx == cx && x.cz == cz && x.type == p.building)
                .findFirst().orElse(null);
        if (b == null || !b.usable() || !b.complete) return "Ese edificio no está activo";
        if (!has(p.research)) return "Falta investigar " + p.research.label;
        if (b.level < p.level) return "Mejora el edificio a nivel " + p.level;
        if (blackout()) return "Apagón: falta FE en la red";
        if (p.isVehicle() && b.order != null) return "Ya está fabricando: " + b.order.label;
        if (p.runway > 0 && runway(b, p.runway) == null) {
            return "Necesita " + p.runway + " tramos de pista rectos junto al aeropuerto";
        }
        if (!pay(p.cost())) return "Faltan recursos";
        setDirty();
        if (p.isVehicle()) {
            b.order = p;
            b.orderLeft = p.seconds;
            b.buyer = player.getUUID();
            return "Fabricando " + p.label + " (" + p.seconds + " s)";
        }
        if (!SwBridge.give(player, p.id, p.count)) {
            refundAll(p.cost());
            return "Tu versión de Superb Warfare no tiene ese objeto";
        }
        return "Entregado: " + p.count + " x " + p.label;
    }

    /** Botín por exterminar una horda. */
    void reward(int moreWood, int moreStone, int moreFood) {
        wood += moreWood;
        stone += moreStone;
        food += moreFood;
        setDirty();
    }

    private void refundAll(int[] cost) {
        int[] stock = stock();
        for (int i = 0; i < stock.length; i++) stock[i] += cost[i];
        setStock(stock);
    }

    /** Una vez por segundo: avanza pedidos, entrega y recarga vehículos aparcados. */
    private void warfareTick(ServerLevel level, List<Building> active, Economy.Report report) {
        for (int i = 0; i < active.size(); i++) {
            Building b = active.get(i);
            if (b.order == null || blackout() || !report.staffed()[i]) continue;
            if (b.orderLeft > 0) {
                b.orderLeft--;
                setDirty();
            }
            if (b.orderLeft == 0 && deliver(level, b)) {
                Component message = Component.literal("Entregado: " + b.order.label);
                level.players().forEach(p -> p.displayClientMessage(message, false));
                b.order = null;
                b.buyer = null;
                setDirty();
            }
        }
        if (level.getGameTime() % (20 * CHARGE_SECONDS) < 20) chargeVehicles(level, active);
        fuelStations(level, active);
        PacketDistributor.sendToAllPlayers(new SwNet.Orders(buildings.stream()
                .filter(b -> b.order != null)
                .map(b -> new int[] {b.cx, b.cz, b.order.ordinal(), b.orderLeft})
                .toList()));
    }

    private static final int PUMP_PER_LEVEL = 20_000; // energía por surtidor y segundo

    /**
     * Gasolinera: pasa energía de la red a sus estaciones de carga. Superb Warfare se encarga
     * de recargar los vehículos cercanos y el objeto puesto en la estación.
     */
    private void fuelStations(ServerLevel level, List<Building> active) {
        if (blackout()) return;
        for (Building b : active) {
            if (b.type != BuildingType.GAS) continue;
            BlockPos from = corner(b.cx, b.cz);
            if (!level.isLoaded(from) || !level.isLoaded(from.offset(CELL - 1, 0, CELL - 1))) continue;
            for (BlockPos p : BlockPos.betweenClosed(from.above(), from.offset(CELL - 1, 3, CELL - 1))) {
                if (!SwBridge.isChargingStation(level.getBlockState(p))) continue;
                int offer = Math.min(PUMP_PER_LEVEL * b.level,
                        Math.max(0, energy - storage() / 2) * CHARGE_RATIO);
                if (offer <= 0) return;
                int added = SwBridge.feed(level, p, offer);
                if (added == 0) continue;
                energy = Math.max(0, energy - (added + CHARGE_RATIO - 1) / CHARGE_RATIO);
                setDirty();
            }
        }
    }

    private AABB lotBox(Building b) {
        BlockPos from = corner(b.cx, b.cz);
        int side = b.type.size * CELL;
        return new AABB(from.getX(), from.getY(), from.getZ(),
                from.getX() + side, from.getY() + 24, from.getZ() + side);
    }

    private void chargeVehicles(ServerLevel level, List<Building> active) {
        for (Building b : active) {
            if (!b.type.isWarfare() || b.type == BuildingType.WAR_LAB) continue;
            if (!level.isLoaded(corner(b.cx, b.cz))) continue;
            int budget = CHARGE_PER_LEVEL * b.level;
            for (var vehicle : SwBridge.vehicles(level, lotBox(b))) {
                // Solo se usa la mitad alta de la reserva: recargar nunca provoca un apagón.
                int give = Math.min(budget, Math.max(0, energy - storage() / 2) * CHARGE_RATIO);
                if (give <= 0) break;
                int added = SwBridge.charge(vehicle, give);
                if (added == 0) continue;
                budget -= added;
                energy = Math.max(0, energy - (added + CHARGE_RATIO - 1) / CHARGE_RATIO);
                setDirty();
            }
        }
    }

    /** Punto local de una plantilla (puerta al sur) llevado a la orientación del edificio. */
    private BlockPos local(Building b, int x, int z) {
        int last = b.type.size * CELL - 1;
        return switch (b.rotation) {
            case CLOCKWISE_90 -> new BlockPos(last - z, 0, x);
            case CLOCKWISE_180 -> new BlockPos(last - x, 0, last - z);
            case COUNTERCLOCKWISE_90 -> new BlockPos(z, 0, last - x);
            default -> new BlockPos(x, 0, z);
        };
    }

    private boolean deliver(ServerLevel level, Building b) {
        SwProduct p = b.order;
        BlockPos from = corner(b.cx, b.cz);
        int side = b.type.size * CELL;
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) return false;

        if (p.runway > 0) {
            Strip strip = runway(b, p.runway);
            if (strip == null) return false;
            BlockPos start = strip.start();
            return level.isLoaded(start) && SwBridge.spawnVehicle(level, p.id, start.getX() + 0.5,
                    start.getY() + 1.1, start.getZ() + 0.5, strip.heading().toYRot(), b.buyer);
        }
        float yaw = switch (b.rotation) { // mirando hacia la calle
            case CLOCKWISE_90 -> 90;
            case CLOCKWISE_180 -> 180;
            case COUNTERCLOCKWISE_90 -> -90;
            default -> 0;
        };
        if (p.building == BuildingType.NAVAL_YARD) {
            BlockPos water = water(level, from.offset(side / 2, 0, side / 2));
            return water != null && SwBridge.spawnVehicle(level, p.id, water.getX() + 0.5,
                    water.getY() + 1.0, water.getZ() + 0.5, yaw, b.buyer);
        }
        // Varios puestos en la plataforma: se usa el primero libre.
        int mid = side / 2, far = side * 2 / 3;
        for (int[] spot : new int[][] {{mid, far}, {side / 4, far}, {side * 3 / 4, far}}) {
            BlockPos at = from.offset(local(b, spot[0], spot[1]));
            if (SwBridge.spawnVehicle(level, p.id, at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5,
                    yaw, b.buyer)) return true;
        }
        return false;
    }

    /** Agua abierta de 5x5 cerca del astillero, o null. */
    private BlockPos water(ServerLevel level, BlockPos center) {
        BlockPos best = null;
        for (int x = -24; x <= 24; x += 3) {
            for (int z = -24; z <= 24; z += 3) {
                for (int y = 0; y >= -4; y--) {
                    BlockPos p = center.offset(x, y, z);
                    if (best != null && p.distSqr(center) >= best.distSqr(center)) continue;
                    if (level.isLoaded(p) && openWater(level, p)) best = p;
                }
            }
        }
        return best;
    }

    private boolean openWater(ServerLevel level, BlockPos p) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos q = p.offset(x, 0, z);
                if (!level.isLoaded(q) || !level.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)
                        || !level.getBlockState(q.above()).isAir()) return false;
            }
        }
        return true;
    }

    private Building runwayAt(int cx, int cz) {
        return buildings.stream()
                .filter(b -> b.type == BuildingType.RUNWAY && b.cx == cx && b.cz == cz)
                .findFirst().orElse(null);
    }

    /** Orienta cada tramo según sus vecinos y repinta los que cambian. */
    private void alignRunways(int cx, int cz) {
        for (int[] o : new int[][] {{0, 0}, {0, -1}, {0, 1}, {1, 0}, {-1, 0}}) {
            Building b = runwayAt(cx + o[0], cz + o[1]);
            if (b == null) continue;
            boolean alongX = runwayAt(b.cx - 1, b.cz) != null || runwayAt(b.cx + 1, b.cz) != null;
            boolean alongZ = runwayAt(b.cx, b.cz - 1) != null || runwayAt(b.cx, b.cz + 1) != null;
            String arms = alongZ && !alongX ? "ns" : "ew";
            if (!arms.equals(b.arms)) {
                b.arms = arms;
                rebuild(b);
            }
        }
    }

    /** Cabecera de despegue y sentido. */
    private record Strip(BlockPos start, Direction heading) {}

    /** Recta de pista terminada, de al menos min tramos, que toque el aeropuerto. */
    private Strip runway(Building airport, int min) {
        for (Cell cell : ring(airport)) {
            for (Direction axis : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                int dx = axis.getStepX(), dz = axis.getStepZ();
                if (!paved(cell.x(), cell.z())) continue;
                int back = 0, ahead = 0;
                while (back < 40 && paved(cell.x() - dx * (back + 1), cell.z() - dz * (back + 1))) back++;
                while (ahead < 40 && paved(cell.x() + dx * (ahead + 1), cell.z() + dz * (ahead + 1))) ahead++;
                if (back + ahead + 1 < min) continue;
                // Sale desde el extremo más cercano al aeropuerto hacia el lado largo.
                boolean forward = back <= ahead;
                int end = forward ? -back : ahead;
                BlockPos start = corner(cell.x() + dx * end, cell.z() + dz * end).offset(CELL / 2, 0, CELL / 2);
                return new Strip(start, forward ? axis : axis.getOpposite());
            }
        }
        return null;
    }

    private boolean paved(int cx, int cz) {
        Building b = runwayAt(cx, cz);
        return b != null && b.complete;
    }

    /** Armas avanzadas con personal y energía, y vagones de guerra sobre la vía. */
    private List<Defenses.Post> emplacements() {
        if (blackout()) return List.of();
        List<Building> active = buildings.stream().filter(b -> b.usable() && b.complete).toList();
        Economy.Report report = Economy.cycle(units(active), population, stock(), unpaid);
        List<Defenses.Post> posts = new java.util.ArrayList<>();
        for (int i = 0; i < active.size(); i++) {
            Building b = active.get(i);
            int height = switch (b.type) {
                case MG_NEST -> 9;
                case MISSILE_SILO -> 14;
                case AIRSHIP_DOCK -> 26;
                case TESLA_SPIRE -> 30;
                default -> 0;
            };
            if (height == 0 || !report.staffed()[i]) continue;
            int half = b.type.size * CELL / 2;
            posts.add(new Defenses.Post(b.type, corner(b.cx, b.cz).offset(half, height, half), b.level));
        }
        transit.trains.forEach((cell, name) -> {
            BuildingType car = BuildingType.valueOf(name);
            if (car == BuildingType.CAR_TURRET || car == BuildingType.CAR_MISSILE) {
                posts.add(new Defenses.Post(car, corner(cell.x(), cell.z()).offset(CELL / 2, 9, CELL / 2), 1));
            }
        });
        return posts;
    }

    /** Las ballestas disparan al enemigo más cercano; no usan IA propia. */
    private void shoot(ServerLevel level) {
        if (origin == null) return;
        List<Building> active = buildings.stream().filter(b -> b.usable() && b.complete).toList();
        Economy.Report report = null;
        for (int i = 0; i < active.size(); i++) {
            Building b = active.get(i);
            if (b.type != BuildingType.BALLISTA) continue;
            if (report == null) report = Economy.cycle(units(active), population, stock(), unpaid);
            if (!report.staffed()[i] || blackout()) continue;
            BlockPos top = corner(b.cx, b.cz).offset(CELL / 2, 6 + b.level * 2, CELL / 2);
            if (!level.isLoaded(top)) continue;
            double range = 24 + 8 * b.level;
            var target = level.getEntitiesOfClass(Mob.class, new AABB(top).inflate(range),
                            m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive()
                                    && !(m instanceof RuinTargetEntity)).stream()
                    .min(Comparator.comparingDouble(m -> m.distanceToSqr(top.getX(), top.getY(), top.getZ())))
                    .orElse(null);
            if (target == null) continue;
            var from = net.minecraft.world.phys.Vec3.atCenterOf(top);
            CombatFx.send(level, CombatFx.Kind.BOLT, from, target.getEyePosition(), 0);
            // Daño en área: completo al blanco, 60 % a los enemigos de alrededor.
            var hit = target.position();
            double radius = 2.5 + 0.5 * b.level;
            for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(hit, hit).inflate(radius),
                    m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive()
                            && !(m instanceof RuinTargetEntity) && m.position().distanceToSqr(hit) <= radius * radius)) {
                m.hurt(level.damageSources().generic(), (m == target ? 6.0F : 3.6F) * b.level);
            }
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, hit.x, hit.y + 1, hit.z,
                    3, radius / 3, 0.2, radius / 3, 0);
            level.playSound(null, top, net.minecraft.sounds.SoundEvents.CROSSBOW_SHOOT,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.8F);
        }
    }

    private void spawnCivil(ServerLevel level) {
        Building hall = buildings.stream()
                .filter(b -> b.type == BuildingType.TOWN_HALL && b.usable()).findFirst().orElse(null);
        if (hall == null) return;
        BlockPos door = corner(hall.cx, hall.cz).offset(CELL, 1, CELL * 2 - 2);
        // Ya no pasean: se reparten frente a la puerta para que no aparezcan uno encima de otro.
        BlockPos spot = door.offset(level.random.nextInt(11) - 5, 0, level.random.nextInt(2));
        if (!level.isLoaded(spot) || !isFree(level, spot) || !isFree(level, spot.above())) spot = door;
        if (!level.isLoaded(spot) || !isFree(level, spot) || !isFree(level, spot.above())) return;
        CivilEntity civil = RtsColony.CIVIL.get().spawn(level, spot, MobSpawnType.EVENT);
        if (civil != null) {
            civils.add(civil.getUUID());
        }
    }

    private boolean isFree(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private boolean has(Research r) {
        return r == null || (researched & 1L << r.ordinal()) != 0;
    }

    /** Inicia una investigación; se paga al empezar y solo avanza con un Laboratorio activo. */
    public String study(Research r) {
        if (r.lab() == BuildingType.WAR_LAB && !SwBridge.available()) return "Falta Superb Warfare";
        if (!hasLab(r)) {
            return "Necesitas un " + r.lab().label + " activo" + (r.labLevel > 1 ? " de nivel " + r.labLevel : "");
        }
        if (r.reserved()) return "Esa investigación no existe";
        if (has(r)) return "Ya está investigado";
        if (studying != null) return "Ya se está investigando " + studying.label;
        if (!has(r.requires)) return "Antes investiga " + r.requires.label;
        if (!pay(r.cost())) return "Faltan recursos";
        studying = r;
        studiedPoints = 0;
        setDirty();
        return "Investigando " + r.label;
    }

    private boolean hasActive(BuildingType type) {
        return buildings.stream().anyMatch(b -> b.type == type && b.usable());
    }

    private boolean hasLab(Research r) {
        return buildings.stream().anyMatch(b -> b.type == r.lab() && b.usable() && b.level >= r.labLevel);
    }

    /** Cobra un costo en el orden de Economy.Resource; no cobra nada si no alcanza. */
    private boolean pay(int[] cost) {
        int[] stock = stock();
        for (int i = 0; i < stock.length; i++) {
            if (stock[i] < cost[i]) return false;
        }
        for (int i = 0; i < stock.length; i++) stock[i] -= cost[i];
        setStock(stock);
        return true;
    }

    private void advanceResearch() {
        if (studying == null || blackout() || !hasLab(studying)) return;
        studiedPoints = Services.advanceStudy(studiedPoints, studying.seconds, schoolBonus);
        if (Services.studyDone(studiedPoints, studying.seconds)) {
            researched |= 1L << studying.ordinal();
            log("Investigación lista: " + studying.label);
            studying = null;
            studiedPoints = 0;
        }
        setDirty();
    }

    /** Pone una unidad en la cola de su edificio, cobrando recursos y habitantes. */
    public String recruit(ServerPlayer player, int cx, int cz, UnitKind kind) {
        Building barracks = buildingCorner(cx, cz);
        if (barracks == null || barracks.type != kind.building || !barracks.usable()) return "Ese edificio no está activo";
        if (kind.retired()) return "Esa unidad ya no se recluta";
        if (!has(kind.research)) return "Falta investigar " + kind.research.label;
        if (kind.gun != null && !com.ejemplo.rtscolony.army.Army.hasGuns()) return "Falta TACZ";
        var site = new Garrison.Site(cx, cz);
        if (garrison.queues.getOrDefault(site, List.of()).size() >= Garrison.MAX_QUEUE) return "La cola está llena";
        if (garrison.used() + kind.supply() > armyLimit()) return "Límite de ejército alcanzado";
        if (population < kind.supply()) return "Faltan habitantes";
        if (wood < kind.wood || stone < kind.stone || food < kind.food) return "Faltan recursos";
        wood -= kind.wood;
        stone -= kind.stone;
        food -= kind.food;
        population -= kind.supply();
        garrison.queues.computeIfAbsent(site, s -> new ArrayList<>())
                .add(new Garrison.Job(kind, player.getUUID(), kind.trainSeconds()));
        setDirty();
        return kind.label + " en entrenamiento";
    }

    private Building buildingCorner(int cx, int cz) {
        return buildings.stream().filter(b -> b.cx == cx && b.cz == cz).findFirst().orElse(null);
    }

    /** 12 plazas de base y 8 más por cada nivel de edificio militar activo. */
    public int armyLimit() {
        int levels = buildings.stream().filter(b -> b.usable() && switch (b.type) {
            case BARRACKS, RIFLE_RANGE, ARMORY, SNIPER_POST, TESLA_LAB, TITAN_FORGE, KENNEL, WORKSHOP -> true;
            default -> false;
        }).mapToInt(b -> b.level).sum();
        return Math.min(120, 12 + 8 * levels);
    }

    private void refundJob(Garrison.Job job) {
        wood += job.kind.wood;
        stone += job.kind.stone;
        food += job.kind.food;
        population += job.kind.supply();
    }

    public void cancelTraining(int cx, int cz, int index) {
        var site = new Garrison.Site(cx, cz);
        var queue = garrison.queues.get(site);
        if (queue == null || index < 0 || index >= queue.size()) return;
        refundJob(queue.remove(index));
        if (queue.isEmpty()) garrison.queues.remove(site);
        setDirty();
    }

    public String setRally(int cx, int cz, BlockPos pos) {
        Building b = buildingCorner(cx, cz);
        if (b == null) return "No hay edificio";
        garrison.rally.put(new Garrison.Site(cx, cz), pos);
        setDirty();
        return "Punto de reunión fijado";
    }

    /** La tropa murió o fue licenciada. */
    public void release(UUID soldier) {
        if (garrison.roster.remove(soldier) != null) setDirty();
    }

    /** Alta en el censo de tropas de partidas anteriores. */
    public void enlist(UUID soldier, UnitKind kind) {
        if (garrison.roster.putIfAbsent(soldier, kind) == null) setDirty();
    }

    /** El civil licenciado vuelve a la ciudad. */
    public void discharge(UUID soldier) {
        UnitKind kind = garrison.roster.remove(soldier);
        if (kind != null) population += kind.supply();
        setDirty();
    }

    /** Una vez por segundo: avanza la primera unidad de cada cola. */
    private void trainTick(ServerLevel level) {
        for (var it = garrison.queues.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            var queue = entry.getValue();
            var site = entry.getKey();
            Building b = buildingCorner(site.cx(), site.cz());
            queue.removeIf(job -> { // demolido: se devuelve todo
                if (b != null && b.type == job.kind.building) return false;
                refundJob(job);
                setDirty();
                return true;
            });
            if (!queue.isEmpty() && b.usable()) {
                Garrison.Job job = queue.get(0);
                if (job.left > 0) job.left--;
                if (job.left <= 0 && deploy(level, b, job)) queue.remove(0);
                setDirty();
            }
            if (queue.isEmpty()) it.remove();
        }
        garrison.rally.keySet().removeIf(s -> buildingCorner(s.cx(), s.cz()) == null);
        sendArmy(level);
    }

    private boolean deploy(ServerLevel level, Building b, Garrison.Job job) {
        int side = b.type.size * CELL;
        int x = b.cx * CELL, z = b.cz * CELL;
        BlockPos front = switch (b.rotation) { // justo fuera de la puerta, sobre la calle
            case CLOCKWISE_180 -> origin.offset(x + side / 2, 0, z - 2);
            case CLOCKWISE_90 -> origin.offset(x - 2, 0, z + side / 2);
            case COUNTERCLOCKWISE_90 -> origin.offset(x + side + 1, 0, z + side / 2);
            default -> origin.offset(x + side / 2, 0, z + side + 1);
        };
        if (!level.isLoaded(front)) return false;
        BlockPos spot = level.getHeightmapPos(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, front);
        UUID id = com.ejemplo.rtscolony.army.Army.spawn(level, job.owner, spot, job.kind,
                garrison.rally.get(new Garrison.Site(b.cx, b.cz)));
        if (id == null) { // arma no instalada: se devuelve
            refundJob(job);
            return true;
        }
        garrison.roster.put(id, job.kind);
        log("Reclutado: " + job.kind.label);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(job.owner);
        if (owner != null) PacketDistributor.sendToPlayer(owner, new TroopNet.Ready(job.kind.ordinal()));
        return true;
    }

    private void sendArmy(ServerLevel level) {
        List<TroopNet.Training> list = new ArrayList<>();
        garrison.queues.forEach((site, queue) -> list.add(new TroopNet.Training(site.cx(), site.cz(),
                queue.stream().map(j -> j.kind.ordinal()).toList(), queue.get(0).left)));
        List<TroopNet.Rally> points = new ArrayList<>();
        garrison.rally.forEach((site, pos) -> points.add(new TroopNet.Rally(site.cx(), site.cz(), pos.getX(), pos.getZ())));
        PacketDistributor.sendToAllPlayers(new TroopNet.ArmyInfo(garrison.used(), armyLimit(), garrison.upkeep(),
                list, points));
    }

    /** Huella de un edificio, para quien ataque la ciudad desde fuera (ver compat). */
    public record Site(BlockPos from, int side, boolean townHall, boolean standing) {
        public BlockPos center() {
            return from.offset(side / 2, 1, side / 2);
        }

        /** Punto del lote más cercano, a nivel de calle. */
        public BlockPos closest(BlockPos p) {
            return new BlockPos(Math.max(from.getX(), Math.min(from.getX() + side - 1, p.getX())), from.getY() + 1,
                    Math.max(from.getZ(), Math.min(from.getZ() + side - 1, p.getZ())));
        }

        /** Distancia horizontal al cuadrado hasta el lote. */
        public double distanceSqr(BlockPos p) {
            BlockPos c = closest(p);
            double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
            return dx * dx + dz * dz;
        }

        public boolean within(BlockPos p, int margin) {
            return p.getX() >= from.getX() - margin && p.getX() < from.getX() + side + margin
                    && p.getZ() >= from.getZ() - margin && p.getZ() < from.getZ() + side + margin
                    && p.getY() >= from.getY() - margin && p.getY() <= from.getY() + 60 + margin;
        }
    }

    public List<Site> sites() {
        if (origin == null) return List.of();
        return buildings.stream().filter(b -> b.type != BuildingType.RUNWAY).map(b -> new Site(corner(b.cx, b.cz), b.type.size * CELL,
                b.type == BuildingType.TOWN_HALL, b.health > 0)).toList();
    }

    /** Resumen para que los NPC con personalidad sepan qué pasa. */
    public String summary() {
        Map<String, Integer> count = new java.util.TreeMap<>();
        for (Building b : buildings) {
            count.merge(b.type.name() + (b.infected ? " (infectado)" : ""), 1, Integer::sum);
        }
        String done = java.util.Arrays.stream(Research.values()).filter(this::has)
                .map(r -> r.label).collect(java.util.stream.Collectors.joining(", "));
        return "madera " + wood + ", piedra " + stone + ", comida " + food + ", civiles " + population
                + "/" + housing() + (blackout() ? ", APAGÓN" : "") + ". Edificios: " + count
                + ". Investigado: " + (done.isEmpty() ? "nada" : done) + ".";
    }

    // ---------- Purga de edificios infectados ----------

    private static final int CURE_SECONDS = 20, SPREAD_SECONDS = 30, REACH_PURGE = 8;

    private static int biomassOf(Building b) {
        return 40 * b.type.size * b.level;
    }

    private AABB lot(Building b) {
        BlockPos from = corner(b.cx, b.cz);
        int side = b.type.size * CELL;
        return new AABB(from.getX(), from.getY() - 2, from.getZ(), from.getX() + side, from.getY() + 24,
                from.getZ() + side);
    }

    /** Una vez por segundo: quemar, congelar, propagar y restaurar. */
    private void purgeTick(ServerLevel level) {
        for (Building b : List.copyOf(buildings)) {
            if (!b.infected || !level.isLoaded(corner(b.cx, b.cz))) continue;
            int burn = 0;
            boolean cryo = false, engineer = false, medic = false;
            for (var s : level.getEntitiesOfClass(com.ejemplo.rtscolony.army.SoldierEntity.class,
                    lot(b).inflate(REACH_PURGE))) {
                switch (s.kind()) {
                    case FLAMER -> burn += 4;
                    case ACID -> burn += 3;
                    case CRYO -> cryo = true;
                    case ENGINEER -> engineer = true;
                    case MEDIC -> medic = true;
                    default -> {}
                }
            }
            BlockPos center = corner(b.cx, b.cz).offset(b.type.size * CELL / 2, 2, b.type.size * CELL / 2);
            if (cryo) b.frozen = 30;
            else if (b.frozen > 0) b.frozen--;
            if (b.biomass > 0) {
                if (burn > 0) {
                    b.biomass = Math.max(0, b.biomass - burn);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, center.getX(), center.getY(),
                            center.getZ(), 30, b.type.size * 5, 2, b.type.size * 5, 0.02);
                    if (b.biomass == 0) log("Biomasa eliminada: " + b.type.label + " " + where(b));
                } else if (b.frozen == 0 && level.getGameTime() % (SPREAD_SECONDS * 20L) < 20) {
                    spread(level, b);
                }
                if (b.frozen > 0) {
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, center.getX(),
                            center.getY(), center.getZ(), 20, b.type.size * 5, 2, b.type.size * 5, 0);
                }
            } else if (engineer && medic && ++b.cure >= CURE_SECONDS) {
                b.infected = false;
                b.cure = b.frozen = 0;
                b.restore(); // conserva el nivel
                startRenovation(b);
                log("Restaurado: " + b.type.label + " " + where(b));
            }
            setDirty();
        }
    }

    /** La infección muerde la defensa de los edificios que se tocan con este. */
    private void spread(ServerLevel level, Building source) {
        for (Building b : List.copyOf(buildings)) {
            if (b == source || b.infected || b.health <= 0 || b.type == BuildingType.RUNWAY) continue;
            boolean touches = b.cx <= source.cx + source.type.size && source.cx <= b.cx + b.type.size
                    && b.cz <= source.cz + source.type.size && source.cz <= b.cz + b.type.size;
            if (touches) damage(level, corner(b.cx, b.cz), 10);
        }
    }

    // ---------- Infectados de dentro ----------

    private static final int MAX_RISEN = 24;

    /** Quienes vivían o trabajaban en un edificio destruido se levantan como zombis. */
    private void turnOccupants(ServerLevel level, Building b) {
        int people = Math.min(population, b.type.housing * b.level + Economy.jobs(b.type));
        if (people <= 0) return;
        population -= people;
        BlockPos from = corner(b.cx, b.cz);
        int side = b.type.size * CELL;
        int risen = Math.min(people, MAX_RISEN);
        for (int i = 0; i < risen; i++) {
            int along = level.random.nextInt(side);
            BlockPos edge = switch (i % 4) {
                case 0 -> from.offset(along, 1, -1);
                case 1 -> from.offset(along, 1, side);
                case 2 -> from.offset(-1, 1, along);
                default -> from.offset(side, 1, along);
            };
            if (!level.isLoaded(edge)) continue;
            Infected.rise(level, level.getHeightmapPos(
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge));
        }
        log(people + " habitantes de " + b.type.label + " se han transformado");
    }

    /** Centro del edificio activo de ese tipo más cercano; null si no hay ninguno a esa distancia. */
    BlockPos nearest(BuildingType type, BlockPos pos, int range) {
        return buildings.stream().filter(b -> b.type == type && b.usable())
                .map(b -> corner(b.cx, b.cz).offset(b.type.size * CELL / 2, 1, b.type.size * CELL / 2))
                .filter(p -> p.distSqr(pos) <= (double) range * range)
                .min(Comparator.comparingDouble(p -> p.distSqr(pos))).orElse(null);
    }

    /** Un paciente se transforma: se lleva por delante el edificio donde esté. */
    void outbreak(ServerLevel level, BlockPos pos) {
        Building b = at(pos);
        Infected.rise(level, pos);
        Infected.rise(level, pos);
        if (b != null && !b.infected && b.health > 0 && b.type != BuildingType.RUNWAY) {
            b.defense = 0;
            damage(level, corner(b.cx, b.cz), 1);
        }
        log("Brote dentro de la colonia");
    }

    /** Un habitante menos. */
    void lost() {
        if (population > 0) population--;
        setDirty();
    }

    // ---------- Ruinas recuperadas ----------

    BlockPos origin() {
        return origin;
    }

    /** Entrega la investigación del plano; si ya la tienes, la siguiente disponible. */
    String blueprint(Research wanted) {
        Research r = wanted != null && !has(wanted) ? wanted : java.util.Arrays.stream(Research.values())
                .filter(x -> !x.reserved() && !has(x) && has(x.requires)).findFirst().orElse(null);
        if (r == null) return "";
        researched |= 1L << r.ordinal();
        if (studying == r) {
            studying = null;
            studiedPoints = 0;
        }
        log("Plano recuperado: " + r.label);
        setDirty();
        return ". Plano: " + r.label;
    }

    /** Paga madera y piedra; false si no alcanzan. */
    boolean spend(int woodCost, int stoneCost) {
        if (wood < woodCost || stone < stoneCost) return false;
        wood -= woodCost;
        stone -= stoneCost;
        setDirty();
        return true;
    }

    /** Suma a la colonia un edificio purgado fuera de las murallas: en pie, pero muy dañado. */
    void claim(ServerLevel level, BuildingType type, BlockPos from, int buildingLevel) {
        if (origin == null || usesArea(from, type.size * CELL)) return; // ya construiste ahí
        Building b = new Building(type, Math.floorDiv(from.getX() - origin.getX(), CELL),
                Math.floorDiv(from.getZ() - origin.getZ(), CELL), Rotation.NONE);
        b.level = buildingLevel;
        b.restore();
        b.health /= 2;
        b.defense /= 4;
        b.spent = new int[RESOURCES]; // demolerlo no devuelve recursos
        startRenovation(b);
        buildings.add(b);
        log("Recuperado: " + type.label);
        setDirty();
    }

    /** Sobrevivientes que llegan en grupo (rescatados por el radar). */
    void welcome(int people) {
        population += people;
        log("Llegaron " + people + " sobrevivientes");
        setDirty();
    }

    record RadarSite(BlockPos center, int level) {}

    /** El mejor radar en servicio; null si no hay o hay apagón. */
    RadarSite radar() {
        if (blackout()) return null;
        return buildings.stream().filter(b -> b.type == BuildingType.RADAR && b.usable())
                .max(Comparator.comparingInt(b -> b.level))
                .map(b -> new RadarSite(corner(b.cx, b.cz).offset(CELL / 2, 1, CELL / 2), b.level)).orElse(null);
    }

    /** Tropas de ese tipo contratadas, estén donde estén. */
    int hired(UnitKind kind) {
        return (int) garrison.roster.values().stream().filter(k -> k == kind).count();
    }

    void welcome() {
        population++;
        log("Un sobreviviente llegó al Ayuntamiento");
        setDirty();
    }

    // ---------- Cargos: alcalde y comandante ----------

    private final UUID[] officials = new UUID[2]; // alcalde, comandante
    private final List<String> events = new ArrayList<>(), notes = new ArrayList<>();
    private final Map<String, Long> lastAlarm = new HashMap<>();
    private static final int MAX_EVENTS = 40, MAX_NOTES = 12;

    boolean holdsOffice(int rank, UUID id) {
        return id.equals(officials[rank - 1]);
    }

    /** Anota algo digno de recordar; se guarda con el mundo. */
    public void log(String text) {
        events.add("Día " + (Math.max(0, day) + 1) + ": " + text);
        while (events.size() > MAX_EVENTS) events.remove(0);
        setDirty();
    }

    /** Algo que el jugador pidió recordar. */
    public void remember(String text) {
        notes.add("Día " + (Math.max(0, day) + 1) + ": " + text);
        while (notes.size() > MAX_NOTES) notes.remove(0);
        setDirty();
    }

    /** Mantiene a cada cargo en su edificio. */
    private void appointOfficials(ServerLevel level) {
        for (int rank = CivilEntity.MAYOR; rank <= CivilEntity.COMMANDER; rank++) {
            BuildingType seat = rank == CivilEntity.MAYOR ? BuildingType.TOWN_HALL : BuildingType.PLANNING;
            Building b = buildings.stream().filter(x -> x.type == seat).findFirst().orElse(null);
            if (b == null) {
                if (officials[rank - 1] != null) {
                    officials[rank - 1] = null;
                    setDirty();
                }
                continue;
            }
            if (!b.complete || b.infected) continue;
            BlockPos from = corner(b.cx, b.cz);
            int side = b.type.size * CELL;
            if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) continue;
            UUID id = officials[rank - 1];
            if (id != null && level.getEntity(id) != null) continue;
            BlockPos post = post(level, from, side);
            // Sin las entidades cargadas no se sabe si sigue ahí.
            if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(post))) continue;
            CivilEntity official = RtsColony.CIVIL.get().spawn(level, post, MobSpawnType.EVENT);
            if (official == null) continue;
            official.appoint(rank, post);
            officials[rank - 1] = official.getUUID();
            setDirty();
        }
    }

    /** Un hueco bajo techo lo más cerca posible del centro del edificio. */
    private BlockPos post(ServerLevel level, BlockPos from, int side) {
        for (int r = 0; r < side / 2; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos p = from.offset(side / 2 + dx, 1, side / 2 + dz);
                    if (!isFree(level, p) || !isFree(level, p.above()) || isFree(level, p.below())) continue;
                    for (int up = 2; up <= 5; up++) {
                        if (!isFree(level, p.above(up))) return p;
                    }
                }
            }
        }
        return from.offset(side / 2, 1, side - 2);
    }

    // ---------- Zona segura ----------
    /** Alrededor del Ayuntamiento no se generan zombis. Las hordas pueden llegar andando desde fuera. */
    public static final int SAFE_RADIUS = 120;

    /** Centro de la zona segura; null si la colonia aún no se fundó. */
    BlockPos safeCenter() {
        return origin == null ? null : cityCenter();
    }

    boolean safe(double x, double z) {
        BlockPos c = safeCenter();
        if (c == null) return false;
        double dx = x - c.getX(), dz = z - c.getZ();
        return dx * dx + dz * dz < (double) SAFE_RADIUS * SAFE_RADIUS;
    }

    private static final int CLEAR_MARGIN = 24;

    /** El lote sale de la zona segura y hay zombis (puntos o entidades) a menos de 24 bloques. */
    private boolean infestedOutside(ServerLevel level, BlockPos from, int side) {
        int x1 = from.getX() + side, z1 = from.getZ() + side;
        if (safe(from.getX(), from.getZ()) && safe(x1, from.getZ()) && safe(from.getX(), z1) && safe(x1, z1)) {
            return false;
        }
        if (FronteraDots.get(level).any(from.getX() + side / 2.0, from.getZ() + side / 2.0,
                side / 2.0 + CLEAR_MARGIN)) {
            return true;
        }
        AABB area = new AABB(from.getX(), from.getY() - 8, from.getZ(), x1, from.getY() + 24, z1)
                .inflate(CLEAR_MARGIN, 0, CLEAR_MARGIN);
        return !level.getEntitiesOfClass(Mob.class, area, Colony::hostile).isEmpty();
    }

    boolean founded() {
        return origin != null;
    }

    /** Guardia inicial: tres arqueros y un alguacil (milicia si no está TACZ), gratis. */
    void welcome(ServerLevel level, UUID owner) {
        Building hall = buildings.stream().filter(b -> b.type == BuildingType.TOWN_HALL).findFirst().orElse(null);
        if (hall == null) return;
        int side = hall.type.size * CELL;
        BlockPos from = corner(hall.cx, hall.cz);
        UnitKind[] guard = {UnitKind.ARCHER, UnitKind.ARCHER, UnitKind.ARCHER,
                com.ejemplo.rtscolony.army.Army.hasGuns() ? UnitKind.MARSHAL : UnitKind.MILITIA};
        for (int i = 0; i < guard.length; i++) {
            int along = side / 2 - 3 + i * 2;
            BlockPos front = switch (hall.rotation) { // delante de la puerta
                case CLOCKWISE_180 -> from.offset(along, 0, -2);
                case CLOCKWISE_90 -> from.offset(-2, 0, along);
                case COUNTERCLOCKWISE_90 -> from.offset(side + 1, 0, along);
                default -> from.offset(along, 0, side + 1);
            };
            BlockPos spot = level.getHeightmapPos(
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, front);
            UUID id = com.ejemplo.rtscolony.army.Army.spawn(level, owner, spot, guard[i], null);
            if (id != null) enlist(id, guard[i]);
        }
    }

    // ---------- Informes ----------

    private BlockPos cityCenter() {
        return buildings.stream().filter(b -> b.type == BuildingType.TOWN_HALL).findFirst()
                .map(b -> corner(b.cx, b.cz).offset(CELL, 0, CELL)).orElse(origin == null ? BlockPos.ZERO : origin);
    }

    private String where(Building b) {
        BlockPos hall = cityCenter();
        BlockPos p = corner(b.cx, b.cz).offset(b.type.size * CELL / 2, 0, b.type.size * CELL / 2);
        if (p.distSqr(hall) < CELL * CELL) return "en el centro";
        return "al " + Command.direction(p.getX() - hall.getX(), p.getZ() - hall.getZ()).name().toLowerCase(Locale.ROOT);
    }

    private static int percent(int value, int max) {
        return max == 0 ? 100 : Math.round(100F * value / max);
    }

    private static String join(List<String> list) {
        return list.isEmpty() ? "ninguno" : String.join("; ", list);
    }

    /** Estado real de la ciudad, para el alcalde. Una línea por tema. */
    public List<String> cityReport() {
        List<Building> active = buildings.stream().filter(b -> b.usable() && b.complete).toList();
        Economy.Report report = Economy.cycle(units(active), population, stock(), unpaid);
        List<String> works = new ArrayList<>(), bad = new ArrayList<>(), idle = new ArrayList<>();
        Map<String, Integer> count = new java.util.TreeMap<>();
        for (Building b : buildings) {
            count.merge(b.type.label, 1, Integer::sum);
            String name = b.type.label + " " + where(b);
            if (b.infected) bad.add(name + " INFECTADO");
            else if (b.health < b.maxHealth() || b.defense < b.maxDefense()) {
                bad.add(name + " dañado (vida " + percent(b.health, b.maxHealth()) + "%"
                        + (b.type.hasDefense() ? ", defensa " + percent(b.defense, b.maxDefense()) + "%" : "") + ")");
            }
            if (!b.complete && !b.infected) works.add(name);
        }
        for (int i = 0; i < active.size(); i++) {
            if (!report.staffed()[i] && Economy.jobs(active.get(i).type) > 0) idle.add(active.get(i).type.label);
        }
        List<String> out = new ArrayList<>();
        out.add("Reservas: madera " + wood + ", piedra " + stone + ", comida " + food + ", oro " + gold + ", hierro "
                + iron + ", carbón " + coal + ", cobre " + copper + ", diamante " + diamond + " (tope " + report.cap() + ")");
        out.add("Población " + population + " de " + housing() + " plazas; empleos " + report.jobs());
        out.add("Economía diaria: impuestos " + report.income() + " oro, gastos " + (report.expenses() + garrison.upkeep())
                + (unpaid ? ". No se pudo pagar: producción a la mitad" : ""));
        out.add("Electricidad: generación " + generation() + " FE/t, consumo " + demand() + " FE/t, reserva "
                + energy + " de " + storage() + (blackout() ? " (APAGÓN)" : ""));
        out.add("Edificios: " + count);
        out.add("En obra: " + join(works));
        out.add("Dañados o infectados: " + join(bad));
        out.add("Parados por falta de obreros o combustible: " + join(idle));
        out.add("Investigando: " + (studying == null ? "nada"
                : studying.label + " (" + percent(studiedPoints, studying.seconds * Services.STUDY_POINTS_PER_SECOND)
                + "%)"));
        return out;
    }

    /** Murallas, defensas y tropas del jugador, para el comandante. */
    public List<String> warReport(ServerLevel level, ServerPlayer player) {
        int walls = 0, gates = 0, open = 0, health = 0, maxHealth = 0, defense = 0, maxDefense = 0;
        List<String> broken = new ArrayList<>();
        Map<String, Integer> posts = new java.util.TreeMap<>();
        for (Building b : buildings) {
            if (b.type == BuildingType.TOWER || b.type == BuildingType.BALLISTA || b.type == BuildingType.BARRACKS
                    || b.type == BuildingType.RIFLE_RANGE || b.type == BuildingType.POLICE || b.type == BuildingType.ARMORY
                    || b.type == BuildingType.SNIPER_POST || b.type == BuildingType.TESLA_LAB
                    || b.type == BuildingType.TITAN_FORGE || b.type == BuildingType.KENNEL || b.type == BuildingType.WORKSHOP) {
                posts.merge(b.type.label, 1, Integer::sum);
            }
            if (!b.type.isDefensive()) continue;
            if (b.type == BuildingType.WALL) walls++;
            else {
                gates++;
                if (!b.closed) open++;
            }
            health += b.health;
            maxHealth += b.maxHealth();
            defense += b.defense;
            maxDefense += b.maxDefense();
            if (b.infected || b.health < b.maxHealth() || b.defense < b.maxDefense()) {
                broken.add(b.type.label + " " + where(b) + (b.health <= 0 ? " DESTRUIDA" : b.infected
                        ? " INFECTADA" : " (vida " + percent(b.health, b.maxHealth()) + "%)"));
            }
        }
        List<String> out = new ArrayList<>();
        out.add(walls + gates == 0 ? "Murallas: no hay ninguna" : "Murallas: " + walls + " tramos y " + gates
                + " puertas (" + open + " abiertas); vida " + percent(health, maxHealth) + "%");
        if (walls + gates > 0) out.add("Tramos con problemas: " + join(broken.stream().limit(10).toList())
                + (broken.size() > 10 ? " y " + (broken.size() - 10) + " más" : ""));
        out.add("Puestos militares: " + (posts.isEmpty() ? "ninguno" : posts));

        Map<String, Integer> troops = new java.util.TreeMap<>();
        BlockPos hall = cityCenter();
        for (var unit : troops(level, player, null)) {
            BlockPos p = unit.blockPosition();
            String zone = p.distSqr(hall) < 24 * 24 ? "en el centro"
                    : "al " + Command.direction(p.getX() - hall.getX(), p.getZ() - hall.getZ()).name().toLowerCase(Locale.ROOT);
            troops.merge(unit.getName().getString() + " " + zone, 1, Integer::sum);
        }
        out.add("Tropas a la vista: " + (troops.isEmpty() ? "ninguna" : troops));
        AABB city = cityArea();
        int enemies = city == null ? 0 : level.getEntitiesOfClass(Mob.class, city, Colony::hostile).size();
        out.add("Infectados cerca de la ciudad (zonas cargadas): " + enemies);
        return out;
    }

    public List<String> history() {
        List<String> out = new ArrayList<>();
        out.add("Últimos eventos: " + join(events.subList(Math.max(0, events.size() - 10), events.size())));
        if (!notes.isEmpty()) out.add("El jugador pidió recordar: " + join(notes));
        return out;
    }

    private static boolean hostile(Mob m) {
        return m.isAlive() && (m instanceof Zombie || m.getType().is(StructureAnchorEntity.HORDE))
                && !(m instanceof StructureAnchorEntity);
    }

    private AABB cityArea() {
        AABB area = null;
        for (Building b : buildings) {
            BlockPos from = corner(b.cx, b.cz);
            int side = b.type.size * CELL;
            AABB lot = new AABB(from.getX(), from.getY() - 8, from.getZ(),
                    from.getX() + side, from.getY() + 24, from.getZ() + side);
            area = area == null ? lot : area.minmax(lot);
        }
        return area == null ? null : area.inflate(32);
    }

    private static List<com.ejemplo.rtscolony.army.SoldierEntity> troops(ServerLevel level, ServerPlayer player,
                                                                        UnitKind group) {
        List<com.ejemplo.rtscolony.army.SoldierEntity> out = new ArrayList<>();
        for (var e : level.getAllEntities()) {
            if (e instanceof com.ejemplo.rtscolony.army.SoldierEntity s && s.isAlive()
                    && player.getUUID().equals(s.getOwnerUUID()) && (group == null || s.kind() == group)) {
                out.add(s);
            }
        }
        return out;
    }

    // ---------- Órdenes del comandante ----------

    /** Da la orden a las tropas del jugador y cuenta lo que pasó de verdad. */
    public String command(ServerLevel level, ServerPlayer player, Command.Order order) {
        List<UUID> ids = troops(level, player, order.group()).stream()
                .map(net.minecraft.world.entity.Entity::getUUID).toList();
        if (ids.isEmpty()) return "Orden sin cumplir: no hay tropas de ese tipo a la vista";
        String who = ids.size() + (order.group() == null ? " tropas" : " (" + order.group().label + ")");
        boolean attack = order.action() == Command.Action.ATACAR;
        BlockPos hall = cityCenter();
        BlockPos goal = switch (order.target()) {
            case AQUI -> player.blockPosition();
            case AYUNTAMIENTO -> townHallDoor();
            case CUARTEL -> buildings.stream().filter(b -> b.type == BuildingType.BARRACKS).findFirst()
                    .map(b -> corner(b.cx, b.cz).offset(CELL, 0, CELL * 2 + 1)).orElse(null);
            case ENEMIGO -> {
                AABB city = cityArea();
                var enemy = city == null ? null : level.getEntitiesOfClass(Mob.class, city, Colony::hostile).stream()
                        .min(Comparator.comparingDouble(m -> m.blockPosition().distSqr(hall))).orElse(null);
                if (enemy == null) yield null;
                if (com.ejemplo.rtscolony.army.Army.attack(player, ids, enemy, false)) yield BlockPos.ZERO; // ya dada
                yield enemy.blockPosition();
            }
            default -> edge(order.target());
        };
        if (goal == BlockPos.ZERO) return "Orden dada: " + who + " contra el enemigo";
        if (goal == null) return "Orden sin cumplir: no encuentro ese destino";
        if (!level.isLoaded(goal)) return "Orden sin cumplir: esa zona no está cargada";
        BlockPos ground = level.getHeightmapPos(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, goal).below();
        if (!com.ejemplo.rtscolony.army.Army.order(player, ids, ground,
                attack || order.target() == Command.Target.ENEMIGO, false, false)) {
            return "Orden sin cumplir: las tropas no la aceptaron";
        }
        CombatFx.send(level, attack || order.target() == Command.Target.ENEMIGO
                ? CombatFx.Kind.ORDER_ATTACK : CombatFx.Kind.ORDER_MOVE, ground.above(), 0);
        return "Orden dada: " + who + (attack ? " avanzan hacia " : " van a ")
                + order.target().name().toLowerCase(Locale.ROOT);
    }

    /** El punto más exterior de las defensas (o de la ciudad) hacia un lado, un poco por dentro. */
    private BlockPos edge(Command.Target side) {
        int dx = side == Command.Target.ESTE ? 1 : side == Command.Target.OESTE ? -1 : 0;
        int dz = side == Command.Target.SUR ? 1 : side == Command.Target.NORTE ? -1 : 0;
        BlockPos hall = cityCenter();
        boolean walled = buildings.stream().anyMatch(b -> b.type.isDefensive());
        return buildings.stream().filter(b -> !walled || b.type.isDefensive())
                .map(b -> corner(b.cx, b.cz).offset(b.type.size * CELL / 2, 0, b.type.size * CELL / 2))
                // Lo más lejos hacia ese lado y, a igualdad, lo más alineado con el Ayuntamiento.
                .max(Comparator.comparingInt((BlockPos p) -> p.getX() * dx + p.getZ() * dz)
                        .thenComparingInt(p -> -Math.abs((p.getX() - hall.getX()) * dz)
                                - Math.abs((p.getZ() - hall.getZ()) * dx)))
                .map(p -> p.offset(-dx * 9, 0, -dz * 9)).orElse(null);
    }

    /** true si era un habitante de la colonia. */
    public boolean removeCivil(UUID id) {
        boolean removed = civils.remove(id);
        if (removed) setDirty();
        return removed;
    }

    // ---------- Edificios de CityWorld ----------

    /** true si la colonia ya tiene algo en esa zona. */
    boolean usesArea(BlockPos from, int side) {
        if (origin == null) return false;
        for (int cx = Math.floorDiv(from.getX() - origin.getX(), CELL);
             cx <= Math.floorDiv(from.getX() + side - 1 - origin.getX(), CELL); cx++) {
            for (int cz = Math.floorDiv(from.getZ() - origin.getZ(), CELL);
                 cz <= Math.floorDiv(from.getZ() + side - 1 - origin.getZ(), CELL); cz++) {
                if (occupied(cx, cz) || poles.containsKey(new Cell(cx, cz))) return true;
            }
        }
        return false;
    }

    boolean nearTownHall(BlockPos pos, int range) {
        BlockPos door = townHallDoor();
        return door != null && Math.abs(door.getX() - pos.getX()) <= range && Math.abs(door.getZ() - pos.getZ()) <= range;
    }

    /** Frente del Ayuntamiento; null si no hay. */
    BlockPos townHallDoor() {
        return buildings.stream().filter(b -> b.type == BuildingType.TOWN_HALL).findFirst()
                .map(b -> corner(b.cx, b.cz).offset(CELL, 1, CELL * 2 - 2)).orElse(null);
    }

    /** Suma un botín hasta el tope del almacén (el oro no tiene tope) y describe lo que entró. */
    String addLoot(int[] loot) {
        int[] stock = stock();
        int cap = storageCap();
        List<String> parts = new ArrayList<>();
        for (Economy.Resource r : Economy.Resource.values()) {
            int n = loot[r.ordinal()];
            if (r != Economy.Resource.GOLD) n = Math.max(0, Math.min(n, cap - stock[r.ordinal()]));
            if (n <= 0) continue;
            stock[r.ordinal()] += n;
            parts.add(n + " " + r.label.toLowerCase(java.util.Locale.ROOT));
        }
        setStock(stock);
        setDirty();
        return parts.isEmpty() ? " (almacén lleno)" : ". Botín: " + String.join(", ", parts);
    }

    /** Derriba lo que haya sobre esa zona, con las explosiones de la limpieza. */
    void collapse(ServerLevel level, BlockPos from, int side) {
        Clearing job = new Clearing(from);
        job.side = side;
        job.layer = highestLayer(level, from, side);
        clearings.add(job);
        setDirty();
    }
}
