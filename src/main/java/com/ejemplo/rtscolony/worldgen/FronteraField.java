package com.ejemplo.rtscolony.worldgen;

/**
 * El mapa del mundo "Frontera": función pura de (semilla, x, z), sin clases de Minecraft.
 * Regiones irregulares separadas por acantilados, bosque cerrado o lagos, con pasos estrechos.
 * El suelo construible es exactamente plano (GROUND).
 */
public final class FronteraField {
    /** Altura del suelo: el bloque sólido más alto de una llanura es GROUND - 1. */
    public static final int GROUND = 64;

    /** Tamaño medio de una región. */
    private static final double CELL = 420;
    private static final double JITTER = 0.34;
    /** Radio alrededor del origen sin ninguna barrera. */
    private static final double START = 115;

    public enum Zone { PLAIN, WOODS, THICKET, CLIFF, ROCK, WATER, SHORE, DEPOSIT }

    public enum Ore { NONE, IRON, COAL, COPPER, GOLD, DIAMOND }

    private static final int OPEN = 0, CLIFF = 1, FOREST = 2, LAKE = 3;

    /** height: primer bloque de aire (puede ser fraccionario); core: 0..1, hacia el centro de la barrera. */
    public record Column(double height, Zone zone, Ore ore, double core) {}

    private final long seed;

    public FronteraField(long seed) {
        this.seed = seed;
    }

    public Column column(int bx, int bz) {
        // Deformación del espacio: quita las líneas rectas.
        double x = bx + 70 * fbm(11, bx / 190.0, bz / 190.0) + 14 * fbm(12, bx / 41.0, bz / 41.0);
        double z = bz + 70 * fbm(13, bx / 190.0, bz / 190.0) + 14 * fbm(14, bx / 41.0, bz / 41.0);
        double fromOrigin = Math.hypot(bx, bz);

        int cx = (int) Math.floor(x / CELL + 0.5), cz = (int) Math.floor(z / CELL + 0.5);
        double[][] pts = new double[25][];
        int[][] ids = new int[25][];
        int n = 0, own = 0;
        double best = Double.MAX_VALUE;
        for (int i = cx - 2; i <= cx + 2; i++) {
            for (int j = cz - 2; j <= cz + 2; j++) {
                pts[n] = site(i, j);
                ids[n] = new int[] {i, j};
                double d = sq(x - pts[n][0]) + sq(z - pts[n][1]);
                if (d < best) {
                    best = d;
                    own = n;
                }
                n++;
            }
        }

        // Barrera más "profunda" entre las aristas de la región propia.
        double cliff = 0, forest = 0, lake = 0;
        for (int j = 0; j < n; j++) {
            if (j == own) continue;
            double ux = pts[j][0] - pts[own][0], uz = pts[j][1] - pts[own][1];
            double len = Math.hypot(ux, uz);
            double dist = ((sq(x - pts[j][0]) + sq(z - pts[j][1])) - best) / (2 * len);
            if (dist > 60) continue;

            boolean swap = ids[j][0] < ids[own][0] || (ids[j][0] == ids[own][0] && ids[j][1] < ids[own][1]);
            double[] a = swap ? pts[j] : pts[own], b = swap ? pts[own] : pts[j];
            int[] ia = swap ? ids[j] : ids[own], ib = swap ? ids[own] : ids[j];
            long edge = mix(mix(seed, ia[0], ia[1]), ib[0], ib[1]);
            boolean fromStart = (ia[0] == 0 && ia[1] == 0) || (ib[0] == 0 && ib[1] == 0);
            int type = edgeType(unit(edge), fromStart);
            if (type == OPEN) continue;

            double width = (type == CLIFF ? 24 : type == FOREST ? 40 : 27) + 11 * fbm(21, bx / 85.0, bz / 85.0);
            if (dist >= width) continue;

            // Tramo real de la arista sobre la bisectriz: m + t·v, recortado por las demás semillas.
            double mx = (a[0] + b[0]) / 2, mz = (a[1] + b[1]) / 2;
            double l = Math.hypot(b[0] - a[0], b[1] - a[1]);
            double vx = -(b[1] - a[1]) / l, vz = (b[0] - a[0]) / l;
            double lo = -2 * CELL, hi = 2 * CELL;
            for (int k = 0; k < n && lo < hi; k++) {
                if (k == own || k == j) continue;
                double[] c = pts[k];
                double base = sq(mx - c[0]) + sq(mz - c[1]) - sq(mx - a[0]) - sq(mz - a[1]);
                double slope = 2 * (vx * (a[0] - c[0]) + vz * (a[1] - c[1]));
                if (Math.abs(slope) < 1e-9) {
                    if (base < 0) hi = lo;
                } else if (slope > 0) {
                    lo = Math.max(lo, -base / slope);
                } else {
                    hi = Math.min(hi, -base / slope);
                }
            }
            double span = hi - lo;
            double t = (x - mx) * vx + (z - mz) * vz;
            double pass = Double.MAX_VALUE;
            if (span > 0) {
                int passes = span > 250 ? 2 : 1;
                for (int p = 0; p < passes; p++) {
                    double where = (p + 0.3 + 0.4 * unit(mix(edge, 7, p))) / passes;
                    double half = 10 + 8 * unit(mix(edge, 9, p));
                    pass = Math.min(pass, Math.abs(t - (lo + span * where)) - half);
                }
            }
            pass += 5 * fbm(22, bx / 23.0, bz / 23.0);
            if (pass <= 0) continue;

            // depth: bloques hacia dentro de la barrera, contando tanto el borde como la boca del paso.
            double depth = Math.min(width - dist, pass);
            if (type == CLIFF) cliff = Math.max(cliff, depth);
            else if (type == FOREST) forest = Math.max(forest, depth);
            else lake = Math.max(lake, depth);
        }

        double open = smooth((fromOrigin - START) / 30);
        cliff *= open;
        forest *= open;
        lake *= open;
        // Borde dentado, solo donde ya hay barrera.
        if (cliff > 0) cliff = Math.max(0, cliff + 4.5 * fbm(23, bx / 13.0, bz / 13.0));

        if (cliff > 1) {
            // Pared desde el primer bloque: nada de rampas por las que suba la horda.
            double h = GROUND + Math.min(1, 0.6 + (cliff - 1) / 4) * (10 + 3 * fbm(24, bx / 37.0, bz / 37.0));
            if (cliff > 13) h += Math.min(1, 0.6 + (cliff - 13) / 4) * (9 + 7 * fbm(25, bx / 53.0, bz / 53.0));
            return new Column(h, Zone.CLIFF, Ore.NONE, Math.min(1, cliff / 20));
        }

        // Comarca inicial: bosque, cantera, laguna y dos yacimientos siempre a mano.
        Column start = startFeature(bx, bz, fromOrigin);
        if (start != null) return start;

        if (lake > 0) {
            double h = GROUND - Math.min(7, 2 + lake / 3);
            return new Column(h, Zone.WATER, Ore.NONE, Math.min(1, lake / 18));
        }
        if (forest > 0) {
            Zone zone = forest > 5 ? Zone.THICKET : Zone.WOODS;
            return new Column(GROUND, zone, Ore.NONE, Math.min(1, forest / 20));
        }

        Ore ore = deposit(x, z, fromOrigin);
        if (ore != Ore.NONE) return new Column(GROUND, Zone.DEPOSIT, ore, 1);
        // Talud rocoso al pie de los acantilados.
        if (cliff > 0 && fbm(31, bx / 17.0, bz / 17.0) > -0.05) return new Column(GROUND, Zone.ROCK, Ore.NONE, 0);

        if (fromOrigin > START + 40) {
            double mound = fbm(32, bx / 58.0, bz / 58.0);
            if (mound > 0.64) {
                double h = GROUND + 6 + 30 * (mound - 0.64);
                return new Column(h, Zone.CLIFF, Ore.NONE, 0.3);
            }
            double pond = fbm(33, bx / 72.0, bz / 72.0);
            if (pond < -0.66) return new Column(GROUND - 2 - Math.min(3, (-0.66 - pond) * 30), Zone.WATER, Ore.NONE, 0.3);
            if (pond < -0.62) return new Column(GROUND, Zone.SHORE, Ore.NONE, 0);
            if (fbm(34, bx / 46.0, bz / 46.0) > 0.62) return new Column(GROUND, Zone.ROCK, Ore.NONE, 0);
            double grove = fbm(35, bx / 105.0, bz / 105.0);
            if (grove > 0.28) return new Column(GROUND, Zone.WOODS, Ore.NONE, Math.min(1, (grove - 0.28) * 4));
        }
        return new Column(GROUND, Zone.PLAIN, Ore.NONE, 0);
    }

    private Column startFeature(int bx, int bz, double fromOrigin) {
        if (fromOrigin > START + 20) return null;
        double base = unit(mix(seed, 101, 1)) * Math.PI * 2;
        double wobble = 9 * fbm(41, bx / 19.0, bz / 19.0);
        // bosque
        if (blob(bx, bz, base, 72) < 32 + wobble) return new Column(GROUND, Zone.WOODS, Ore.NONE, 0.8);
        if (blob(bx, bz, base + 1.35, 82) < 20 + wobble) return new Column(GROUND, Zone.ROCK, Ore.NONE, 1);
        double water = blob(bx, bz, base + 2.6, 88) - wobble;
        if (water < 15) return new Column(GROUND - 2 - Math.min(3, (15 - water) / 2), Zone.WATER, Ore.NONE, 0.5);
        if (water < 18) return new Column(GROUND, Zone.SHORE, Ore.NONE, 0);
        if (blob(bx, bz, base + 3.9, 80) < 7) return new Column(GROUND, Zone.DEPOSIT, Ore.IRON, 1);
        if (blob(bx, bz, base + 5.0, 86) < 6) return new Column(GROUND, Zone.DEPOSIT, Ore.COAL, 1);
        return null;
    }

    private static double blob(int bx, int bz, double angle, double r) {
        return Math.hypot(bx - Math.cos(angle) * r, bz - Math.sin(angle) * r);
    }

    /** Un yacimiento posible por casilla de 360; cuanto más lejos, mejores minerales. */
    private Ore deposit(double x, double z, double fromOrigin) {
        if (fromOrigin < START + 30) return Ore.NONE;
        int gx = (int) Math.floor(x / 360), gz = (int) Math.floor(z / 360);
        long h = mix(seed ^ 0x5EEDL, gx, gz);
        if (unit(h) > 0.30) return Ore.NONE;
        double px = (gx + 0.2 + 0.6 * unit(mix(h, 1, 0))) * 360, pz = (gz + 0.2 + 0.6 * unit(mix(h, 2, 0))) * 360;
        if (Math.hypot(x - px, z - pz) > 4 + 3 * unit(mix(h, 3, 0))) return Ore.NONE;
        double pick = unit(mix(h, 4, 0));
        if (fromOrigin > 900 && pick > 0.85) return Ore.DIAMOND;
        if (fromOrigin > 500 && pick > 0.68) return Ore.GOLD;
        return pick < 0.35 ? Ore.IRON : pick < 0.6 ? Ore.COAL : Ore.COPPER;
    }

    private static int edgeType(double r, boolean fromStart) {
        if (fromStart) return r < 0.50 ? CLIFF : r < 0.88 ? FOREST : LAKE;
        return r < 0.36 ? CLIFF : r < 0.70 ? FOREST : r < 0.82 ? LAKE : OPEN;
    }

    private double[] site(int i, int j) {
        if (i == 0 && j == 0) return new double[] {0, 0};
        long h = mix(seed, i, j);
        return new double[] {
                (i + (unit(mix(h, 1, 0)) - 0.5) * 2 * JITTER) * CELL,
                (j + (unit(mix(h, 2, 0)) - 0.5) * 2 * JITTER) * CELL};
    }

    private static double sq(double v) {
        return v * v;
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static long mix(long a, long b, long c) {
        long h = a * 0x9E3779B97F4A7C15L + b;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L + c;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private static double unit(long h) {
        return (mix(h, 0x51, 0x7) >>> 11) * 0x1.0p-53;
    }

    private double lattice(int salt, int x, int z) {
        return unit(mix(seed + salt * 0x632BE59BD9B4E019L, x, z)) * 2 - 1;
    }

    private double noise(int salt, double x, double z) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = smooth(x - ix), fz = smooth(z - iz);
        double a = lattice(salt, ix, iz), b = lattice(salt, ix + 1, iz);
        double c = lattice(salt, ix, iz + 1), d = lattice(salt, ix + 1, iz + 1);
        double top = a + (b - a) * fx, bottom = c + (d - c) * fx;
        return top + (bottom - top) * fz;
    }

    /** Dos octavas, aprox. en [-1, 1]. */
    private double fbm(int salt, double x, double z) {
        return (noise(salt, x, z) + 0.5 * noise(salt + 1000, x * 2.1, z * 2.1)) / 1.25;
    }
}
