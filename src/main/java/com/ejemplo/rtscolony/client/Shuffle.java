package com.ejemplo.rtscolony.client;

import java.util.Random;

/** Orden aleatorio: suenan todos antes de repetir y nunca el mismo dos veces seguidas. */
final class Shuffle {
    private final int[] order;
    private final Random random = new Random();
    private int at, last = -1;

    Shuffle(int size) {
        order = new int[size];
        for (int i = 0; i < size; i++) order[i] = i;
        at = size;
    }

    int next() {
        if (at == order.length) {
            for (int i = order.length - 1; i > 0; i--) swap(i, random.nextInt(i + 1));
            if (order.length > 1 && order[0] == last) swap(0, 1 + random.nextInt(order.length - 1));
            at = 0;
        }
        return last = order[at++];
    }

    private void swap(int a, int b) {
        int t = order[a];
        order[a] = order[b];
        order[b] = t;
    }
}
