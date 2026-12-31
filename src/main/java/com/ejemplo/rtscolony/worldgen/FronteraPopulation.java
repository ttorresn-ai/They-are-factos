package com.ejemplo.rtscolony.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Cuántos zombis duermen en cada chunk y dónde. Función pura de (semilla, chunk), sin clases de Minecraft. */
public final class FronteraPopulation {
    /** Radio sin zombis alrededor del origen. */
    public static final int SAFE = 90;
    /** Distancia a la que el peligro llega al máximo. */
    private static final int FAR = 1400;

    public record Spot(int x, int z, float danger) {}

    private FronteraPopulation() {}

    public static float danger(int x, int z) {
        return (float) Math.max(0, Math.min(1, (Math.hypot(x, z) - SAFE) / (FAR - SAFE)));
    }

    public static List<Spot> plan(FronteraField field, long seed, int chunkX, int chunkZ, double density) {
        List<Spot> out = new ArrayList<>();
        int x0 = chunkX * 16, z0 = chunkZ * 16;
        if (Math.hypot(x0 + 8, z0 + 8) < SAFE + 12) return out;
        Random r = new Random(seed ^ (chunkX * 341873128712L + chunkZ * 132897987541L));
        float danger = danger(x0 + 8, z0 + 8);

        // Densidad según lo que hay en el chunk: solo en terreno abierto, nunca en los bosques.
        double rate = 0;
        for (int[] s : new int[][] {{3, 3}, {12, 3}, {8, 8}, {3, 12}, {12, 12}}) {
            rate += switch (field.column(x0 + s[0], z0 + s[1]).zone()) {
                case PLAIN, ROCK, DEPOSIT, SHORE -> 0.55;
                default -> 0;
            };
        }
        rate = rate / 5 * (1.5 + 3 * danger) * density;
        scatter(out, field, r, x0 + 8, z0 + 8, 8, (int) (rate + r.nextDouble()), danger);

        // Nidos: grupos grandes dormidos, solo lejos del inicio.
        if (Math.hypot(x0, z0) > 200 && r.nextDouble() < 0.012 + 0.02 * danger) {
            int size = (int) Math.round((6 + r.nextInt(6) + 10 * danger) * density);
            scatter(out, field, r, x0 + 8, z0 + 8, 6, size, danger);
        }
        return out;
    }

    private static void scatter(List<Spot> out, FronteraField field, Random r, int cx, int cz, int radius, int count,
                                float danger) {
        for (int tries = 0; count > 0 && tries < count * 4 + 8; tries++) {
            int x = cx - radius + r.nextInt(radius * 2), z = cz - radius + r.nextInt(radius * 2);
            var zone = field.column(x, z).zone();
            if (zone == FronteraField.Zone.CLIFF || zone == FronteraField.Zone.WATER
                    || zone == FronteraField.Zone.THICKET || zone == FronteraField.Zone.WOODS) continue;
            out.add(new Spot(x, z, danger));
            count--;
        }
    }
}
