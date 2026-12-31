package com.ejemplo.rtscolony.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayDeque;
import java.util.Set;

/**
 * Convierte las órdenes de construcción de la IA en bloques. La respuesta no es de fiar:
 * solo se aceptan bloques de la lista y las coordenadas se recortan al lote. Sin clases de Minecraft.
 */
public final class DesignSpec {
    public static final int MAX_HEIGHT = 48;
    private static final int MAX_OPS = 400;

    public static final Set<String> BLOCKS = Set.of(
            "air", "stone", "cobblestone", "mossy_cobblestone", "stone_bricks", "chiseled_stone_bricks",
            "smooth_stone", "andesite", "polished_andesite", "diorite", "polished_diorite", "granite",
            "polished_granite", "deepslate_bricks", "deepslate_tiles", "polished_deepslate",
            "polished_blackstone_bricks", "bricks", "nether_bricks", "quartz_block", "smooth_quartz",
            "quartz_pillar", "sandstone", "smooth_sandstone", "cut_sandstone", "red_sandstone", "prismarine_bricks",
            "oak_planks", "spruce_planks", "birch_planks", "dark_oak_planks", "oak_log", "spruce_log",
            "white_concrete", "gray_concrete", "light_gray_concrete", "black_concrete", "red_concrete",
            "blue_concrete", "green_concrete", "yellow_concrete", "brown_concrete", "white_terracotta",
            "red_terracotta", "terracotta", "copper_block", "oxidized_copper", "gold_block", "iron_block",
            "glass", "glass_pane", "red_stained_glass_pane", "blue_stained_glass_pane",
            "yellow_stained_glass_pane", "purple_stained_glass_pane", "light_blue_stained_glass_pane",
            "iron_bars", "oak_fence", "spruce_fence", "lantern", "sea_lantern", "glowstone", "shroomlight",
            "end_rod", "bookshelf", "barrel", "hay_block", "white_wool", "red_wool", "red_carpet",
            "grass_block", "oak_leaves", "cobweb", "sculk");

    /** Bloques: índice [x][y][z]; null = no se toca. */
    public record Design(String name, int side, int height, String[][][] blocks, int solid) {
        public int wood() {
            return Math.min(1500, Math.max(30, solid / 30));
        }

        public int stone() {
            return Math.min(2500, Math.max(50, solid / 15));
        }
    }

    private DesignSpec() {}

    public static String prompt(int side) {
        return "Eres arquitecto de Minecraft. Responde SOLO un objeto JSON: {\"nombre\":\"...\",\"ops\":[...]}. "
                + "Lote de " + side + "x" + side + ": x y z van de 0 a " + (side - 1) + "; y es la altura, de 1 a "
                + (MAX_HEIGHT - 1) + " (el suelo y=0 ya existe). La fachada y la puerta miran a z=" + (side - 1) + ". "
                + "Cada op es una lista: "
                + "[\"llenar\",x1,y1,z1,x2,y2,z2,bloque] sólido; "
                + "[\"paredes\",x1,y1,z1,x2,y2,z2,bloque] solo las 4 paredes; "
                + "[\"cilindro\",cx,y1,cz,radio,y2,bloque] torre redonda hueca; "
                + "[\"piramide\",x1,y,z1,x2,z2,bloque] techo en punta o aguja hueca; "
                + "[\"tejado\",x1,y,z1,x2,z2,\"x\" o \"z\",bloque] techo a dos aguas con caballete en ese eje; "
                + "[\"bloque\",x,y,z,bloque]. Las ops se aplican en orden; usa bloque \"air\" para abrir puertas "
                + "y ventanas. Haz el edificio hueco, con puerta de al menos 2x3, ventanas, luces y detalles "
                + "del estilo pedido. Máximo 150 ops. Bloques permitidos: " + String.join(",", BLOCKS);
    }

    public static Design parse(String answer, int side) throws IllegalArgumentException {
        int from = answer.indexOf('{'), to = answer.lastIndexOf('}');
        if (from < 0 || to < from) throw new IllegalArgumentException("sin JSON");
        JsonObject root;
        JsonArray ops;
        try {
            root = JsonParser.parseString(answer.substring(from, to + 1)).getAsJsonObject();
            ops = root.getAsJsonArray("ops");
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("JSON incompleto");
        }
        if (ops == null) throw new IllegalArgumentException("sin ops");

        String[][][] b = new String[side][MAX_HEIGHT][side];
        int count = 0;
        for (JsonElement element : ops) {
            if (++count > MAX_OPS) break;
            try {
                apply(b, element.getAsJsonArray());
            } catch (RuntimeException e) {
                // Una orden mal formada se omite; el resto del diseño sigue.
            }
        }
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                if (b[x][0][z] == null || b[x][0][z].equals("air")) b[x][0][z] = "smooth_stone";
            }
        }
        light(b);
        int solid = 0, height = 1;
        for (int x = 0; x < side; x++) {
            for (int y = 1; y < MAX_HEIGHT; y++) {
                for (int z = 0; z < side; z++) {
                    if (b[x][y][z] != null && !b[x][y][z].equals("air")) {
                        solid++;
                        height = Math.max(height, y + 1);
                    }
                }
            }
        }
        if (solid < 40) throw new IllegalArgumentException("casi no tiene bloques");
        String name = root.has("nombre") ? root.get("nombre").getAsString() : "Diseño";
        name = name.replaceAll("[\\p{Cntrl}§]", "").trim();
        if (name.isEmpty()) name = "Diseño";
        return new Design(name.substring(0, Math.min(28, name.length())), side, height, b, solid);
    }

    private static void apply(String[][][] b, JsonArray op) {
        String kind = op.get(0).getAsString();
        String block = op.get(op.size() - 1).getAsString().replace("minecraft:", "");
        if (!BLOCKS.contains(block)) block = "stone_bricks";
        int side = b.length;
        switch (kind) {
            case "bloque" -> set(b, num(op, 1), num(op, 2), num(op, 3), block);
            case "llenar", "paredes" -> {
                int x1 = clamp(Math.min(num(op, 1), num(op, 4)), side), x2 = clamp(Math.max(num(op, 1), num(op, 4)), side);
                int y1 = clamp(Math.min(num(op, 2), num(op, 5)), MAX_HEIGHT), y2 = clamp(Math.max(num(op, 2), num(op, 5)), MAX_HEIGHT);
                int z1 = clamp(Math.min(num(op, 3), num(op, 6)), side), z2 = clamp(Math.max(num(op, 3), num(op, 6)), side);
                boolean walls = kind.equals("paredes");
                for (int x = x1; x <= x2; x++) {
                    for (int y = y1; y <= y2; y++) {
                        for (int z = z1; z <= z2; z++) {
                            if (!walls || x == x1 || x == x2 || z == z1 || z == z2) set(b, x, y, z, block);
                        }
                    }
                }
            }
            case "cilindro" -> {
                int cx = num(op, 1), y1 = num(op, 2), cz = num(op, 3), y2 = num(op, 5);
                int r = Math.max(1, Math.min(side / 2, num(op, 4)));
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        if (Math.round(Math.sqrt(x * x + z * z)) != r) continue;
                        for (int y = clamp(y1, MAX_HEIGHT); y <= clamp(y2, MAX_HEIGHT); y++) set(b, cx + x, y, cz + z, block);
                    }
                }
            }
            case "piramide" -> {
                int x1 = clamp(num(op, 1), side), y = num(op, 2), z1 = clamp(num(op, 3), side);
                int x2 = clamp(num(op, 4), side), z2 = clamp(num(op, 5), side);
                for (; x1 <= x2 && z1 <= z2 && y < MAX_HEIGHT; x1++, x2--, z1++, z2--, y++) {
                    for (int x = x1; x <= x2; x++) {
                        set(b, x, y, z1, block);
                        set(b, x, y, z2, block);
                    }
                    for (int z = z1; z <= z2; z++) {
                        set(b, x1, y, z, block);
                        set(b, x2, y, z, block);
                    }
                }
            }
            case "tejado" -> {
                int x1 = clamp(num(op, 1), side), y = num(op, 2), z1 = clamp(num(op, 3), side);
                int x2 = clamp(num(op, 4), side), z2 = clamp(num(op, 5), side);
                boolean alongX = op.get(6).getAsString().equals("x");
                int a = alongX ? z1 : x1, c = alongX ? z2 : x2;
                for (; a <= c && y < MAX_HEIGHT; a++, c--, y++) {
                    for (int i = alongX ? x1 : z1; i <= (alongX ? x2 : z2); i++) {
                        set(b, alongX ? i : a, y, alongX ? a : i, block);
                        set(b, alongX ? i : c, y, alongX ? c : i, block);
                    }
                }
            }
            default -> {
            }
        }
    }

    private static int num(JsonArray op, int i) {
        return (int) Math.round(op.get(i).getAsDouble());
    }

    private static int clamp(int v, int size) {
        return Math.max(0, Math.min(size - 1, v));
    }

    private static void set(String[][][] b, int x, int y, int z, String block) {
        if (x >= 0 && x < b.length && y >= 0 && y < MAX_HEIGHT && z >= 0 && z < b.length) b[x][y][z] = block;
    }

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    public static boolean isLamp(String n) {
        return n != null && (n.equals("sea_lantern") || n.equals("glowstone") || n.equals("lantern")
                || n.equals("shroomlight") || n.equals("end_rod"));
    }

    private static boolean passes(String n) {
        return n == null || n.equals("air") || n.contains("glass") || n.equals("iron_bars") || n.endsWith("_fence")
                || n.equals("lantern") || n.equals("end_rod") || n.equals("cobweb") || n.endsWith("_carpet");
    }

    private static void spread(String[][][] b, int[][][] level, int x, int y, int z) {
        level[x][y][z] = 15;
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] {x, y, z});
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            int next = level[p[0]][p[1]][p[2]] - 1;
            for (int[] d : SIDES) {
                int nx = p[0] + d[0], ny = p[1] + d[1], nz = p[2] + d[2];
                if (nx < 0 || ny < 0 || nz < 0 || nx >= b.length || ny >= MAX_HEIGHT || nz >= b.length) continue;
                if (level[nx][ny][nz] >= next || !passes(b[nx][ny][nz])) continue;
                level[nx][ny][nz] = next;
                queue.add(new int[] {nx, ny, nz});
            }
        }
    }

    /** Pone lámparas en el suelo de los espacios techados que quedaron oscuros. */
    static void light(String[][][] b) {
        int side = b.length;
        int[][][] level = new int[side][MAX_HEIGHT][side];
        for (int x = 0; x < side; x++) {
            for (int y = 0; y < MAX_HEIGHT; y++) {
                for (int z = 0; z < side; z++) if (isLamp(b[x][y][z])) spread(b, level, x, y, z);
            }
        }
        for (int y = 1; y < MAX_HEIGHT - 1; y++) {
            for (int x = 0; x < side; x++) {
                for (int z = 0; z < side; z++) {
                    if (level[x][y][z] >= 6 || !(b[x][y][z] == null || b[x][y][z].equals("air"))
                            || passes(b[x][y - 1][z])) continue;
                    boolean roofed = false;
                    for (int k = y + 1; k < MAX_HEIGHT && !roofed; k++) roofed = !passes(b[x][k][z]);
                    if (!roofed) continue;
                    b[x][y - 1][z] = "sea_lantern";
                    spread(b, level, x, y - 1, z);
                }
            }
        }
    }
}
