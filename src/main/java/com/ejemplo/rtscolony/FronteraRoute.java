package com.ejemplo.rtscolony;

import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Campo de rutas hacia un destino (Dijkstra desde el destino, en celdas de 4x4) que se calcula a medida que
 * se pide. Lo comparten todos los zombis que van al mismo sitio. Sin clases de Minecraft.
 */
final class FronteraRoute {
    static final int CELL = 4;
    private static final int RADIUS = 96; // en celdas
    private static final int[][] DIRS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {-1, 1}, {-1, -1}, {1, -1}};

    interface Cells {
        boolean open(int cx, int cz);
    }

    /** waiting: falta calcular; sealed: no hay camino; si no, (x, z) es el siguiente punto. */
    record Step(double x, double z, boolean sealed, boolean waiting) {}

    private static final Step SEALED = new Step(0, 0, true, false), WAITING = new Step(0, 0, false, true);

    private record Node(int cx, int cz, int cost) {}

    private final int gx, gz;
    private final Cells cells;
    private final PriorityQueue<Node> open = new PriorityQueue<>(java.util.Comparator.comparingInt(Node::cost));
    private final Map<Long, Integer> cost = new HashMap<>();
    private final Map<Long, Long> toward = new HashMap<>(); // celda -> la siguiente camino del destino
    private final java.util.Set<Long> settled = new java.util.HashSet<>();

    FronteraRoute(int x, int z, Cells cells) {
        gx = Math.floorDiv(x, CELL);
        gz = Math.floorDiv(z, CELL);
        this.cells = cells;
        cost.put(key(gx, gz), 0);
        open.add(new Node(gx, gz, 0));
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    /** El destino suele ser un edificio: lo que está pegado a él siempre cuenta como abierto. */
    private boolean free(int cx, int cz) {
        return Math.abs(cx - gx) <= 1 && Math.abs(cz - gz) <= 1 || cells.open(cx, cz);
    }

    /** Siguiente punto desde (x, z). budget[0] limita las celdas que se pueden calcular ahora. */
    Step next(double x, double z, int[] budget) {
        int sx = Math.floorDiv((int) Math.floor(x), CELL), sz = Math.floorDiv((int) Math.floor(z), CELL);
        long start = key(sx, sz);
        boolean inside = !free(sx, sz); // pegado a un borde: basta con llegar a una celda vecina
        while (!settled.contains(start) && !(inside && neighbour(sx, sz) != null)) {
            if (open.isEmpty()) return SEALED;
            if (budget[0]-- <= 0) return WAITING;
            expand();
        }
        Long to = settled.contains(start) ? toward.get(start) : neighbour(sx, sz);
        if (to == null) to = start; // ya está en la celda del destino
        // Mira unas celdas más allá mientras la recta no corte ningún obstáculo.
        for (int i = 0; i < 3; i++) {
            Long after = toward.get((long) to);
            if (after == null || !sight(x, z, after)) break;
            to = after;
        }
        int cx = (int) (to >> 32), cz = (int) to.longValue();
        return new Step(cx * CELL + CELL / 2.0, cz * CELL + CELL / 2.0, false, false);
    }

    private boolean sight(double x, double z, long to) {
        double tx = (int) (to >> 32) * CELL + CELL / 2.0, tz = (int) to * CELL + CELL / 2.0;
        double length = Math.hypot(tx - x, tz - z);
        for (double d = 2; d <= length; d += 2) {
            double px = x + (tx - x) * d / length, pz = z + (tz - z) * d / length;
            // Con un bloque de holgura a cada lado.
            for (int side = -1; side <= 1; side += 2) {
                double ox = -(tz - z) / length * side, oz = (tx - x) / length * side;
                if (!free(Math.floorDiv((int) Math.floor(px + ox), CELL), Math.floorDiv((int) Math.floor(pz + oz), CELL))) {
                    return false;
                }
            }
        }
        return true;
    }

    private Long neighbour(int cx, int cz) {
        Long best = null;
        for (int[] d : DIRS) {
            long id = key(cx + d[0], cz + d[1]);
            if (settled.contains(id) && (best == null || cost.get(id) < cost.get(best))) best = id;
        }
        return best;
    }

    private void expand() {
        Node node = open.poll();
        long from = key(node.cx, node.cz);
        if (node.cost > cost.get(from) || !settled.add(from)) return;
        for (int i = 0; i < DIRS.length; i++) {
            int cx = node.cx + DIRS[i][0], cz = node.cz + DIRS[i][1];
            if (Math.abs(cx - gx) > RADIUS || Math.abs(cz - gz) > RADIUS || !free(cx, cz)) continue;
            // En diagonal no se cuela entre dos esquinas.
            if (i >= 4 && !(free(cx, node.cz) && free(node.cx, cz))) continue;
            // Un poco más caro pegado a un obstáculo, para que no rocen árboles y paredes.
            boolean edge = !free(cx + 1, cz) || !free(cx - 1, cz) || !free(cx, cz + 1) || !free(cx, cz - 1);
            int total = node.cost + (i < 4 ? 10 : 14) + (edge ? 4 : 0);
            long id = key(cx, cz);
            Integer known = cost.get(id);
            if (known != null && known <= total) continue;
            cost.put(id, total);
            toward.put(id, from);
            open.add(new Node(cx, cz, total));
        }
    }
}
