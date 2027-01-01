package com.ejemplo.rtscolony;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Vías, estaciones y túneles sobre la cuadrícula de 15x15, y las reservas de los depósitos remotos.
 * Solo se colocan vías rectas y cruces de Create: las curvas las pone el jugador con la vía de Create.
 */
final class Transit {
    record Cell(int x, int z) {}

    /** Lo que Transit necesita saber de la colonia. */
    interface Ground {
        BlockPos corner(int cx, int cz);
        boolean surfaceTaken(int cx, int cz);
        boolean clearSurface(ServerLevel level, BlockPos from);
    }

    private static final int CELL = BuildingType.CELL;
    private static final int DEPTH = 8; // el suelo del túnel queda 8 bloques bajo la ciudad
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final String SIDES = "nsew";
    private static final int[][] STEP = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};

    /** Valor: estado ya pintado ("" si aún no). */
    final Map<Cell, String> rails = new LinkedHashMap<>();
    final Map<Cell, String> tunnels = new LinkedHashMap<>();
    final Set<Cell> stations = new HashSet<>();
    /** Trenes/vagones Steampunk colocados sobre vías rectas (valor: BuildingType.name()). */
    final Map<Cell, String> trains = new LinkedHashMap<>();
    /** Vías que cruzan una montaña (también están en rails). */
    final Set<Cell> mountains = new HashSet<>();
    /** Reservas de cada depósito remoto, indexadas como Economy.Resource. */
    final Map<Cell, int[]> depots = new HashMap<>();

    /** Pedido de carga de cada depósito remoto: {recurso (-1 = todo), opción de cantidad, ya entregado}. */
    final Map<Cell, int[]> orders = new HashMap<>();
    static final int[] AMOUNTS = {0, 64, 256, 512, 1000}; // 0 = sin límite

    int[] order(Cell c) {
        return orders.computeIfAbsent(c, k -> new int[] {-1, 0, 0});
    }

    /** Cuánto de ese recurso puede salir ahora del muelle. */
    int available(Cell c, int resource) {
        int[] order = order(c);
        if (order[0] >= 0 && order[0] != resource) return 0;
        int left = order[1] == 0 ? Integer.MAX_VALUE : Math.max(0, AMOUNTS[order[1]] - order[2]);
        return Math.min(depot(c)[resource], left);
    }

    void take(Cell c, int resource, int amount) {
        depot(c)[resource] -= amount;
        int[] order = order(c);
        if (order[1] != 0) order[2] += amount;
    }

    boolean takesSurface(Cell c) {
        return rails.containsKey(c) || tunnels.getOrDefault(c, "").startsWith("ramp");
    }

    int[] depot(Cell c) {
        return depots.computeIfAbsent(c, k -> new int[Economy.Resource.values().length]);
    }

    // ---------- Colocar ----------
    String placeRail(ServerLevel level, Ground g, Cell c) {
        if (g.surfaceTaken(c.x(), c.z())) return "Ese lote ya está ocupado";
        if (!g.clearSurface(level, g.corner(c.x(), c.z()))) return "El terreno debe ser plano y estar libre";
        rails.put(c, "");
        repaintAround(level, g, c);
        return "Vía colocada";
    }

    String placeStation(ServerLevel level, Ground g, Cell c) {
        String state = rails.getOrDefault(c, "");
        if (!state.equals("ns") && !state.equals("ew")) return "La estación va sobre un tramo recto de vía";
        if (!stations.add(c)) return "Ya hay una estación";
        station(level, g.corner(c.x(), c.z()), state.equals("ns"));
        return "Estación lista: coloca el bloque de estación de Create sobre la vía";
    }

    BuildingType trainAt(Cell c) {
        String name = trains.get(c);
        if (name == null) return null;
        try {
            return BuildingType.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    String placeTrain(ServerLevel level, Ground g, Cell c, BuildingType type) {
        String state = rails.getOrDefault(c, "");
        if (!state.equals("ns") && !state.equals("ew")) return "Los trenes van sobre un tramo recto de vía";
        if (mountains.contains(c)) return "No cabe un tren dentro de un túnel de montaña";
        if (trains.containsKey(c)) return "Ya hay un vagón ahí (demuélelo primero)";
        trains.put(c, type.name());
        SteampunkTrains.build(level, g.corner(c.x(), c.z()), state.equals("ns"), type);
        return type.label + " acoplado sobre la vía";
    }

    String placeTunnel(ServerLevel level, Ground g, Cell c) {
        if (tunnels.containsKey(c)) return "Ya hay un túnel";
        BlockPos from = g.corner(c.x(), c.z());
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(CELL - 1, 0, CELL - 1))) return "Acércate";
        for (BlockPos p : BlockPos.betweenClosed(from.below(DEPTH), from.offset(CELL - 1, -2, CELL - 1))) {
            BlockState s = level.getBlockState(p);
            if (s.hasBlockEntity() || s.getDestroySpeed(level, p) < 0) return "Hay algo bajo tierra que no se puede romper";
        }
        tunnels.put(c, "");
        repaintAround(level, g, c);
        return "Túnel excavado";
    }

    int ramps() {
        return (int) tunnels.values().stream().filter(v -> v.startsWith("ramp")).count();
    }

    /** Boca: sobre el último tramo de un túnel o en el lote libre que sigue a él. */
    String placeMouth(ServerLevel level, Ground g, Cell c) {
        String here = tunnels.getOrDefault(c, "");
        if (here.startsWith("ramp")) return "Ya hay una boca";
        int toward = -1; // lado por el que sigue el túnel
        if (!here.isEmpty()) {
            if (here.length() != 3) return "La boca va en el extremo de un túnel";
            toward = SIDES.indexOf(here.charAt(2));
        } else {
            for (int i = 0; i < 4; i++) {
                String n = tunnels.get(side(c, i));
                if (n == null || n.startsWith("ramp")) continue;
                if (toward < 0 || n.indexOf(SIDES.charAt(i), 2) >= 0) toward = i; // mejor en línea recta
            }
        }
        if (toward < 0) return "La boca va junto a un túnel";
        BlockPos from = g.corner(c.x(), c.z());
        if (g.surfaceTaken(c.x(), c.z()) || !g.clearSurface(level, from)) return "La boca necesita el lote libre y plano";
        int out = opposite(toward);
        tunnels.put(c, "ramp_" + SIDES.charAt(out));
        ramp(level, from, out);
        portal(level, from, out);
        repaintAround(level, g, c);
        return "Boca lista: pon una vía al otro lado";
    }

    /** Túnel a ras de la ciudad que atraviesa el relieve. */
    String placeMountain(ServerLevel level, Ground g, Cell c) {
        if (g.surfaceTaken(c.x(), c.z())) return "Ese lote ya está ocupado";
        BlockPos from = g.corner(c.x(), c.z());
        if (!level.isLoaded(from) || !level.isLoaded(from.offset(CELL - 1, 0, CELL - 1))) return "Acércate";
        for (BlockPos p : BlockPos.betweenClosed(from, from.offset(CELL - 1, 8, CELL - 1))) {
            BlockState s = level.getBlockState(p);
            if (s.hasBlockEntity() || s.getDestroySpeed(level, p) < 0) return "Hay algo que no se puede romper";
        }
        mountains.add(c);
        rails.put(c, "");
        repaintAround(level, g, c);
        return "Montaña perforada";
    }

    /** Quita primero el andén y, en un segundo clic, la vía. Devuelve null si no hay nada. */
    String demolish(ServerLevel level, Ground g, Cell c) {
        if (mountains.contains(c)) return "Los túneles de montaña no se demuelen";
        if (!rails.containsKey(c)) return null;
        BlockPos from = g.corner(c.x(), c.z());
        if (trains.remove(c) != null) {
            boolean alongZ = "ns".equals(rails.get(c));
            SteampunkTrains.clear(level, from, alongZ);
            return "Vagón desmontado (otro clic quita la estación o la vía)";
        }
        if (stations.remove(c)) {
            boolean alongZ = rails.get(c).equals("ns");
            for (int a = 0; a < CELL; a++) {
                for (int w = 10; w <= 13; w++) {
                    for (int y = 6; y >= 1; y--) Blast.remove(level, at(from, a, w, y, alongZ));
                    level.setBlock(at(from, a, w, 0, alongZ),
                            (w == 10 ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK).defaultBlockState(), FLAGS);
                }
            }
            Blast.explode(level, at(from, 7, 12, 2, alongZ), Blocks.SMOOTH_STONE.defaultBlockState());
            return "Estación demolida (otro clic quita la vía)";
        }
        // Las vecinas no se repintan: se borraría lo que el jugador haya puesto en ellas.
        rails.remove(c);
        for (int x = 0; x < CELL; x++) {
            for (int z = 0; z < CELL; z++) {
                for (int y = 6; y >= 1; y--) Blast.remove(level, from.offset(x, y, z));
                BlockState bed = level.getBlockState(from.offset(x, 0, z));
                if (bed.is(Blocks.GRAVEL) || bed.is(Blocks.STONE_BRICKS)) {
                    level.setBlock(from.offset(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState(), FLAGS);
                }
            }
        }
        Blast.explode(level, from.offset(7, 1, 7), Blocks.GRAVEL.defaultBlockState());
        return "Vía demolida";
    }

    /** Caída de la ciudad: destruye un tramo de vía (con su tren y estación) o de túnel. False si no queda nada. */
    boolean collapseNext(ServerLevel level, Ground g) {
        if (!rails.isEmpty()) {
            Cell c = rails.keySet().iterator().next();
            BlockPos from = g.corner(c.x(), c.z());
            level.getChunkAt(from);
            level.getChunkAt(from.offset(CELL - 1, 0, CELL - 1));
            if (mountains.remove(c)) {
                rails.remove(c);
                wreck(level, from, 1, 9);
            } else {
                while (rails.containsKey(c)) demolish(level, g, c); // tren, estación y vía
            }
            return true;
        }
        if (!tunnels.isEmpty()) {
            Cell c = tunnels.keySet().iterator().next();
            BlockPos from = g.corner(c.x(), c.z());
            level.getChunkAt(from);
            level.getChunkAt(from.offset(CELL - 1, 0, CELL - 1));
            if (tunnels.remove(c).startsWith("ramp")) wreck(level, from, 1, 9);
            // Se rellena el subterráneo.
            for (BlockPos p : BlockPos.betweenClosed(from.below(DEPTH), from.offset(CELL - 1, -1, CELL - 1))) {
                if (level.getBlockState(p).isAir()) level.setBlock(p, Blocks.COBBLESTONE.defaultBlockState(), FLAGS);
            }
            for (BlockPos p : BlockPos.betweenClosed(from, from.offset(CELL - 1, 0, CELL - 1))) {
                if (level.getBlockState(p).isAir()) level.setBlock(p, Blocks.GRAVEL.defaultBlockState(), FLAGS);
            }
            Blast.explode(level, from.offset(7, 1, 7), Blocks.COBBLESTONE.defaultBlockState());
            return true;
        }
        stations.clear();
        trains.clear();
        mountains.clear();
        depots.clear();
        orders.clear();
        return false;
    }

    private static void wreck(ServerLevel level, BlockPos from, int low, int high) {
        for (int y = high; y >= low; y--) {
            for (int x = 0; x < CELL; x++) {
                for (int z = 0; z < CELL; z++) Blast.remove(level, from.offset(x, y, z));
            }
        }
        Blast.explode(level, from.offset(7, 1, 7), Blocks.STONE_BRICKS.defaultBlockState());
    }

    private void repaintAround(ServerLevel level, Ground g, Cell c) {
        for (int i = -1; i < 4; i++) {
            Cell n = i < 0 ? c : new Cell(c.x() + STEP[i][0], c.z() + STEP[i][1]);
            if (tunnels.containsKey(n)) paintTunnel(level, g, n);
        }
        for (int i = -1; i < 4; i++) { // las vías después: dependen de las bocas
            Cell n = i < 0 ? c : new Cell(c.x() + STEP[i][0], c.z() + STEP[i][1]);
            if (rails.containsKey(n)) paintRail(level, g, n);
        }
    }

    private static Cell side(Cell c, int i) {
        return new Cell(c.x() + STEP[i][0], c.z() + STEP[i][1]);
    }

    private static int opposite(int i) {
        return i ^ 1;
    }

    // ---------- Vías en superficie ----------
    private void paintRail(ServerLevel level, Ground g, Cell c) {
        boolean[] arm = new boolean[4];
        for (int i = 0; i < 4; i++) {
            Cell n = side(c, i);
            arm[i] = rails.containsKey(n) || ("ramp_" + SIDES.charAt(opposite(i))).equals(tunnels.get(n));
        }
        boolean ns = arm[0] || arm[1], ew = arm[2] || arm[3];
        int count = 0;
        for (boolean b : arm) if (b) count++;
        String state = ns && ew ? (count == 2 ? "corner" : "cross") : ns ? "ns" : "ew";
        if (mountains.contains(c)) {
            paintMountain(level, g, c, arm, state);
            return;
        }
        if (state.equals(rails.get(c))) return; // no se pisan las curvas del jugador
        rails.put(c, state);

        BlockPos from = g.corner(c.x(), c.z());
        for (BlockPos p : BlockPos.betweenClosed(from.above(), from.offset(CELL - 1, 6, CELL - 1))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        boolean alongZ = state.equals("ns");
        for (int a = 0; a < CELL; a++) {
            for (int w = 4; w <= 10; w++) {
                BlockState bed = (w == 4 || w == 10 ? Blocks.STONE_BRICKS : Blocks.GRAVEL).defaultBlockState();
                if (state.equals("ns") || state.equals("ew")) {
                    level.setBlock(at(from, a, w, 0, alongZ), bed, FLAGS);
                } else { // esquina o cruce: balasto hacia los dos ejes
                    level.setBlock(at(from, a, w, 0, true), bed, FLAGS);
                    level.setBlock(at(from, a, w, 0, false), bed, FLAGS);
                }
            }
        }
        if (state.equals("corner")) return; // hueco para la curva de Create
        if (state.equals("cross")) {
            for (int a = 0; a < CELL; a++) {
                if (a == 7) continue;
                track(level, at(from, a, 7, 1, true), "zo");
                track(level, at(from, a, 7, 1, false), "xo");
            }
            track(level, from.offset(7, 1, 7), "cr_o");
            return;
        }
        for (int a = 0; a < CELL; a++) track(level, at(from, a, 7, 1, alongZ), alongZ ? "zo" : "xo");
        for (int w : new int[] {3, 11}) { // farolas
            level.setBlock(at(from, 7, w, 1, alongZ), Blocks.STONE_BRICK_WALL.defaultBlockState(), FLAGS);
            level.setBlock(at(from, 7, w, 2, alongZ), Blocks.STONE_BRICK_WALL.defaultBlockState(), FLAGS);
            level.setBlock(at(from, 7, w, 3, alongZ), Blocks.LANTERN.defaultBlockState(), FLAGS);
        }
        if (stations.contains(c)) station(level, from, alongZ);
        BuildingType train = trainAt(c);
        if (train != null) SteampunkTrains.build(level, from, alongZ, train);
    }

    private void paintMountain(ServerLevel level, Ground g, Cell c, boolean[] arm, String shape) {
        StringBuilder mask = new StringBuilder(shape).append('/');
        for (int i = 0; i < 4; i++) if (mountains.contains(side(c, i))) mask.append(SIDES.charAt(i));
        String state = mask.toString();
        if (state.equals(rails.get(c))) return;
        rails.put(c, state);

        BlockPos from = g.corner(c.x(), c.z());
        boolean corner = shape.equals("corner"), cross = shape.equals("cross"), alongZ = shape.equals("ns");
        for (int x = 0; x < CELL; x++) {
            for (int z = 0; z < CELL; z++) {
                boolean inside = inside(x, z, corner, cross, alongZ);
                if (corner) inside |= x >= 4 && x <= 10 && (z == 0 && arm[0] || z == 14 && arm[1])
                        || z >= 4 && z <= 10 && (x == 14 && arm[2] || x == 0 && arm[3]);
                boolean near = corner || cross || (alongZ ? x >= 3 && x <= 11 : z >= 3 && z <= 11);
                if (!near) continue;
                for (int y = 0; y <= 7; y++) {
                    BlockState s = y == 0 ? Blocks.GRAVEL.defaultBlockState()
                            : !inside || y == 7 ? Blocks.STONE_BRICKS.defaultBlockState()
                            : Blocks.AIR.defaultBlockState();
                    if (inside && y == 7 && x % 5 == 2 && z % 5 == 2) s = Blocks.SEA_LANTERN.defaultBlockState();
                    level.setBlock(from.offset(x, y, z), s, FLAGS);
                }
            }
        }
        if (cross) {
            for (int a = 0; a < CELL; a++) {
                if (a == 7) continue;
                track(level, at(from, a, 7, 1, true), "zo");
                track(level, at(from, a, 7, 1, false), "xo");
            }
            track(level, from.offset(7, 1, 7), "cr_o");
        } else if (!corner) {
            for (int a = 0; a < CELL; a++) track(level, at(from, a, 7, 1, alongZ), alongZ ? "zo" : "xo");
        }
        // Arco de entrada donde el túnel termina.
        for (int i = 0; i < 4; i++) {
            boolean axis = corner ? arm[i] : cross ? arm[i] : (i < 2) == alongZ;
            if (axis && !mountains.contains(side(c, i))) portal(level, from, i);
        }
    }

    private static boolean inside(int x, int z, boolean corner, boolean cross, boolean alongZ) {
        if (corner) return x >= 1 && x <= 13 && z >= 1 && z <= 13;
        if (cross) return x >= 4 && x <= 10 || z >= 4 && z <= 10;
        return alongZ ? x >= 4 && x <= 10 : z >= 4 && z <= 10;
    }

    /** Arco de piedra con faroles sobre el borde indicado del módulo; deja paso de 7 de ancho. */
    private void portal(ServerLevel level, BlockPos from, int side) {
        boolean alongZ = side < 2;
        int a = side == 0 || side == 3 ? 0 : CELL - 1;
        for (int w = 2; w <= 12; w++) {
            boolean pillar = w <= 3 || w >= 11;
            for (int y = 1; y <= 8; y++) {
                if (!pillar && y < 7) continue;
                BlockState s = (y == 8 || pillar && (w == 2 || w == 12)
                        ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState();
                level.setBlock(at(from, a, w, y, alongZ), s, FLAGS);
            }
        }
        for (int w : new int[] {4, 10}) {
            level.setBlock(at(from, a, w, 6, alongZ), with(Blocks.LANTERN.defaultBlockState(), "hanging", "true"), FLAGS);
        }
        level.setBlock(at(from, a, 7, 9, alongZ), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), FLAGS);
    }

    /** Andén Steampunk victoriano con marquesina de cobre y latón, reloj y bancas; no toca la vía. */
    private void station(ServerLevel level, BlockPos from, boolean alongZ) {
        BlockState brass = SteampunkTrains.block("create", "brass_casing", Blocks.STRIPPED_DARK_OAK_LOG).defaultBlockState();
        BlockState copper = SteampunkTrains.block("create", "copper_casing", Blocks.WAXED_CUT_COPPER).defaultBlockState();
        BlockState lamp = SteampunkTrains.lamp("createdeco", "yellow_andesite_lamp", "down");
        BlockState bench = with(SteampunkTrains.block("handcrafted", "spruce_dining_bench", Blocks.SPRUCE_STAIRS).defaultBlockState(),
                "facing", alongZ ? "west" : "north");
        BlockState clock = with(SteampunkTrains.block("supplementaries", "clock_block", Blocks.CHISELED_STONE_BRICKS).defaultBlockState(),
                "facing", alongZ ? "west" : "north");

        for (int a = 0; a < CELL; a++) {
            for (int w = 10; w <= 13; w++) {
                level.setBlock(at(from, a, w, 0, alongZ), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), FLAGS);
                level.setBlock(at(from, a, w, 1, alongZ),
                        (w == 10 ? Blocks.YELLOW_CONCRETE : Blocks.SMOOTH_STONE).defaultBlockState(), FLAGS);
                level.setBlock(at(from, a, w, 6, alongZ),
                        (w == 10 || w == 13 ? Blocks.WAXED_CUT_COPPER_SLAB : Blocks.DARK_OAK_SLAB).defaultBlockState(), FLAGS);
            }
            for (int y = 2; y <= 5; y++) {
                BlockState air = Blocks.AIR.defaultBlockState();
                for (int w = 10; w <= 13; w++) level.setBlock(at(from, a, w, y, alongZ), air, FLAGS);
            }
        }
        for (int a = 1; a < CELL; a += 4) {
            for (int y = 2; y <= 5; y++) {
                level.setBlock(at(from, a, 13, y, alongZ), y == 2 || y == 5 ? brass : copper, FLAGS);
            }
            level.setBlock(at(from, a, 12, 5, alongZ), lamp, FLAGS);
        }
        // Reloj de estación en el centro del andén
        level.setBlock(at(from, 7, 13, 3, alongZ), brass, FLAGS);
        level.setBlock(at(from, 7, 13, 4, alongZ), clock, FLAGS);
        level.setBlock(at(from, 7, 13, 5, alongZ), brass, FLAGS);
        for (int a : new int[] {3, 4, 10, 11}) { // bancos mirando a la vía
            level.setBlock(at(from, a, 12, 2, alongZ), bench, FLAGS);
        }
    }

    // ---------- Túneles ----------
    private void paintTunnel(ServerLevel level, Ground g, Cell c) {
        if (tunnels.get(c).startsWith("ramp")) return; // las bocas no se repintan
        BlockPos from = g.corner(c.x(), c.z());
        boolean[] arm = new boolean[4];
        for (int i = 0; i < 4; i++) {
            String n = tunnels.get(side(c, i));
            // Una boca solo conecta por el lado contrario al de su vía.
            arm[i] = n != null && (!n.startsWith("ramp") || n.equals("ramp_" + SIDES.charAt(i)));
        }
        StringBuilder mask = new StringBuilder("t:");
        for (int i = 0; i < 4; i++) if (arm[i]) mask.append(SIDES.charAt(i));
        String state = mask.toString();
        if (state.equals(tunnels.get(c))) return;
        tunnels.put(c, state);
        flat(level, from, arm);
    }

    private void flat(ServerLevel level, BlockPos from, boolean[] arm) {
        boolean ns = arm[0] || arm[1], ew = arm[2] || arm[3];
        int count = 0;
        for (boolean b : arm) if (b) count++;
        boolean corner = ns && ew && count == 2, cross = ns && ew && count > 2;
        boolean alongZ = ns && !ew;
        for (int x = 0; x < CELL; x++) {
            for (int z = 0; z < CELL; z++) {
                boolean inside = corner ? x >= 1 && x <= 13 && z >= 1 && z <= 13
                        : cross ? x >= 4 && x <= 10 || z >= 4 && z <= 10
                        : alongZ ? x >= 4 && x <= 10 : z >= 4 && z <= 10;
                // En una esquina, las bocas de los lados conectados llegan hasta el borde.
                if (corner) inside |= x >= 4 && x <= 10 && (z == 0 && arm[0] || z == 14 && arm[1])
                        || z >= 4 && z <= 10 && (x == 14 && arm[2] || x == 0 && arm[3]);
                // Los extremos sin vecino se tapian.
                if (z == 0 && !arm[0] || z == 14 && !arm[1] || x == 14 && !arm[2] || x == 0 && !arm[3]) inside = false;
                boolean near = corner || cross || (alongZ ? x >= 3 && x <= 11 : z >= 3 && z <= 11);
                if (!near) continue;
                for (int y = -DEPTH; y <= -2; y++) {
                    BlockState s = !inside || y == -2 ? Blocks.STONE_BRICKS.defaultBlockState()
                            : y == -DEPTH ? Blocks.GRAVEL.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    if (inside && y == -2 && x % 5 == 2 && z % 5 == 2) s = Blocks.SEA_LANTERN.defaultBlockState();
                    level.setBlock(from.offset(x, y, z), s, FLAGS);
                }
            }
        }
        int rail = 1 - DEPTH;
        if (corner) return;
        if (cross) {
            for (int a = 0; a < CELL; a++) {
                if (a == 7) continue;
                if (a < 7 ? arm[0] : arm[1]) track(level, at(from, a, 7, rail, true), "zo");
                if (a < 7 ? arm[3] : arm[2]) track(level, at(from, a, 7, rail, false), "xo");
            }
            track(level, from.offset(7, rail, 7), "cr_o");
            return;
        }
        boolean low = alongZ ? arm[0] : arm[3], high = alongZ ? arm[1] : arm[2];
        boolean end = !low && !high;
        for (int a = low || end ? 0 : 1; a < (high || end ? CELL : CELL - 1); a++) {
            if (end && (a == 0 || a == 14)) continue;
            track(level, at(from, a, 7, rail, alongZ), alongZ ? "zo" : "xo");
        }
    }

    /** Boca: baja 8 bloques en 8 tramos a 45 grados, desde el lado de la vía en superficie. */
    private void ramp(ServerLevel level, BlockPos from, int side) {
        boolean alongZ = side < 2, fromEnd = side == 1 || side == 2;
        // Sentido en que sube la vía: hacia la superficie.
        String up = new String[] {"an", "as", "ae", "aw"}[side];
        for (int d = 0; d < CELL; d++) { // d: distancia al borde de la superficie
            int a = fromEnd ? CELL - 1 - d : d;
            int rail = d < 3 ? 1 : d < 11 ? 3 - d : -7; // 1, luego 0 .. -7
            int floor = rail - 1;
            for (int w = 3; w <= 11; w++) {
                boolean wall = w == 3 || w == 11;
                level.setBlock(at(from, a, w, floor, alongZ),
                        (wall ? Blocks.STONE_BRICKS : Blocks.GRAVEL).defaultBlockState(), FLAGS);
                int top = rail + 5 <= -2 ? -2 : 6; // ya enterrada: la superficie no se toca
                for (int y = rail; y <= top; y++) {
                    BlockState s = wall && y <= Math.min(top, 1) || top == -2 && y == top
                            ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    level.setBlock(at(from, a, w, y, alongZ), s, FLAGS);
                }
            }
            track(level, at(from, a, 7, rail, alongZ), d >= 3 && d < 11 ? up : alongZ ? "zo" : "xo");
        }
    }

    // ---------- Utilidades ----------
    private static BlockPos at(BlockPos from, int along, int across, int y, boolean alongZ) {
        return alongZ ? from.offset(across, y, along) : from.offset(along, y, across);
    }

    private static void track(ServerLevel level, BlockPos p, String shape) {
        Block track = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "track"));
        if (track == Blocks.AIR) return;
        level.setBlock(p, with(track.defaultBlockState(), "shape", shape), FLAGS);
    }

    private static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? state : set(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    // ---------- Guardado ----------
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("rails", cells(rails));
        tag.put("tunnels", cells(tunnels));
        tag.put("trains", cells(trains));
        ListTag list = new ListTag();
        stations.forEach(c -> list.add(entry(c)));
        tag.put("stations", list);
        ListTag hills = new ListTag();
        mountains.forEach(c -> hills.add(entry(c)));
        tag.put("mountains", hills);
        ListTag stores = new ListTag();
        depots.forEach((c, stock) -> {
            CompoundTag e = entry(c);
            e.putIntArray("stock", stock.clone());
            stores.add(e);
        });
        tag.put("depots", stores);
        ListTag wanted = new ListTag();
        orders.forEach((c, order) -> {
            CompoundTag e = entry(c);
            e.putIntArray("order", order.clone());
            wanted.add(e);
        });
        tag.put("orders", wanted);
        return tag;
    }

    void load(CompoundTag tag) {
        read(tag, "rails", rails);
        read(tag, "tunnels", tunnels);
        read(tag, "trains", trains);
        for (Tag t : tag.getList("stations", Tag.TAG_COMPOUND)) stations.add(cell((CompoundTag) t));
        for (Tag t : tag.getList("mountains", Tag.TAG_COMPOUND)) mountains.add(cell((CompoundTag) t));
        for (Tag t : tag.getList("orders", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            int[] saved = e.getIntArray("order");
            if (saved.length == 3) orders.put(cell(e), saved);
        }
        for (Tag t : tag.getList("depots", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            int[] stock = depot(cell(e)), saved = e.getIntArray("stock");
            System.arraycopy(saved, 0, stock, 0, Math.min(saved.length, stock.length));
        }
    }

    private static CompoundTag entry(Cell c) {
        CompoundTag e = new CompoundTag();
        e.putInt("x", c.x());
        e.putInt("z", c.z());
        return e;
    }

    private static Cell cell(CompoundTag e) {
        return new Cell(e.getInt("x"), e.getInt("z"));
    }

    private static ListTag cells(Map<Cell, String> map) {
        ListTag list = new ListTag();
        map.forEach((c, state) -> {
            CompoundTag e = entry(c);
            e.putString("state", state);
            list.add(e);
        });
        return list;
    }

    private static void read(CompoundTag tag, String key, Map<Cell, String> into) {
        for (Tag t : tag.getList(key, Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            into.put(cell(e), e.getString("state"));
        }
    }
}
