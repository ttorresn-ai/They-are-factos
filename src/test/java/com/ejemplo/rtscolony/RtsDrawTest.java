package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RtsDrawTest {
    @Test
    void posicionEnMapaRedondeaYEscala() {
        assertEquals(400, RtsDraw.mapScreenX(0, 0, 1.0, 800));
        assertEquals(410, RtsDraw.mapScreenX(10, 0, 1.0, 800));
        assertEquals(395, RtsDraw.mapScreenX(0, 10, 0.5, 800));
        assertEquals(300, RtsDraw.mapScreenY(0, 0, 1.0, 600));
        assertEquals(295, RtsDraw.mapScreenY(-10, 0, 0.5, 600));
        assertEquals((int) Math.round(400 + 1.25 * 0.4), RtsDraw.mapScreenX(1.25, 0, 0.4, 800));
    }

    @Test
    void tamanoDeMarcadorCoincideConLaFormula() {
        assertEquals((int) Math.max(4, Math.round(1 * 2.0 / 2)), RtsDraw.markerHalf(1, 2.0));
        assertEquals(3 + 10, RtsDraw.markerHalf(10, 0.1));
        assertEquals((int) Math.max(3 + 4, Math.round(4 * 10 / 2.0)), RtsDraw.markerHalf(4, 10));
    }

    @Test
    void relojSeFormateaSinStringFormat() {
        assertEquals("0:00", RtsDraw.clock(0));
        assertEquals("0:09", RtsDraw.clock(9));
        assertEquals("0:59", RtsDraw.clock(59));
        assertEquals("1:00", RtsDraw.clock(60));
        assertEquals("59:59", RtsDraw.clock(3599));
        assertEquals("60:00", RtsDraw.clock(3600));
        for (int s = 0; s < 600; s++) {
            assertEquals(s / 60 + ":" + String.format("%02d", s % 60), RtsDraw.clock(s));
        }
    }

    @Test
    void rosaDeLosVientosYProyeccion() {
        assertEquals(0, RtsDraw.radarDirectionIndex(0, -10));
        assertEquals(2, RtsDraw.radarDirectionIndex(10, 0));
        assertEquals(4, RtsDraw.radarDirectionIndex(0, 10));
        assertEquals(6, RtsDraw.radarDirectionIndex(-10, 0));
        assertEquals(1, RtsDraw.radarDirectionIndex(5, -5));
        assertEquals(3, RtsDraw.radarDirectionIndex(5, 5));
        assertEquals(5, RtsDraw.radarDirectionIndex(-5, 5));
        assertEquals(7, RtsDraw.radarDirectionIndex(-5, -5));
        assertEquals("NE", RtsDraw.radarDirection(1, -1));

        // Cámara en el origen mirando a +Z, con la base ortonormal de siempre.
        int[] out = new int[2];
        assertTrue(RtsDraw.project(0, 0, 10, 0, 0, 0, 0, 0, 1, -1, 0, 0, 0, 1, 0, 1.0, 800, 600, out));
        assertEquals(400, out[0]);
        assertEquals(300, out[1]);
        // Encima del centro: ny = 1 -> borde superior.
        assertTrue(RtsDraw.project(0, 10, 10, 0, 0, 0, 0, 0, 1, -1, 0, 0, 0, 1, 0, 1.0, 800, 600, out));
        assertEquals(400, out[0]);
        assertEquals(0, out[1]);
        // El eje side apunta a -X: un punto en -X queda a la derecha de la pantalla.
        assertTrue(RtsDraw.project(-10, 0, 10, 0, 0, 0, 0, 0, 1, -1, 0, 0, 0, 1, 0, 1.0, 800, 600, out));
        assertEquals(700, out[0]);
        // Detrás de la cámara no se dibuja.
        assertFalse(RtsDraw.project(0, 0, -5, 0, 0, 0, 0, 0, 1, -1, 0, 0, 0, 1, 0, 1.0, 800, 600, out));
        // Perspectiva: un punto más lejano con la misma desviación lateral queda más centrado.
        int[] near = new int[2], far = new int[2];
        RtsDraw.project(5, 0, 10, 0, 0, 0, 0, 0, 1, -1, 0, 0, 0, 1, 0, 1.0, 800, 600, near);
        RtsDraw.project(5, 0, 20, 0, 0, 0, 0, 0, 1, -1, 0, 0, 0, 1, 0, 1.0, 800, 600, far);
        assertTrue(Math.abs(far[0] - 400) < Math.abs(near[0] - 400));
    }
}
