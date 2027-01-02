package com.ejemplo.rtscolony.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zonas infestadas: los zombis viven agrupados aquí y fuera de ellas no hay ninguno. Algunas guardan en el
 * centro un yacimiento raro. Función pura de (semilla, casilla), sin clases de Minecraft.
 */
public final class FronteraZonas {
    /** Lado de la casilla: como mucho una zona en cada una. */
    public static final int CELL = 192;
    /** Ninguna zona con el centro más cerca del origen. */
    private static final int MIN_DISTANCE = 220;
    private static final int RESOURCE_DISTANCE = 350, URANIUM_DISTANCE = 800;
    /** Radio del yacimiento, en bloques. */
    public static final int DEPOSIT_RADIUS = 3;

    public enum Recurso { NINGUNO, PETROLEO, AZUFRE, URANIO, CHATARRA }

    public record Zona(int x, int z, int radius, Recurso recurso) {}

    private record Key(long seed, int gx, int gz) {}

    private static final Zona NONE = new Zona(0, 0, 0, Recurso.NINGUNO);
    private static final Map<Key, Zona> CACHE = new ConcurrentHashMap<>();

    private FronteraZonas() {}

    /** La zona de esa casilla, o null. */
    public static Zona zona(FronteraField field, long seed, int gx, int gz) {
        Key key = new Key(seed, gx, gz);
        Zona zona = CACHE.get(key);
        if (zona == null) {
            if (CACHE.size() > 20000) CACHE.clear();
            zona = build(field, seed, gx, gz);
            CACHE.put(key, zona);
        }
        return zona == NONE ? null : zona;
    }

    private static Zona build(FronteraField field, long seed, int gx, int gz) {
        Random r = new Random(seed ^ (gx * 0x9E3779B97F4A7C15L + gz * 0xC2B2AE3D27D4EB4FL));
        r.nextLong();
        if (r.nextDouble() > 0.6) return NONE;
        for (int tries = 0; tries < 10; tries++) {
            // El margen deja la zona entera dentro de su casilla.
            int x = gx * CELL + 48 + r.nextInt(CELL - 96), z = gz * CELL + 48 + r.nextInt(CELL - 96);
            double far = Math.hypot(x, z);
            if (far < MIN_DISTANCE) continue;
            var zone = field.column(x, z).zone();
            if (zone != FronteraField.Zone.PLAIN && zone != FronteraField.Zone.ROCK) continue;
            Recurso recurso = Recurso.NINGUNO;
            if (far > RESOURCE_DISTANCE && r.nextDouble() < 0.4) {
                Recurso[] all = {Recurso.PETROLEO, Recurso.AZUFRE, Recurso.CHATARRA, Recurso.URANIO};
                recurso = all[r.nextInt(far > URANIUM_DISTANCE ? 4 : 3)];
            }
            int radius = recurso == Recurso.NINGUNO ? 28 + r.nextInt(17) : 48;
            return new Zona(x, z, radius, recurso);
        }
        return NONE;
    }

    /** Yacimiento raro en esa columna, o NINGUNO. */
    public static Recurso deposit(FronteraField field, long seed, int x, int z) {
        Zona zona = zona(field, seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
        if (zona == null || zona.recurso() == Recurso.NINGUNO
                || Math.hypot(x - zona.x(), z - zona.z()) > DEPOSIT_RADIUS) return Recurso.NINGUNO;
        var zone = field.column(x, z).zone();
        return zone == FronteraField.Zone.PLAIN || zone == FronteraField.Zone.ROCK ? zona.recurso() : Recurso.NINGUNO;
    }

    /** Zonas con recurso a `cells` casillas o menos de (x, z). */
    public static List<Zona> resourcesAround(FronteraField field, long seed, int x, int z, int cells) {
        List<Zona> out = new ArrayList<>();
        int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
        for (int gx = cx - cells; gx <= cx + cells; gx++) {
            for (int gz = cz - cells; gz <= cz + cells; gz++) {
                Zona zona = zona(field, seed, gx, gz);
                if (zona != null && zona.recurso() != Recurso.NINGUNO) out.add(zona);
            }
        }
        return out;
    }
}
