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

        // Solo dentro de las zonas infestadas: más apretados hacia el centro y el doble sobre un yacimiento.
        int cx = x0 + 8, cz = z0 + 8, cell = FronteraZonas.CELL;
        var zona = FronteraZonas.zona(field, seed, Math.floorDiv(cx, cell), Math.floorDiv(cz, cell));
        if (zona == null) return out;
        double d = Math.hypot(cx - zona.x(), cz - zona.z());
        if (d > zona.radius() + 8) return out;
        double rate = (3 + 5 * danger) * (1 - 0.5 * Math.min(1, d / zona.radius())) * density;
        if (zona.recurso() != FronteraZonas.Recurso.NINGUNO) rate *= 2;
        scatter(out, field, r, cx, cz, 8, (int) (rate + r.nextDouble()), danger);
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
