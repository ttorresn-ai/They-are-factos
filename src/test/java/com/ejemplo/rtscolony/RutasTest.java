package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class RutasTest {
    private static Rutas.Paso paso(double x, boolean nodo) {
        return new Rutas.Paso(x, 0, 0, Rutas.MOVER, nodo);
    }

    @Test
    void saltaNodosYaRecorridos() {
        var pasos = List.of(paso(2, true), paso(4, true), paso(10, false));
        assertEquals(0, Rutas.primero(0, 0, pasos));
        assertEquals(2, Rutas.primero(5, 0, pasos));
    }

    @Test
    void nuncaSaltaUnDestino() {
        assertEquals(0, Rutas.primero(9, 0, List.of(paso(5, false), paso(10, false))));
    }
}
