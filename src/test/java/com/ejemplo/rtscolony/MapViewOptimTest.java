package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MapViewOptimTest {
    @Test
    void bloqueDeRelieveRedondeaComoAntes() {
        assertEquals(1, MapRelief.blockStep(0.1));
        assertEquals(1, MapRelief.blockStep(0.6));
        assertEquals(1, MapRelief.blockStep(1.4));
        assertEquals(2, MapRelief.blockStep(1.5));
        assertEquals(60, MapRelief.blockStep(60.2));
    }

    @Test
    void colorDeMapaIntercambiaRojoYAzulConAlfaOpaco() {
        assertEquals(0xFF332211, MapRelief.abgr(0xFF112233));
        assertEquals(0xFF000000, MapRelief.abgr(0));
    }

    @Test
    void luzDelRelieveCoincideConLaFormulaAnterior() {
        // Terreno llano a nivel del mar: luz neutra, sin curva que oscurezca.
        assertEquals(1.0, MapRelief.light(63, 63, 63, 63, 1), 1e-9);
        // Pendiente noroeste fuerte y altura: se recorta a los topes.
        double high = MapRelief.light(120, 70, 120, 120, 1);
        assertEquals(1 + 0.35 + 0.3, high, 1e-9);
        // Depresión profunda: se oscurece hasta el tope.
        double low = MapRelief.light(20, 40, 20, 20, 10);
        assertEquals(1 - 0.4 - 0.2, low, 1e-9);
        // Curva de nivel: la ladera oeste/norte más baja multiplica por 0.7.
        double contour = MapRelief.light(64, 64, 63, 64, 1);
        assertEquals(0.7 * (1 + 0.006), contour, 1e-9);
    }

    @Test
    void sombreadoMantieneAlfaYRespetaCanales() {
        int base = 0xFF336699; // ABGR: A=FF, B=33, G=66, R=99
        assertEquals(base, MapRelief.shade(base, 1.0));
        int dark = MapRelief.shade(base, 0.5);
        assertEquals(0xFF, dark >>> 24);
        assertEquals((int) (0x99 * 0.5), dark & 0xFF);
        assertEquals((int) (0x66 * 0.5), (dark >> 8) & 0xFF);
        assertEquals((int) (0x33 * 0.5), (dark >> 16) & 0xFF);
        assertEquals(0xFFFFFFFF, MapRelief.shade(0xFFFFFFFF, 3.0));
        int pixel = MapRelief.pixelColor(base, 63, 63, 63, 63, 1);
        assertEquals(base, pixel);
    }

    @Test
    void elMapaNoSeRepintaSiNoCambiaLaVistaYSoloRespetaElEnfriamiento() {
        MapRepaint repaint = new MapRepaint();
        // Primera pintura inmediata (dirty inicial).
        assertTrue(repaint.shouldPaint(1000, 800, 0, 0, 1));
        // Misma vista y sin suciedad: no repinta aunque pase el tiempo.
        assertFalse(repaint.shouldPaint(5000, 800, 0, 0, 1));
        // Cambio de vista dentro del enfriamiento: espera.
        assertFalse(repaint.shouldPaint(1020, 800, 10, 0, 1));
        // Pasado el enfriamiento: repinta el cambio pendiente.
        assertTrue(repaint.shouldPaint(1050, 800, 10, 0, 1));
        assertFalse(repaint.shouldPaint(1100, 800, 10, 0, 1));
        // Cambio de escala o tamaño también repinta.
        assertTrue(repaint.shouldPaint(1200, 800, 10, 0, 2));
        assertTrue(repaint.shouldPaint(1300, 1024, 10, 0, 2));
        // Marcar sucio fuerza un repintado aunque la vista no cambie.
        repaint.markDirty();
        assertFalse(repaint.shouldPaint(1310, 1024, 10, 0, 2));
        assertTrue(repaint.shouldPaint(1350, 1024, 10, 0, 2));
        // Invalidar (borrar chunks) obliga a repintar en la siguiente llamada válida.
        repaint.invalidate();
        assertTrue(repaint.shouldPaint(1400, 1024, 10, 0, 2));
    }
}
