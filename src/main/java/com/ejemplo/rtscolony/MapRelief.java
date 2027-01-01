package com.ejemplo.rtscolony;

/**
 * Reglas puras del relieve del mapa cenital (T22): luz del noroeste, curvas de nivel y color
 * con sombreado. Sin clases de Minecraft para poder probarlo con JUnit; mismas fórmulas que
 * usaba MapView para no cambiar la estética.
 */
public final class MapRelief {
    /** Nivel del mar y bloques entre curvas de nivel. */
    public static final int SEA = 63, CONTOUR = 8;
    public static final int UNKNOWN = 0xFF181818;

    private MapRelief() {}

    /** Distancia en bloques al vecino con el que se compara el relieve. */
    public static int blockStep(double blocksPerPixel) {
        return Math.max(1, (int) Math.round(blocksPerPixel));
    }

    /** Convierte el color de mapa (ARGB con rojo y azul intercambiados) al formato ABGR del buffer. */
    public static int abgr(int mapColor) {
        return 0xFF000000 | (mapColor & 0xFF) << 16 | mapColor & 0xFF00 | mapColor >> 16 & 0xFF;
    }

    /** Luz multiplicadora: pendiente noroeste, altura sobre el mar y línea de curva de nivel. */
    public static double light(int h, int before, int west, int north, int step) {
        double slope = (h - before) / (double) step;
        double light = 1 + Math.max(-0.4, Math.min(0.35, slope * 0.25))
                + Math.max(-0.2, Math.min(0.3, (h - SEA) * 0.006));
        int level = Math.floorDiv(h, CONTOUR);
        if (level > Math.floorDiv(west, CONTOUR) || level > Math.floorDiv(north, CONTOUR)) {
            light *= 0.7;
        }
        return light;
    }

    /** Aplica la luz a los canales de color (sin tocar el alfa, que queda opaco). */
    public static int shade(int color, double light) {
        int out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            out |= Math.min(255, (int) ((color >> shift & 0xFF) * light)) << shift;
        }
        return out;
    }

    /** Color final de un píxel del mapa con su relieve. */
    public static int pixelColor(int tileColor, int h, int before, int west, int north, int step) {
        return shade(tileColor, light(h, before, west, north, step));
    }
}
