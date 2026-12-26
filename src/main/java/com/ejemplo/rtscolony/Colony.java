package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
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
        int health, defense;
        UUID anchor;
        String arms = "ew"; // murallas: salidas; puertas: eje
        boolean closed;     // puertas
        String design = ""; // diseños de la IA: estructura guardada en el mundo
        String title = "";  // y su nombre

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

        String label() {
            return type.isCustom() ? title : type.label;
        }

        String templateName() {
            String name = type.isCustom() ? design : type.isDefensive()
                    ? type.template + "_" + arms + "_" + level
                    : type.templateName(style, level);
            return name + (infected ? "_inf" : "");
        }
    }

    private record Cell(int x, int z) {}

    private int wood = 400, stone = 600, food = 100, gold = 0;
    private int timer = 0;
    private int researched; // máscara de bits de Research
    private Research studying;
    private int studied; // segundos acumulados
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
        c.researched = tag.getInt("researched");
        if (tag.contains("studying")) c.studying = Research.valueOf(tag.getString("studying"));
        c.studied = tag.getInt("studied");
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
            b.health = e.getInt("health");
            b.defense = e.getInt("defense");
            if (e.hasUUID("anchor")) b.anchor = e.getUUID("anchor");
            if (e.contains("arms")) b.arms = e.getString("arms");
            b.closed = e.getBoolean("closed");
            b.design = e.getString("design");
            b.title = e.getString("title");
            c.buildings.add(b);
        }
        for (Tag t : tag.getList("roads", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            c.roads.put(new Cell(e.getInt("x"), e.getInt("z")), e.getBoolean("crosswalk"));
        }
        for (Tag t : tag.getList("civils", Tag.TAG_COMPOUND)) {
            c.civils.add(((CompoundTag) t).getUUID("id"));
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("researched", researched);
        if (studying != null) tag.putString("studying", studying.name());
        tag.putInt("studied", studied);
        tag.putInt("wood", wood);
        tag.putInt("stone", stone);
        tag.putInt("food", food);
        tag.putInt("gold", gold);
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
            e.putInt("health", b.health);
            e.putInt("defense", b.defense);
            if (b.anchor != null) e.putUUID("anchor", b.anchor);
            e.putString("arms", b.arms);
            e.putBoolean("closed", b.closed);
            e.putString("design", b.design);
            e.putString("title", b.title);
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
        tag.putInt("energy", energy);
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

    private BlockPos corner(int cx, int cz) {
        return origin.offset(cx * CELL, 0, cz * CELL);
    }

    private boolean occupied(int cx, int cz) {
        if (roads.containsKey(new Cell(cx, cz))) return true;
        return buildings.stream().anyMatch(b -> cx >= b.cx && cx < b.cx + b.type.size
                && cz >= b.cz && cz < b.cz + b.type.size);
    }

    private StructureTemplate template(ServerLevel level, String name) {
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
                    if (!level.getBlockState(ground.above(y)).canBeReplaced()) return false;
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

    /**
     * Coloca un diseño de la IA. Aplica las mismas reglas que un edificio normal.
     * Devuelve null si empezó la obra, o el motivo por el que no se puede.
     */
    public String placeDesign(ServerLevel level, BlockPos clicked, String design, String title, int modules,
                              int height, int woodCost, int stoneCost, Runnable saveTemplate) {
        if (origin == null) return "Primero coloca el Ayuntamiento";
        BuildingType type = BuildingType.custom(modules);
        if (wood < woodCost || stone < stoneCost) {
            return "Necesitas " + woodCost + " madera y " + stoneCost + " piedra";
        }
        int cx = Math.floorDiv(clicked.getX() - origin.getX(), CELL);
        int cz = Math.floorDiv(clicked.getZ() - origin.getZ(), CELL);
        Grid grid = grid();
        for (int x = 0; x < type.size; x++) {
            for (int z = 0; z < type.size; z++) {
                if (!grid.covered().contains(new Cell(cx + x, cz + z))) return "Sin electricidad: extiende la red con postes";
                if (occupied(cx + x, cz + z) || poles.containsKey(new Cell(cx + x, cz + z))) {
                    return "Necesitas " + type.size + "x" + type.size + " módulos libres";
                }
            }
        }
        if (blackout()) return "Apagón: falta FE en la red";
        Rotation rotation = facingRoad(cx, cz, type.size);
        if (rotation == null) return "El lote debe tocar una calle";
        BlockPos from = corner(cx, cz);
        if (from.getY() + height >= level.getMaxBuildHeight()) return "Demasiado alto para esta zona";
        if (!isClear(level, from, type.size * CELL, height, false)) return "El terreno debe ser plano y estar libre";

        saveTemplate.run();
        wood -= woodCost;
        stone -= stoneCost;
        Building building = new Building(type, cx, cz, rotation);
        building.design = design;
        building.title = title;
        building.restore();
        buildings.add(building);
        setDirty();
        return null;
    }

    /** Resumen para que los personajes sepan cómo va la colonia. */
    public String summary() {
        if (origin == null) return "aún no se ha fundado el ayuntamiento.";
        Map<String, Integer> count = new java.util.TreeMap<>();
        buildings.forEach(b -> count.merge(b.label(), 1, Integer::sum));
        long infected = buildings.stream().filter(b -> b.infected).count();
        return "madera " + wood + ", piedra " + stone + ", comida " + food + ", oro " + gold
                + ", civiles " + civils.size() + "/" + housing() + ", energía " + energy + " FE"
                + (blackout() ? " (apagón)" : "") + ", edificios infectados " + infected
                + ", edificios " + count + ".";
    }

    /** Valida y paga. Devuelve el mensaje para el jugador. */
    public String place(ServerLevel level, BuildingType type, BlockPos clicked) {
        if (type.isCustom()) return "Los diseños se piden con /disenar";
        if (origin == null && type != BuildingType.TOWN_HALL) return "Primero coloca el Ayuntamiento";
        if (origin != null && type == BuildingType.TOWN_HALL) return "Ya tienes un Ayuntamiento";
        if (type == BuildingType.UPGRADE) return upgrade(level, clicked);
        if (type == BuildingType.REPAIR) return repair(clicked);
        if (type == BuildingType.TOGGLE) return toggleGate(level, clicked);
        if (!has(type.requires())) return "Investiga " + type.requires().label + " en el Laboratorio";
        if (wood < type.wood || stone < type.stone) return "Recursos insuficientes";

        BlockPos ground = level.getBlockState(clicked).canBeReplaced() ? clicked.below() : clicked;
        int cx = origin == null ? 0 : Math.floorDiv(clicked.getX() - origin.getX(), CELL);
        int cz = origin == null ? 0 : Math.floorDiv(clicked.getZ() - origin.getZ(), CELL);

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

        if (type.isPole()) return placePole(level, type, new Cell(cx, cz), ground);
        if (origin != null) {
            Grid grid = grid();
            for (int x = 0; x < type.size; x++) {
                for (int z = 0; z < type.size; z++) {
                    if (!grid.covered().contains(new Cell(cx + x, cz + z))) {
                        return "Sin electricidad: extiende la red con postes";
                    }
                }
            }
            if (blackout() && type != BuildingType.PLANT) return "Apagón: falta FE en la red";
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
        if (type != BuildingType.ROAD && type != BuildingType.TOWN_HALL && !type.isDefensive()) {
            rotation = facingRoad(cx, cz, type.size);
            if (rotation == null) return "El lote debe tocar una calle";
        }

        BlockPos from = origin == null ? ground : corner(cx, cz);
        int style = type == BuildingType.HOUSE ? level.getRandom().nextInt(BuildingType.HOUSE_STYLES) : 0;
        String name = type == BuildingType.ROAD ? "calle_ew" : type.templateName(style, 1);
        int height = template(level, name).getSize().getY();
        BuildingType post = type == BuildingType.ROAD ? poles.get(new Cell(cx, cz)) : null;
        if (!isClear(level, from, type.size * CELL, height, post != null)) return "El terreno debe ser plano y estar libre";

        if (origin == null) origin = ground.immutable();
        wood -= type.wood;
        stone -= type.stone;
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
            building.restore();
            buildings.add(building);
            if (type.isDefensive()) {
                connectWalls(cx, cz);
                repaintAround(level, cx, cz);
            }
        }
        setDirty();
        return "Construyendo: " + type.label;
    }

    /** Sube de nivel el edificio bajo el clic; la obra se ve capa por capa. */
    private String upgrade(ServerLevel level, BlockPos clicked) {
        Building b = at(clicked);
        if (b == null) return "Haz clic sobre un edificio";
        if (b.type.isCustom()) return "Los diseños de la IA no se mejoran";
        if (!b.complete) return "Aún está en obra";
        if (b.infected) return "Está infectado: repáralo primero";
        if (b.level >= BuildingType.MAX_LEVEL) return "Ya tiene el nivel máximo";

        // El Ayuntamiento es gratis de fundar pero no de mejorar.
        int woodCost = (b.type == BuildingType.TOWN_HALL ? 100 : b.type.wood) * b.level;
        int stoneCost = (b.type == BuildingType.TOWN_HALL ? 100 : b.type.stone) * b.level;
        if (wood < woodCost || stone < stoneCost) {
            return "Necesitas " + woodCost + " madera y " + stoneCost + " piedra";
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

        wood -= woodCost;
        stone -= stoneCost;
        b.level++;
        b.layer = 1; // el suelo se conserva
        b.complete = false;
        b.renovating = true;
        b.restore();
        refresh(level, b);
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
        if (link(grid().nodes(), cell, type) == null) return "Demasiado lejos: el cable no llega";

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
        setDirty();
        return "Poste instalado";
    }

    private int demand() {
        return buildings.stream().filter(Building::usable).mapToInt(b -> b.type.energyUse() * b.level).sum();
    }

    private int generation() {
        return buildings.stream().anyMatch(b -> b.type == BuildingType.TOWN_HALL && !b.infected)
                ? TOWN_HALL_OUTPUT : 0;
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
        buildings.remove(wall);
        addGate(level, wall.cx, wall.cz, wall.arms, wall.level, wall.anchor);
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
        addGate(level, cell.x(), cell.z(), alongZ ? "ew" : "ns", 1, null);
        return "Construyendo: Puerta";
    }

    private void addGate(ServerLevel level, int cx, int cz, String axis, int gateLevel, UUID anchor) {
        Building gate = new Building(BuildingType.GATE, cx, cz, Rotation.NONE);
        gate.arms = axis;
        gate.level = gateLevel;
        gate.anchor = anchor;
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

    private String repair(BlockPos clicked) {
        Building b = at(clicked);
        if (b == null) return "Haz clic sobre un edificio";
        if (!b.complete) return "Aún está en obra";
        int missing = b.maxHealth() - b.health + b.maxDefense() - b.defense;
        if (missing == 0 && !b.infected) return "No necesita reparación";
        int cost = missing / 4 + (b.infected ? 50 : 0);
        if (wood < cost || stone < cost) return "Necesitas " + cost + " de madera y de piedra";
        wood -= cost;
        stone -= cost;
        b.restore();
        if (b.infected) {
            b.infected = false;
            startRenovation(b);
        }
        setDirty();
        return "Reparando: " + b.label();
    }

    private void startRenovation(Building b) {
        b.layer = 1;
        b.complete = false;
        b.renovating = true;
    }

    /** Punto de entrada para la horda. Devuelve false si no hay nada que dañar ahí. */
    public boolean damage(ServerLevel level, BlockPos pos, int amount) {
        Building b = at(pos);
        if (b == null || b.health <= 0 || amount <= 0) return false;
        int absorbed = Math.min(b.defense, amount);
        b.defense -= absorbed;
        b.health = Math.max(0, b.health - (amount - absorbed));
        if (b.defense == 0 && !b.infected) {
            b.infected = true;
            startRenovation(b);
            NeoForge.EVENT_BUS.post(new StructureInfectedEvent(level, corner(b.cx, b.cz), b.type));
        }
        refresh(level, b);
        setDirty();
        return true;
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
        String state = anchor.ruined ? " §4EN RUINAS" : b.infected ? " §2INFECTADO" : "";
        anchor.setCustomName(Component.literal(b.label() + " " + b.level + state
                + " §b" + bar(b.defense, b.maxDefense()) + " §c" + bar(b.health, b.maxHealth())));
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

    /** Levanta una capa de cada obra. */
    private void build(ServerLevel level) {
        for (Building b : buildings) {
            if (b.complete) continue;
            BlockPos from = corner(b.cx, b.cz);
            int side = b.type.size * CELL;
            if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) continue;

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
            template.placeInWorld(level, pos, pos, settings.setBoundingBox(slice),
                    level.getRandom(), FLAGS);
            b.layer++;
            b.complete = b.layer >= template.getSize().getY();
            if (b.complete) {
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
            else if (stack.has(DataComponents.FOOD)) food += n;
            else continue;
            total += n;
            stack.shrink(n);
        }
        setDirty();
        return "Depositados: " + total;
    }

    private int housing() {
        return buildings.stream().filter(Building::usable).mapToInt(b -> b.type.housing * b.level).sum();
    }

    public void tick(ServerLevel level) {
        timer++;
        if (timer % 20 == 0) {
            advanceResearch();
            PacketDistributor.sendToAllPlayers(new TroopNet.Progress(
                    researched, studying == null ? -1 : studying.ordinal(), studied));
        }
        if (timer % 10 == 0) build(level);
        if (timer % 20 == 0) {
            besiege(level);
            energy = (int) Math.max(0, Math.min(storage(), energy + 20L * (generation() - demand())));
            Grid grid = grid();
            PacketDistributor.sendToAllPlayers(new Network.Power(energy, storage(), generation(), demand(),
                    grid.covered().stream().map(c -> new int[] {c.x(), c.z()}).toList(), grid.wires()));
        }
        if (timer % 20 == 0) {
            buildings.stream().filter(b -> b.complete || b.renovating).forEach(b -> refresh(level, b));
        }
        // Provisional hasta tener rescate: los Civiles llegan si hay casa y comida.
        if (timer % 200 == 0 && origin != null) {
            food = Math.max(0, food - civils.size());
            if (civils.size() < housing() && food >= 10 && !blackout()) spawnCivil(level);
            setDirty();
        }
        if (timer % 20 == 0) {
            PacketDistributor.sendToAllPlayers(new Network.Buildings(buildings.stream()
                    .map(b -> new Network.Info(b.type.ordinal(), b.cx, b.cz, b.level,
                            template(level, b.templateName()).getSize().getY(),
                            b.defense, b.maxDefense(), b.health, b.maxHealth(), b.complete, b.infected))
                    .toList()));
            PacketDistributor.sendToAllPlayers(new Network.Sync(wood, stone, food, gold,
                    civils.size(), housing(), origin != null, origin == null ? BlockPos.ZERO : origin));
        }
    }

    private void spawnCivil(ServerLevel level) {
        BlockPos door = origin.offset(CELL, 1, CELL * 2 - 2);
        boolean townHallReady = buildings.stream()
                .anyMatch(b -> b.type == BuildingType.TOWN_HALL && b.usable());
        if (!townHallReady || !level.isLoaded(door) || !isFree(level, door) || !isFree(level, door.above())) return;
        CivilEntity civil = RtsColony.CIVIL.get().spawn(level, door, MobSpawnType.EVENT);
        if (civil != null) {
            civils.add(civil.getUUID());
            food -= 10;
        }
    }

    private boolean isFree(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private boolean has(Research r) {
        return r == null || (researched & 1 << r.ordinal()) != 0;
    }

    /** Inicia una investigación; se paga al empezar y solo avanza con un Laboratorio activo. */
    public String study(Research r) {
        if (!hasActive(BuildingType.LABORATORY)) return "Necesitas un Laboratorio activo";
        if (has(r)) return "Ya está investigado";
        if (studying != null) return "Ya se está investigando " + studying.label;
        if (!has(r.requires)) return "Antes investiga " + r.requires.label;
        if (wood < r.wood || stone < r.stone || food < r.food) return "Faltan recursos";
        wood -= r.wood;
        stone -= r.stone;
        food -= r.food;
        studying = r;
        studied = 0;
        setDirty();
        return "Investigando " + r.label;
    }

    private boolean hasActive(BuildingType type) {
        return buildings.stream().anyMatch(b -> b.type == type && b.usable());
    }

    private void advanceResearch() {
        if (studying == null || blackout() || !hasActive(BuildingType.LABORATORY)) return;
        if (++studied >= studying.seconds) {
            researched |= 1 << studying.ordinal();
            studying = null;
            studied = 0;
        }
        setDirty();
    }

    /** Recluta en el edificio de la unidad, cobrando de las reservas de la colonia. */
    public String recruit(ServerPlayer player, int cx, int cz, UnitKind kind) {
        Building barracks = buildings.stream()
                .filter(b -> b.cx == cx && b.cz == cz && b.type == kind.building)
                .findFirst().orElse(null);
        if (barracks == null || !barracks.usable()) return "Ese edificio no está activo";
        if (!has(kind.research)) return "Falta investigar " + kind.research.label;
        if (wood < kind.wood || stone < kind.stone || food < kind.food) return "Faltan recursos";
        ServerLevel level = player.serverLevel();
        int side = barracks.type.size * CELL;
        int x = cx * CELL, z = cz * CELL;
        BlockPos front = switch (barracks.rotation) { // justo fuera de la puerta, sobre la calle
            case CLOCKWISE_180 -> origin.offset(x + side / 2, 0, z - 2);
            case CLOCKWISE_90 -> origin.offset(x - 2, 0, z + side / 2);
            case COUNTERCLOCKWISE_90 -> origin.offset(x + side + 1, 0, z + side / 2);
            default -> origin.offset(x + side / 2, 0, z + side + 1);
        };
        if (!level.isLoaded(front)) return "El edificio no está cargado";
        BlockPos spot = level.getHeightmapPos(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, front);
        if (!HywBridge.spawn(level, player, spot, kind)) return "No se pudo crear la unidad";
        wood -= kind.wood;
        stone -= kind.stone;
        food -= kind.food;
        setDirty();
        return kind.label + " reclutado";
    }

    public void removeCivil(UUID id) {
        if (civils.remove(id)) setDirty();
    }
}
