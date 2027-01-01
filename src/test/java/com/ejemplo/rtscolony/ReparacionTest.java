package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReparacionTest {
    @Test
    void cobraDanoRecargoPorInfeccionYTripleConBiomasa() {
        assertEquals(100, Reparacion.precio(400, false, false));
        assertEquals(100, Reparacion.precio(400, false, true));
        assertEquals(150, Reparacion.precio(400, true, false));
        assertEquals(450, Reparacion.precio(400, true, true));
    }
}
