package com.ejemplo.rtscolony;

/** Reglas puras de presupuesto y límites de FronteraDots, probables con JUnit. */
final class DotsRules {
    private DotsRules() {}

    /** Puntos que pueden volverse entidad en un tick: respeta el tope por segundo y el cupo de la horda. */
    static int spawnBudget(int perSecond, int room) {
        if (perSecond <= 0 || room <= 0) return 0;
        return Math.min(perSecond, room);
    }

    /** Espacio libre antes de alcanzar el máximo de puntos. */
    static int remainingCapacity(int count, int maxDots) {
        return Math.max(0, maxDots - count);
    }

    static boolean canAdd(int count, int maxDots) {
        return count < maxDots;
    }

    /** Tamaño en el mapa (bits altos del valor de look): 4 grande, 3 mediano, 2 normal. */
    static int lookSize(double health, double hit) {
        return health >= 60 || hit >= 8 ? 4 : health > 24 || hit > 4 ? 3 : 2;
    }
}
