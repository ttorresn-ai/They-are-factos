package com.ejemplo.rtscolony;

import java.util.Arrays;

/**
 * Índice espacial reutilizable de puntos (x, z) para consultas de vecino más cercano sin recorrer
 * toda la lista. Lógica pura (sin Minecraft) para poder probarla con JUnit.
 */
final class DotsIndex {
    private final double cell;
    private double[] xs, zs;
    private int[] next;
    private int size;
    private long[] keys;
    private int[] heads;
    private int used;

    DotsIndex(double cell) {
        this(cell, 64);
    }

    DotsIndex(double cell, int capacity) {
        if (!(cell > 0)) throw new IllegalArgumentException("cell must be > 0");
        this.cell = cell;
        int cap = Math.max(16, capacity);
        this.xs = new double[cap];
        this.zs = new double[cap];
        this.next = new int[cap];
        int table = 32;
        while (table < cap * 2) table <<= 1;
        this.keys = new long[table];
        this.heads = new int[table];
        Arrays.fill(heads, -1);
    }

    int size() {
        return size;
    }

    /** Vacía el índice conservando la memoria reservada para el siguiente tick. */
    void clear() {
        size = 0;
        used = 0;
        Arrays.fill(heads, -1);
    }

    /** Añade un punto y devuelve su índice (orden de inserción). */
    int add(double x, double z) {
        int idx = size++;
        if (idx == xs.length) {
            int len = xs.length * 2;
            xs = Arrays.copyOf(xs, len);
            zs = Arrays.copyOf(zs, len);
            next = Arrays.copyOf(next, len);
        }
        xs[idx] = x;
        zs[idx] = z;
        long key = pack(cellX(x), cellZ(z));
        int slot = find(key);
        if (slot < 0) {
            if ((used + 1) * 2 >= heads.length) {
                rehash();
                slot = find(key);
            }
            slot = ~slot;
            keys[slot] = key;
            heads[slot] = idx;
            next[idx] = -1;
            used++;
        } else {
            next[idx] = heads[slot];
            heads[slot] = idx;
        }
        return idx;
    }

    /**
     * Índice del punto más cercano estrictamente a menos de {@code maxRange}, o -1.
     * Escribe {dx, dz, distancia²} en {@code out} si no es null. En empate gana el índice menor,
     * igual que recorrer la lista original en orden.
     */
    int nearest(double x, double z, double maxRange, double[] out) {
        if (size == 0) return -1;
        double maxSq = maxRange * maxRange;
        if (maxSq <= 0) return -1;
        double best = maxSq;
        int bestIndex = -1;
        int cx = cellX(x), cz = cellZ(z);
        int r = (int) Math.ceil(Math.abs(maxRange) / cell);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int bucket = find(pack(cx + dx, cz + dz));
                if (bucket < 0) continue;
                for (int i = heads[bucket]; i >= 0; i = next[i]) {
                    double ddx = xs[i] - x, ddz = zs[i] - z;
                    double dist = ddx * ddx + ddz * ddz;
                    if (dist >= maxSq) continue;
                    if (dist < best || (dist == best && i < bestIndex)) {
                        best = dist;
                        bestIndex = i;
                        if (out != null) {
                            out[0] = ddx;
                            out[1] = ddz;
                            if (out.length > 2) out[2] = dist;
                        }
                    }
                }
            }
        }
        return bestIndex;
    }

    private int cellX(double x) {
        return (int) Math.floor(x / cell);
    }

    private int cellZ(double z) {
        return (int) Math.floor(z / cell);
    }

    private static long pack(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xffffffffL);
    }

    private static int mix(long z) {
        z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
        z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return (int) (z ^ (z >>> 33));
    }

    /** Posición de la celda o complemento (~pos) del hueco donde insertarla. */
    private int find(long key) {
        int mask = heads.length - 1;
        int pos = mix(key) & mask;
        while (heads[pos] != -1) {
            if (keys[pos] == key) return pos;
            pos = (pos + 1) & mask;
        }
        return ~pos;
    }

    private void rehash() {
        int len = heads.length * 2;
        long[] oldKeys = keys;
        int[] oldHeads = heads;
        keys = new long[len];
        heads = new int[len];
        Arrays.fill(heads, -1);
        int mask = len - 1;
        for (int i = 0; i < oldHeads.length; i++) {
            if (oldHeads[i] == -1) continue;
            long key = oldKeys[i];
            int pos = mix(key) & mask;
            while (heads[pos] != -1) pos = (pos + 1) & mask;
            keys[pos] = key;
            heads[pos] = oldHeads[i];
        }
    }
}
