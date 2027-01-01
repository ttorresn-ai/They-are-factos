package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Ruta de patrulla pura (T35): puntos de control en ida y vuelta. El origen es el primer punto;
 * el recorrido empieza yendo al primer destino y, al llegar al final, vuelve por los mismos puntos.
 * Sin clases de Minecraft para probarla con JUnit y persistirla con coordenadas simples.
 */
public final class RutaPatrulla {
    public static final int MAX_PUNTOS = 16;

    public record Punto(double x, double y, double z) {}

    private final List<Punto> puntos;
    private final int indice;
    private final int sentido; // +1 hacia adelante, -1 de vuelta

    private RutaPatrulla(List<Punto> puntos, int indice, int sentido) {
        this.puntos = puntos;
        this.indice = indice;
        this.sentido = sentido;
    }

    public static boolean mismoLugar(Punto a, Punto b) {
        if (a == null || b == null) return false;
        double dx = a.x() - b.x(), dy = a.y() - b.y(), dz = a.z() - b.z();
        return dx * dx + dy * dy + dz * dz < 1.0E-6;
    }

    /** Crea una ruta desde el origen pasando por los destinos, sin duplicados consecutivos. */
    public static RutaPatrulla crear(Punto origen, List<Punto> destinos) {
        Punto inicio = origen == null ? new Punto(0, 0, 0) : origen;
        List<Punto> pts = new ArrayList<>();
        pts.add(inicio);
        if (destinos != null) {
            for (Punto p : destinos) {
                if (p == null || pts.size() >= MAX_PUNTOS) continue;
                if (!mismoLugar(pts.get(pts.size() - 1), p)) pts.add(p);
            }
        }
        List<Punto> copia = Collections.unmodifiableList(pts);
        if (copia.size() <= 1) return new RutaPatrulla(copia, 0, 1);
        return new RutaPatrulla(copia, 1, 1);
    }

    public static RutaPatrulla crear(Punto origen, Punto... destinos) {
        if (destinos == null) return crear(origen, List.of());
        List<Punto> clean = new ArrayList<>();
        for (Punto p : destinos) if (p != null) clean.add(p);
        return crear(origen, clean);
    }

    /** Carga tolerante: ignora nulos, limita el tamaño y ajusta índice y sentido. */
    public static RutaPatrulla desdeGuardado(List<Punto> puntos, int indice, int sentido) {
        if (puntos == null || puntos.isEmpty()) return null;
        List<Punto> pts = new ArrayList<>();
        for (Punto p : puntos) {
            if (p == null) continue;
            if (!pts.isEmpty() && mismoLugar(pts.get(pts.size() - 1), p)) continue;
            pts.add(p);
            if (pts.size() >= MAX_PUNTOS) break;
        }
        if (pts.isEmpty()) return null;
        List<Punto> copia = Collections.unmodifiableList(pts);
        if (copia.size() <= 1) return new RutaPatrulla(copia, 0, 1);
        int idx = Math.max(0, Math.min(copia.size() - 1, indice));
        int dir = sentido >= 0 ? 1 : -1;
        return new RutaPatrulla(copia, idx, dir);
    }

    public List<Punto> puntos() {
        return puntos;
    }

    public int indice() {
        return indice;
    }

    public int sentido() {
        return sentido;
    }

    public Punto origen() {
        return puntos.get(0);
    }

    public Punto actual() {
        return puntos.get(indice);
    }

    /**
     * Avanza un punto de control en ida y vuelta. Con un solo punto no hay recorrido.
     * Devuelve la nueva ruta (inmutable) lista para asignar.
     */
    public RutaPatrulla avanzar() {
        if (puntos.size() <= 1) return this;
        int next = indice + sentido;
        int dir = sentido;
        if (next >= puntos.size()) {
            dir = -1;
            next = indice - 1;
        } else if (next < 0) {
            dir = 1;
            next = indice + 1;
        }
        return new RutaPatrulla(puntos, next, dir);
    }

    /** Añade un punto de control al final si no es nulo, repetido ni supera el máximo. */
    public RutaPatrulla conPunto(Punto p) {
        if (p == null || puntos.size() >= MAX_PUNTOS) return this;
        if (mismoLugar(puntos.get(puntos.size() - 1), p)) return this;
        List<Punto> pts = new ArrayList<>(puntos);
        pts.add(p);
        List<Punto> copia = Collections.unmodifiableList(pts);
        if (puntos.size() == 1 && mismoLugar(puntos.get(0), p)) return this;
        if (puntos.size() == 1) return new RutaPatrulla(copia, 1, 1);
        return new RutaPatrulla(copia, indice, sentido);
    }
}
