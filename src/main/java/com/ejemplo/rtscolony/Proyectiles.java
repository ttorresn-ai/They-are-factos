package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Impactos con retraso: el daño llega cuando el proyectil cae, no al disparar. */
public final class Proyectiles {
    private record Impacto(int tick, Runnable accion) {}

    private static final List<Impacto> PENDIENTES = new ArrayList<>();
    private static int ahora;

    private Proyectiles() {}

    public static void lanzar(int vuelo, Runnable accion) {
        PENDIENTES.add(new Impacto(ahora + Math.max(1, vuelo), accion));
    }

    static void tick(ServerTickEvent.Post e) {
        ahora++;
        if (PENDIENTES.isEmpty()) return;
        List<Impacto> listos = PENDIENTES.stream().filter(i -> i.tick() <= ahora).toList();
        PENDIENTES.removeAll(listos);
        listos.forEach(i -> i.accion().run());
    }

    static void limpiar() {
        PENDIENTES.clear();
    }
}
