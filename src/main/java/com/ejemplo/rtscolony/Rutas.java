package com.ejemplo.rtscolony;

import java.util.List;

/** Ruta que se dibuja para las unidades elegidas. Sin clases de Minecraft para probarla con JUnit. */
public final class Rutas {
    private Rutas() {}

    public static final int MOVER = 0, ATACAR = 1, PATRULLAR = 2;
    public static final int MAX_PASOS = 24;

    /** {@code nodo}: punto intermedio del camino, no un destino ordenado. */
    public record Paso(double x, double y, double z, int tipo, boolean nodo) {}

    /** Índice del primer paso aún por recorrer: la posición llega con hasta un segundo de retraso. */
    public static int primero(double x, double z, List<Paso> pasos) {
        int i = 0;
        while (i + 1 < pasos.size() && pasos.get(i).nodo()) {
            Paso a = pasos.get(i), b = pasos.get(i + 1);
            if (Math.hypot(b.x() - x, b.z() - z) >= Math.hypot(b.x() - a.x(), b.z() - a.z())) break;
            i++;
        }
        return i;
    }
}
