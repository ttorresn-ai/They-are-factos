package com.ejemplo.rtscolony;

/** Números de las oleadas. Sin clases de Minecraft para poder probarlos. */
final class OleadaPlan {
    static final int FIRST = 20 * 60 * 20;   // primera a los 20 min de fundar
    static final int EVERY = 20 * 60 * 15;   // luego cada 15 min
    static final int WARNING = 20 * 60 * 2;  // aviso 2 min antes
    static final int PER_SECOND = 100;       // zombis que entran por segundo
    static final int MAX = 5000;

    private OleadaPlan() {}

    /** Oleada 1 = 200, 2 = 400, 3 = 700, 4 = 1100, 5 = 1600... hasta MAX. */
    static int size(int wave) {
        long k = Math.max(0, wave - 1);
        return (int) Math.min(MAX, 200 + 150 * k + 50 * k * k);
    }
}
