package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MapaIconosTest {
    @Test
    void cadaEdificioTieneCategoriaYLosColoresSeDistinguen() {
        Set<Integer> colores = new HashSet<>();
        for (MapaIconos.Categoria c : MapaIconos.Categoria.values()) {
            int color = MapaIconos.colorCategoria(c);
            assertEquals(0xFF, color >>> 24, "color opaco: " + c);
            assertTrue(AvisosCombate.contraste(color & 0xFFFFFF, MapaIconos.FONDO & 0xFFFFFF) >= 4.5,
                    "marco poco legible sobre la placa oscura: " + c);
            colores.add(color);
        }
        assertEquals(MapaIconos.Categoria.values().length, colores.size(), "dos categorías comparten color");
        for (BuildingType type : BuildingType.values()) {
            assertNotNull(MapaIconos.categoria(type), type.name());
            assertNotNull(MapaIconos.marco(type, false));
            assertEquals(MapaIconos.MARCO_INFECTADO, MapaIconos.marco(type, true), type.name());
        }
    }

    @Test
    void elEstadoInfectadoCambiaFondoYMarcoConContraste() {
        int fondo = MapaIconos.fondoIcono(true);
        assertTrue((fondo >>> 24) >= 0xE0, "fondo poco opaco");
        assertTrue(AvisosCombate.contraste(MapaIconos.MARCO_INFECTADO & 0xFFFFFF, fondo & 0xFFFFFF) >= 4.5);
        assertTrue(MapaIconos.fondoIcono(false) != fondo);
    }

    @Test
    void losIconosMantienenUnTamanoMinimoLegible() {
        int lejos = MapaIconos.tamanoIcono(0.25);
        int cerca = MapaIconos.tamanoIcono(1.0);
        assertTrue(lejos >= 10, "icono demasiado pequeño de lejos: " + lejos);
        assertTrue(cerca >= lejos && cerca <= 16, "escala fuera de rango: " + cerca);
        assertTrue(MapaIconos.escalaIcono(0.25) <= MapaIconos.escalaIcono(1.0));
    }

    @Test
    void ruinasTienenColoresYTextoLegiblesPorEstado() {
        int[] states = {-1, Ruins.EMPTY, Ruins.SURVIVORS, Ruins.INFECTED, Ruins.OWNED};
        Set<Integer> marcos = new HashSet<>();
        for (int state : states) {
            float[] c = MapaIconos.colorEstadoRuin(state);
            assertEquals(3, c.length);
            for (float v : c) assertTrue(v >= 0 && v <= 1, "canal fuera de rango");
            int marco = MapaIconos.marcoRuin(state);
            assertEquals(0xFF, marco >>> 24);
            assertTrue(marcos.add(marco), "dos estados comparten marco: " + state);
            int texto = MapaIconos.textoRuin(state);
            assertTrue(AvisosCombate.contraste(texto & 0xFFFFFF, MapaIconos.FONDO_ETIQUETA & 0xFFFFFF) >= 4.5,
                    "texto de ruina poco legible: estado " + state);
        }
        float[] rojo = MapaIconos.colorEstadoRuin(Ruins.INFECTED);
        assertTrue(rojo[0] > rojo[1] && rojo[0] > rojo[2], "el infestado debe leerse como amenaza roja");
    }
}
