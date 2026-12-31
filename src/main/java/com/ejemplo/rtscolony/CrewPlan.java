package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;

/**
 * Reparto de obreros. Solo se llama a los civiles libres que estén cerca de una obra, hasta llenar
 * la cuadrilla; el resto no recibe orden y se queda donde está. Sin clases de Minecraft.
 */
final class CrewPlan {
    /** Distancia máxima, en bloques y sobre el plano, para que un civil libre acuda (~3 módulos). */
    static final double RADIUS = 45;

    record Spot(double x, double z) {}

    /** size: cuántos obreros caben en total; crew: cuántos ya trabajan allí. */
    record Site(Spot center, int size, int crew) {}

    private CrewPlan() {}

    static int size(int side) {
        return side > 16 ? 6 : 4;
    }

    /**
     * Devuelve, por cada civil libre, el índice de su obra o -1 si no le toca ninguna.
     * Se llenan las cuadrillas por turnos, eligiendo siempre al libre más cercano.
     */
    static int[] assign(List<Spot> free, List<Site> sites) {
        int[] result = new int[free.size()];
        java.util.Arrays.fill(result, -1);
        List<Integer> crew = new ArrayList<>();
        sites.forEach(s -> crew.add(s.crew()));
        boolean added = true;
        while (added) {
            added = false;
            for (int s = 0; s < sites.size(); s++) {
                Site site = sites.get(s);
                if (crew.get(s) >= site.size()) continue;
                int best = -1;
                double bestDistance = RADIUS * RADIUS;
                for (int i = 0; i < free.size(); i++) {
                    if (result[i] >= 0) continue;
                    double dx = free.get(i).x() - site.center().x(), dz = free.get(i).z() - site.center().z();
                    if (dx * dx + dz * dz <= bestDistance) {
                        best = i;
                        bestDistance = dx * dx + dz * dz;
                    }
                }
                if (best < 0) continue;
                result[best] = s;
                crew.set(s, crew.get(s) + 1);
                added = true;
            }
        }
        return result;
    }
}
