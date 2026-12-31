package com.ejemplo.rtscolony.sbw;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** A* sobre una cuadrícula de 2x2 bloques. Sin dependencias de Minecraft para poder probarlo aparte. */
final class RoutePlanner {
    static final int CELL = 2;
    private static final int MAX_NODES = 2500;
    private static final int[][] DIRS = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    /** Altura del suelo en (x, z) buscando cerca de from, o NaN si ahí no se puede circular. */
    interface Ground {
        double floor(double x, double z, double from);
    }

    private static final class Node {
        final int cx, cz, dir;
        final double y, cost, rank;
        final Node parent;

        Node(int cx, int cz, double y, int dir, double cost, double rank, Node parent) {
            this.cx = cx;
            this.cz = cz;
            this.y = y;
            this.dir = dir;
            this.cost = cost;
            this.rank = rank;
            this.parent = parent;
        }
    }

    private RoutePlanner() {}

    static long key(double x, double z) {
        return pack(cell(x), cell(z));
    }

    private static int cell(double v) {
        return (int) Math.floor(v / CELL);
    }

    private static long pack(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    private static double middle(int c) {
        return c * CELL + CELL / 2.0;
    }

    /** Suelo en el centro si cabe todo el ancho del vehículo; NaN si no. */
    private static double fits(Ground ground, double x, double z, double from, double half, double step) {
        double center = ground.floor(x, z, from);
        if (Double.isNaN(center) || center - from > step || from - center > 3.5) return Double.NaN;
        int n = Math.max(1, (int) Math.ceil(half / 1.5));
        for (int i = -n; i <= n; i++) {
            for (int k = -n; k <= n; k++) {
                if (i == 0 && k == 0) continue;
                double y = ground.floor(x + half * i / n, z + half * k / n, center);
                if (Double.isNaN(y) || y - center > step || center - y > 3.5) return Double.NaN;
            }
        }
        return center;
    }

    /** ¿Se puede ir en línea recta? Los primeros bloques no se miran: el vehículo ya está ahí. */
    static boolean clear(Ground ground, double x, double z, double y, double tx, double tz, double half, double step) {
        double length = Math.hypot(tx - x, tz - z);
        double floor = y;
        for (double d = Math.min(1.5, length); d <= length; d += 1.5) {
            double px = x + (tx - x) * d / length, pz = z + (tz - z) * d / length;
            double next = d <= half ? ground.floor(px, pz, floor) : fits(ground, px, pz, floor, half, step);
            if (Double.isNaN(next)) return false;
            floor = next;
        }
        return true;
    }

    /**
     * Puntos {x, z} hasta el destino. Si no llega, devuelve el tramo hasta lo más cerca que se pudo;
     * vacío si no hay forma de acercarse. heading es la dirección actual (radianes, atan2(z, x)).
     */
    static List<double[]> plan(Ground ground, double x, double y, double z, double tx, double tz, double half,
                               double step, double heading, Set<Long> avoid) {
        List<double[]> path = new ArrayList<>();
        if (avoid.isEmpty() && Math.hypot(tx - x, tz - z) < 64 && clear(ground, x, z, y, tx, tz, half, step)) {
            path.add(new double[] {tx, tz});
            return path;
        }
        int gx = cell(tx), gz = cell(tz);
        int facing = Math.floorMod((int) Math.round(heading / (Math.PI / 4)), 8);
        PriorityQueue<Node> open = new PriorityQueue<>(java.util.Comparator.comparingDouble(n -> n.rank));
        Map<Long, Double> best = new HashMap<>();
        Node start = new Node(cell(x), cell(z), y, facing, 0, 0, null);
        open.add(start);
        best.put(pack(start.cx, start.cz), 0.0);
        Node closest = start;
        double closestLeft = octile(gx - start.cx, gz - start.cz);
        int expanded = 0;
        while (!open.isEmpty() && expanded++ < MAX_NODES) {
            Node node = open.poll();
            if (node.cost > best.get(pack(node.cx, node.cz))) continue;
            double left = octile(gx - node.cx, gz - node.cz);
            if (left < closestLeft) {
                closest = node;
                closestLeft = left;
            }
            if (left < 1) break;
            for (int d = 0; d < 8; d++) {
                int cx = node.cx + DIRS[d][0], cz = node.cz + DIRS[d][1];
                int turn = Math.min(Math.floorMod(d - node.dir, 8), Math.floorMod(node.dir - d, 8));
                double cost = node.cost + (d % 2 == 0 ? 1 : 1.414) + turn * turn * 0.15
                        + (avoid.contains(pack(cx, cz)) ? 25 : 0);
                long id = pack(cx, cz);
                Double known = best.get(id);
                if (known != null && known <= cost) continue;
                double floor = fits(ground, middle(cx), middle(cz), node.y, half, step);
                if (Double.isNaN(floor)) continue;
                best.put(id, cost);
                open.add(new Node(cx, cz, floor, d, cost, cost + octile(gx - cx, gz - cz) * 1.05, node));
            }
        }
        if (closest == start) return path;
        List<Node> nodes = new ArrayList<>();
        for (Node n = closest; n != null; n = n.parent) nodes.add(0, n);
        // Quita los puntos intermedios a los que se puede ir en línea recta.
        int from = 0;
        double px = x, pz = z, py = y;
        while (from < nodes.size() - 1) {
            int to = from + 1;
            for (int i = Math.min(nodes.size() - 1, from + 16); i > from + 1; i--) {
                Node n = nodes.get(i);
                if (!crosses(nodes, from, i, avoid)
                        && clear(ground, px, pz, py, middle(n.cx), middle(n.cz), half, step)) {
                    to = i;
                    break;
                }
            }
            Node n = nodes.get(to);
            px = middle(n.cx);
            pz = middle(n.cz);
            py = n.y;
            path.add(new double[] {px, pz});
            from = to;
        }
        return path;
    }

    /** Un atajo no puede pasar por una zona donde ya se atascó. */
    private static boolean crosses(List<Node> nodes, int from, int to, Set<Long> avoid) {
        if (avoid.isEmpty()) return false;
        Node a = nodes.get(from), b = nodes.get(to);
        for (int i = 0; i <= 16; i++) {
            double x = middle(a.cx) + (middle(b.cx) - middle(a.cx)) * i / 16.0;
            double z = middle(a.cz) + (middle(b.cz) - middle(a.cz)) * i / 16.0;
            if (avoid.contains(key(x, z))) return true;
        }
        return false;
    }

    private static double octile(int dx, int dz) {
        int a = Math.abs(dx), b = Math.abs(dz);
        return Math.max(a, b) + 0.414 * Math.min(a, b);
    }
}
