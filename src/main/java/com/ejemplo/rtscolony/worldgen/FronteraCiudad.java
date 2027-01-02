package com.ejemplo.rtscolony.worldgen;

import java.util.Random;

/**
 * Plano de las ciudades de Frontera: regiones de 12x12 chunks, calles cada 4 chunks y un edificio por
 * chunk. Función pura de (semilla, chunk), sin clases de Minecraft: el generador y Ruins ven lo mismo.
 */
public final class FronteraCiudad {
    private static final int REGION = 12, BLOCK = 4;
    /** Ninguna ciudad a menos de esto del origen: la colonia necesita sitio para crecer. */
    private static final int MIN_DISTANCE = 320;

    public enum Tipo { NADA, CALLE, CASA, DEPARTAMENTOS, RASCACIELOS, SUPERMERCADO, GASOLINERA, ALMACEN, HOSPITAL, COMISARIA }

    /** ruinas: distrito derrumbado; si no, solo abandonado y comido por la maleza. */
    public record Lote(Tipo tipo, int pisos, long variante, boolean ruinas) {}

    private static final Lote NADA = new Lote(Tipo.NADA, 0, 0, false);

    private FronteraCiudad() {}

    public static Lote lote(FronteraField field, long seed, int cx, int cz) {
        int rx = Math.floorDiv(cx, REGION), rz = Math.floorDiv(cz, REGION);
        Random city = new Random(seed ^ (rx * 0x632BE59BD9B4E019L + rz * 0x9E3779B97F4A7C15L));
        city.nextLong();
        if (city.nextDouble() > 0.4) return NADA;
        boolean downtown = city.nextDouble() < 0.5;
        boolean ruinas = city.nextDouble() < 0.6; // distritos enteros: ningún edificio queda a medias
        int x0 = cx * 16, z0 = cz * 16;
        if (Math.hypot(x0 + 8, z0 + 8) < MIN_DISTANCE) return NADA;

        // Solo en chunks completamente llanos: acantilados, bosques y lagos recortan la ciudad solos.
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                if (field.column(x, z).zone() != FronteraField.Zone.PLAIN) return NADA;
            }
        }
        var zona = FronteraZonas.zona(field, seed, Math.floorDiv(x0 + 8, FronteraZonas.CELL),
                Math.floorDiv(z0 + 8, FronteraZonas.CELL));
        if (zona != null && zona.recurso() != FronteraZonas.Recurso.NINGUNO
                && Math.hypot(x0 + 8 - zona.x(), z0 + 8 - zona.z()) < 32) return NADA; // no tapar yacimientos

        Random r = new Random(seed ^ (cx * 341873128712L + cz * 132897987541L));
        long variante = r.nextLong();
        if (Math.floorMod(cx, BLOCK) == 0 || Math.floorMod(cz, BLOCK) == 0) {
            return new Lote(Tipo.CALLE, 0, variante, ruinas);
        }
        double roll = r.nextDouble();
        if (roll < 0.06) return new Lote(Tipo.GASOLINERA, 1, variante, ruinas);
        if (roll < 0.16) return new Lote(Tipo.SUPERMERCADO, 1, variante, ruinas);
        if (roll < 0.24) return new Lote(Tipo.ALMACEN, 1, variante, ruinas);
        if (roll < 0.27) return new Lote(Tipo.HOSPITAL, 3, variante, ruinas);
        if (roll < 0.30) return new Lote(Tipo.COMISARIA, 2, variante, ruinas);
        if (roll < 0.38) return NADA; // solares vacíos
        if (!downtown) {
            return new Lote(roll < 0.9 ? Tipo.CASA : Tipo.DEPARTAMENTOS, roll < 0.9 ? 1 : 3, variante, ruinas);
        }
        return roll < 0.65 ? new Lote(Tipo.RASCACIELOS, 8 + r.nextInt(9), variante, ruinas)
                : new Lote(Tipo.DEPARTAMENTOS, 3 + r.nextInt(3), variante, ruinas);
    }
}
