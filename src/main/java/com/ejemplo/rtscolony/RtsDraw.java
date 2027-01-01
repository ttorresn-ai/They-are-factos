package com.ejemplo.rtscolony;

/**
 * Matemática pura de dibujo de la vista RTS (T22): proyección a pantalla, posición en el mapa,
 * tamaño de marcadores y textos de reloj/radar. Sin clases de Minecraft para probarla con JUnit.
 */
public final class RtsDraw {
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};

    private RtsDraw() {}

    /**
     * Proyecta un punto del mundo a coordenadas de interfaz con la base de cámara dada.
     * Devuelve false si el punto queda detrás de la cámara. Escribe en out[0], out[1].
     */
    public static boolean project(double wx, double wy, double wz,
                                  double camX, double camY, double camZ,
                                  double lookX, double lookY, double lookZ,
                                  double sideX, double sideY, double sideZ,
                                  double upX, double upY, double upZ,
                                  double tan, double width, double height, int[] out) {
        double rx = wx - camX, ry = wy - camY, rz = wz - camZ;
        double depth = rx * lookX + ry * lookY + rz * lookZ;
        if (depth <= 0) return false;
        double nx = (rx * sideX + ry * sideY + rz * sideZ) / (depth * tan * width / height);
        double ny = (rx * upX + ry * upY + rz * upZ) / (depth * tan);
        out[0] = (int) ((nx + 1) / 2 * width);
        out[1] = (int) ((1 - ny) / 2 * height);
        return true;
    }

    public static int mapScreenX(double worldX, double mapX, double mapScale, int width) {
        return (int) Math.round(width / 2.0 + (worldX - mapX) * mapScale);
    }

    public static int mapScreenY(double worldZ, double mapZ, double mapScale, int height) {
        return (int) Math.round(height / 2.0 + (worldZ - mapZ) * mapScale);
    }

    /** Medio lado en pantalla de un recuadro de tantos bloques. */
    public static int markerHalf(double blocks, double perBlock) {
        return (int) Math.max(3 + blocks, Math.round(blocks * perBlock / 2));
    }

    /** Reloj mm:ss sin String.format (mismo resultado que %02d para segundos no negativos). */
    public static String clock(int seconds) {
        int minutes = seconds / 60, rest = seconds % 60;
        return minutes + ":" + (rest < 10 ? "0" : "") + rest;
    }

    /** Índice 0..7 de la rosa de los vientos: N, NE, E, SE, S, SO, O, NO. */
    public static int radarDirectionIndex(double dx, double dz) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8);
    }

    public static String radarDirection(double dx, double dz) {
        return POINTS[radarDirectionIndex(dx, dz)];
    }
}
