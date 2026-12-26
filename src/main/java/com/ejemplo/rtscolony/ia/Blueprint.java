package com.ejemplo.rtscolony.ia;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Convierte el plano (JSON) que escribe la IA en bloques. La IA nunca coloca nada por sí misma:
 * solo se aceptan las operaciones y bloques de esta clase, y todo queda recortado al lote.
 * Coordenadas del plano: x ancho, y alto (0 = suelo), z fondo; la fachada está en z máximo.
 */
public final class Blueprint {
    public static final int CELL = 15;
    public static final int MAX_HEIGHT = 48;
    private static final int MAX_OPS = 250;
    private static final long MAX_WORK = 600_000; // celdas escritas, para que un plano absurdo no cuelgue

    public record Block(String name, Map<String, String> props) {
        public static final Block AIR = new Block("air", Map.of());

        static Block of(String name) {
            return new Block(name, Map.of());
        }
    }

    public final String name;
    public final int modules, side, height;
    public final int blockCount, wood, stone, replaced;
    private final Block[] cells; // tamaño side * height * side

    public Block get(int x, int y, int z) {
        return cells[(y * side + z) * side + x];
    }

    // ---------- Catálogo ----------
    private static final List<String> COLORS = List.of("white", "orange", "magenta", "light_blue", "yellow",
            "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    private static final List<String> SHAPED = List.of("stone_brick", "cobblestone", "brick", "deepslate_brick",
            "deepslate_tile", "polished_blackstone_brick", "sandstone", "quartz", "dark_oak", "oak", "spruce",
            "birch", "nether_brick", "prismarine_brick", "dark_prismarine", "polished_andesite", "mud_brick", "purpur");
    private static final Set<String> BLOCKS = catalog();

    private static Set<String> catalog() {
        var set = new java.util.HashSet<>(List.of("stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks",
                "chiseled_stone_bricks", "smooth_stone", "cobblestone", "stone", "andesite", "polished_andesite",
                "deepslate_bricks", "deepslate_tiles", "polished_deepslate", "polished_blackstone_bricks",
                "blackstone", "bricks", "nether_bricks", "red_nether_bricks", "sandstone", "smooth_sandstone",
                "cut_sandstone", "chiseled_sandstone", "red_sandstone", "quartz_block", "smooth_quartz",
                "quartz_bricks", "quartz_pillar", "chiseled_quartz_block", "prismarine_bricks", "dark_prismarine",
                "end_stone_bricks", "purpur_block", "mud_bricks", "calcite", "tuff", "terracotta", "oak_planks",
                "spruce_planks", "birch_planks", "dark_oak_planks", "jungle_planks", "acacia_planks", "oak_log",
                "spruce_log", "dark_oak_log", "stripped_oak_log", "glass", "glass_pane", "glowstone",
                "sea_lantern", "shroomlight", "bookshelf", "gold_block", "iron_block", "waxed_copper_block",
                "waxed_oxidized_copper", "iron_bars", "oak_fence", "spruce_fence", "dark_oak_fence",
                "nether_brick_fence", "stone_brick_wall", "cobblestone_wall", "brick_wall",
                "deepslate_brick_wall", "deepslate_tile_wall", "polished_blackstone_brick_wall", "sandstone_wall",
                "lantern", "soul_lantern", "end_rod", "chain", "smooth_stone_slab"));
        for (String c : COLORS) {
            for (String suffix : List.of("_concrete", "_terracotta", "_stained_glass", "_stained_glass_pane",
                    "_wool", "_carpet")) {
                set.add(c + suffix);
            }
        }
        for (String s : SHAPED) {
            set.add(s + "_stairs");
            set.add(s + "_slab");
        }
        return set;
    }

    public static String instructions() {
        return """
                Eres arquitecto de un juego de bloques (Minecraft). Responde SOLO con un objeto JSON:
                {"nombre":"...","modulos":1|2|3,"ops":[...]}
                modulos fija el lote: 1 = ancho 13 x fondo 12; 2 = 28 x 27; 3 = 43 x 42. Alto máximo 47.
                Coordenadas [x,y,z]: x ancho, y alto (0 = suelo), z fondo. La FACHADA y la puerta van en z máximo.
                Las ops se aplican en orden; las posteriores pisan a las anteriores. Operaciones:
                {"op":"box","from":[],"to":[],"block":""} sólido
                {"op":"walls","from":[],"to":[],"block":""} solo las 4 paredes
                {"op":"clear","from":[],"to":[]} vaciar
                {"op":"window","from":[],"to":[],"block":"red_stained_glass_pane","arch":"pointed"|"none"} rectángulo plano (x o z constante) dentro de una pared
                {"op":"gable_roof","from":[x1,y,z1],"to":[x2,y,z2],"block":"deepslate_tile_stairs","axis":"x"|"z","gable":"stone_bricks"} tejado a dos aguas; axis es la dirección de la cumbrera
                {"op":"pyramid","from":[x1,y,z1],"to":[x2,y,z2],"block":"","rise":3} aguja o pirámide hueca; rise alto = más afilada
                {"op":"cylinder","center":[],"radius":4,"height":10,"block":"","hollow":true}
                {"op":"dome","center":[],"radius":6,"block":""}
                {"op":"door","at":[x,1,z]} puerta doble
                {"op":"block","at":[],"block":""}
                Cualquier op admite "mirror_x":true para repetirla simétrica en el otro lado.
                Bloques: nombres vanilla sin "minecraft:" (piedra, ladrillos, cuarzo, madera, hormigón, terracota,
                cristal de colores, _stairs, _slab, _wall, _fence, lantern). Deja el interior hueco y transitable.
                Usa entre 20 y 90 ops y respeta el estilo pedido con detalle (torres, contrafuertes, ventanas).
                """;
    }

    private static final class Builder {
        final int side, width, depth;
        final Block[] cells;
        int top = 1, replaced;
        long work;

        Builder(int modules) {
            side = CELL * modules;
            width = side - 2;
            depth = side - 3; // margen delantero para la entidad ancla
            cells = new Block[side * MAX_HEIGHT * side];
            Arrays.fill(cells, Block.AIR);
            for (int x = 0; x < side; x++) {
                for (int z = 0; z < side; z++) cells[z * side + x] = Block.of("smooth_stone");
            }
        }

        void set(int x, int y, int z, Block b) {
            if (++work > MAX_WORK) throw new IllegalArgumentException("El plano es demasiado complejo");
            if (x < 0 || x >= width || y < 0 || y >= MAX_HEIGHT || z < 0 || z >= depth) return;
            cells[(y * side + (z + 1)) * side + (x + 1)] = b;
            if (!b.equals(Block.AIR)) top = Math.max(top, y + 1);
        }

        Block block(String raw) {
            String id = raw.toLowerCase(java.util.Locale.ROOT).replace("minecraft:", "").trim();
            if (id.equals("air")) return Block.AIR;
            if (!BLOCKS.contains(id)) {
                replaced++;
                id = "stone_bricks";
            }
            if (id.endsWith("lantern") && !id.equals("sea_lantern")) return new Block(id, Map.of("hanging", "false"));
            return Block.of(id);
        }
    }

    private static int[] point(JsonObject o, String key) {
        JsonArray a = o.getAsJsonArray(key);
        if (a == null || a.size() != 3) throw new IllegalArgumentException("Falta " + key);
        int[] p = new int[3];
        for (int i = 0; i < 3; i++) p[i] = Math.max(-64, Math.min(128, (int) Math.round(a.get(i).getAsDouble())));
        return p;
    }

    private static int number(JsonObject o, String key, int fallback, int min, int max) {
        int v = o.has(key) ? (int) Math.round(o.get(key).getAsDouble()) : fallback;
        return Math.max(min, Math.min(max, v));
    }

    private static String text(JsonObject o, String key, String fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : fallback;
    }

    private static boolean flag(JsonObject o, String key) {
        return o.has(key) && o.get(key).getAsBoolean();
    }

    /** Lee la respuesta de la IA. Las operaciones mal escritas se saltan. */
    public static Blueprint parse(String reply) {
        int start = reply.indexOf('{'), end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) throw new IllegalArgumentException("La IA no envió un plano");
        JsonObject root;
        JsonArray ops;
        int modules;
        String name;
        try {
            root = JsonParser.parseString(reply.substring(start, end + 1)).getAsJsonObject();
            ops = root.getAsJsonArray("ops");
            modules = number(root, "modulos", 2, 1, 3);
            name = text(root, "nombre", "Diseño").replaceAll("[\\p{Cntrl}§]", "").trim();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("El plano llegó cortado o mal escrito; inténtalo de nuevo");
        }
        if (ops == null || ops.isEmpty()) throw new IllegalArgumentException("El plano no tiene operaciones");
        if (name.isEmpty()) name = "Diseño";
        if (name.length() > 40) name = name.substring(0, 40);

        Builder b = new Builder(modules);
        List<int[]> doors = new ArrayList<>();
        int applied = 0;
        for (int i = 0; i < Math.min(MAX_OPS, ops.size()); i++) {
            try {
                JsonObject o = ops.get(i).getAsJsonObject();
                apply(b, o, false, false, doors);
                boolean mx = flag(o, "mirror_x"), mz = flag(o, "mirror_z");
                if (mx) apply(b, o, true, false, doors);
                if (mz) apply(b, o, false, true, doors);
                if (mx && mz) apply(b, o, true, true, doors);
                applied++;
            } catch (IllegalArgumentException e) {
                if (b.work > MAX_WORK) throw e;
            } catch (RuntimeException e) {
                // operación con tipos incorrectos: se ignora
            }
        }
        if (applied == 0 || b.top < 3) throw new IllegalArgumentException("El plano no levanta ningún edificio");
        for (int[] d : doors) { // al final, para que ninguna pared las tape
            for (int dx = 0; dx < 2; dx++) {
                for (int dy = 0; dy < 2; dy++) {
                    b.set(d[0] + dx, d[1] + dy, d[2], new Block("dark_oak_door", Map.of(
                            "facing", "north", "half", dy == 0 ? "lower" : "upper",
                            "hinge", dx == 0 ? "left" : "right", "open", "false", "powered", "false")));
                }
            }
        }
        return new Blueprint(name, modules, b);
    }

    private static void apply(Builder b, JsonObject o, boolean mx, boolean mz, List<int[]> doors) {
        String op = text(o, "op", "");
        switch (op) {
            case "box", "walls", "clear", "window", "gable_roof", "pyramid" -> {
                int[] p = point(o, "from"), q = point(o, "to");
                if (mx) {
                    p[0] = b.width - 1 - p[0];
                    q[0] = b.width - 1 - q[0];
                }
                if (mz) {
                    p[2] = b.depth - 1 - p[2];
                    q[2] = b.depth - 1 - q[2];
                }
                int[] lo = new int[3], hi = new int[3];
                for (int i = 0; i < 3; i++) {
                    lo[i] = Math.min(p[i], q[i]);
                    hi[i] = Math.max(p[i], q[i]);
                }
                int[] limit = {b.width - 1, MAX_HEIGHT - 1, b.depth - 1};
                for (int i = 0; i < 3; i++) { // recorta al lote antes de recorrer
                    lo[i] = Math.max(0, Math.min(limit[i], lo[i]));
                    hi[i] = Math.max(0, Math.min(limit[i], hi[i]));
                }
                switch (op) {
                    case "gable_roof" -> gable(b, o, lo, hi);
                    case "pyramid" -> pyramid(b, o, lo, hi);
                    case "window" -> window(b, o, lo, hi);
                    default -> {
                        Block block = op.equals("clear") ? Block.AIR : b.block(text(o, "block", "stone_bricks"));
                        for (int y = Math.max(0, lo[1]); y <= Math.min(MAX_HEIGHT - 1, hi[1]); y++) {
                            for (int x = lo[0]; x <= hi[0]; x++) {
                                for (int z = lo[2]; z <= hi[2]; z++) {
                                    if (op.equals("walls") && x != lo[0] && x != hi[0] && z != lo[2] && z != hi[2]) continue;
                                    b.set(x, y, z, block);
                                }
                            }
                        }
                    }
                }
            }
            case "cylinder", "dome" -> {
                int[] c = point(o, "center");
                if (mx) c[0] = b.width - 1 - c[0];
                if (mz) c[2] = b.depth - 1 - c[2];
                boolean dome = op.equals("dome");
                int r = number(o, "radius", 4, 1, 21);
                int h = dome ? r + 1 : number(o, "height", 6, 1, MAX_HEIGHT);
                boolean hollow = dome || flag(o, "hollow");
                Block block = b.block(text(o, "block", "stone_bricks"));
                for (int y = 0; y < h; y++) {
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            double d = Math.sqrt(dx * dx + dz * dz + (dome ? y * y : 0));
                            if (d > r + 0.5 || hollow && d < r - (dome ? 0.8 : 0.5)) continue;
                            b.set(c[0] + dx, c[1] + y, c[2] + dz, block);
                        }
                    }
                }
            }
            case "door" -> {
                int[] at = point(o, "at");
                if (mx) at[0] = b.width - 2 - at[0];
                if (mz) at[2] = b.depth - 1 - at[2];
                doors.add(at);
            }
            case "block" -> {
                int[] at = point(o, "at");
                if (mx) at[0] = b.width - 1 - at[0];
                if (mz) at[2] = b.depth - 1 - at[2];
                b.set(at[0], at[1], at[2], b.block(text(o, "block", "stone_bricks")));
            }
            default -> throw new IllegalArgumentException("Operación desconocida: " + op);
        }
    }

    /** Ventana: en arco apuntado, las filas de arriba se van estrechando. */
    private static void window(Builder b, JsonObject o, int[] lo, int[] hi) {
        boolean alongX = hi[0] - lo[0] >= hi[2] - lo[2];
        int from = alongX ? lo[0] : lo[2], to = alongX ? hi[0] : hi[2];
        int fixed = alongX ? lo[2] : lo[0];
        Block glass = b.block(text(o, "block", "glass_pane"));
        boolean pointed = text(o, "arch", "none").equals("pointed");
        for (int y = Math.max(0, lo[1]); y <= Math.min(MAX_HEIGHT - 1, hi[1]); y++) {
            int inset = pointed ? Math.max(0, (to - from) / 2 - (hi[1] - y)) : 0;
            for (int u = from + inset; u <= to - inset; u++) {
                b.set(alongX ? u : fixed, y, alongX ? fixed : u, glass);
            }
        }
    }

    private static void gable(Builder b, JsonObject o, int[] lo, int[] hi) {
        String roofName = text(o, "block", "stone_brick_stairs");
        Block roof = b.block(roofName);
        boolean stairs = roof.name().endsWith("_stairs");
        boolean ridgeZ = !text(o, "axis", "z").equals("x");
        Block wall = o.has("gable") ? b.block(o.get("gable").getAsString()) : null;
        int a = ridgeZ ? lo[0] : lo[2], c = ridgeZ ? hi[0] : hi[2];
        int e = ridgeZ ? lo[2] : lo[0], f = ridgeZ ? hi[2] : hi[0];
        for (int k = 0; a + k <= c - k; k++) {
            int y = lo[1] + k;
            for (int w = e; w <= f; w++) {
                for (int end = 0; end < 2; end++) {
                    int u = end == 0 ? a + k : c - k;
                    Block piece = roof;
                    if (stairs && a + k != c - k) {
                        String facing = ridgeZ ? (end == 0 ? "east" : "west") : (end == 0 ? "south" : "north");
                        piece = new Block(roof.name(), Map.of("facing", facing, "half", "bottom", "shape", "straight"));
                    } else if (stairs) { // cumbrera
                        piece = b.block(roof.name().replace("_stairs", "_slab"));
                    }
                    b.set(ridgeZ ? u : w, y, ridgeZ ? w : u, piece);
                }
            }
            if (wall != null) {
                for (int u = a + k + 1; u < c - k; u++) {
                    b.set(ridgeZ ? u : e, y, ridgeZ ? e : u, wall);
                    b.set(ridgeZ ? u : f, y, ridgeZ ? f : u, wall);
                }
            }
        }
    }

    private static void pyramid(Builder b, JsonObject o, int[] lo, int[] hi) {
        Block block = b.block(text(o, "block", "stone_bricks"));
        int rise = number(o, "rise", 1, 1, 6);
        for (int k = 0; lo[0] + k <= hi[0] - k && lo[2] + k <= hi[2] - k; k++) {
            for (int r = 0; r < rise; r++) {
                int y = lo[1] + k * rise + r;
                for (int x = lo[0] + k; x <= hi[0] - k; x++) {
                    for (int z = lo[2] + k; z <= hi[2] - k; z++) {
                        if (x == lo[0] + k || x == hi[0] - k || z == lo[2] + k || z == hi[2] - k) b.set(x, y, z, block);
                    }
                }
            }
        }
    }

    private Blueprint(String name, int modules, Builder b) {
        this.name = name;
        this.modules = modules;
        this.side = b.side;
        this.height = b.top;
        this.replaced = b.replaced;
        this.cells = Arrays.copyOf(b.cells, side * height * side);
        connect();
        int solid = 0, timber = 0;
        for (int i = side * side; i < cells.length; i++) { // el pavimento no se cobra
            String n = cells[i].name();
            if (n.equals("air")) continue;
            solid++;
            if (n.startsWith("oak_") || n.startsWith("spruce_") || n.startsWith("birch_")
                    || n.startsWith("dark_oak_") || n.startsWith("jungle_") || n.startsWith("acacia_")
                    || n.startsWith("stripped_") || n.equals("bookshelf")) {
                timber++;
            }
        }
        this.blockCount = solid;
        this.wood = timber / 15;
        this.stone = Math.max(10, (solid - timber) / 20);
    }

    /** Paneles, rejas, vallas y muretes no se unen solos al colocarse como estructura. */
    private void connect() {
        Object[][] sides = {{"north", 0, -1}, {"south", 0, 1}, {"east", 1, 0}, {"west", -1, 0}};
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < side; z++) {
                for (int x = 0; x < side; x++) {
                    String n = get(x, y, z).name();
                    boolean wall = n.endsWith("_wall");
                    if (!wall && !n.endsWith("_pane") && !n.endsWith("_fence") && !n.equals("iron_bars")) continue;
                    Map<String, String> props = new LinkedHashMap<>();
                    for (Object[] s : sides) {
                        int ox = x + (int) s[1], oz = z + (int) s[2];
                        boolean joins = ox >= 0 && oz >= 0 && ox < side && oz < side && !loose(get(ox, y, oz).name());
                        props.put((String) s[0], wall ? (joins ? "low" : "none") : String.valueOf(joins));
                    }
                    if (wall) props.put("up", "true");
                    cells[(y * side + z) * side + x] = new Block(n, props);
                }
            }
        }
    }

    private static boolean loose(String n) {
        return n.equals("air") || n.endsWith("lantern") && !n.equals("sea_lantern") || n.equals("end_rod")
                || n.equals("chain") || n.endsWith("_carpet") || n.endsWith("_slab") || n.endsWith("_stairs")
                || n.endsWith("_door");
    }

    /** Aspecto infectado: piedra enmohecida y telarañas. */
    public Block infected(int x, int y, int z) {
        Block block = get(x, y, z);
        int noise = Math.floorMod(x * 31 + y * 17 + z * 13, 11);
        if (block.name().equals("air")) return y > 0 && y < 4 && noise == 0 ? Block.of("cobweb") : block;
        if (noise < 4 && block.props().isEmpty() && !block.name().contains("glass")) {
            return Block.of(noise < 2 ? "mossy_cobblestone" : "mossy_stone_bricks");
        }
        return block;
    }
}
