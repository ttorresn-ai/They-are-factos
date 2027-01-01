package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RadioCombateTest {
    @Test
    void cadaTropaTieneParteConSuNombre() {
        for (UnitKind kind : UnitKind.values()) {
            String line = RadioCombate.parte(kind, 0);
            assertFalse(line.isBlank(), kind.name());
            assertTrue(line.startsWith(kind.label + ": "), line);
            assertTrue(line.length() > kind.label.length() + 3, line);
        }
    }

    @Test
    void francotiradorNoPrometeBajasQueElImpactoNoGarantiza() {
        for (int seed = 0; seed < 20; seed++) {
            String line = RadioCombate.parte(UnitKind.SNIPER, seed);
            assertFalse(line.contains("abatido"), line);
            assertFalse(line.contains("Uno menos"), line);
        }
    }

    @Test
    void seleccionDeterministaYVariada() {
        assertEquals(RadioCombate.parte(UnitKind.RIFLE, 7), RadioCombate.parte(UnitKind.RIFLE, 7));
        assertEquals(RadioCombate.parte(UnitKind.RIFLE, -7), RadioCombate.parte(UnitKind.RIFLE, 1));
        Set<String> lines = new HashSet<>();
        for (int seed = 0; seed < 12; seed++) lines.add(RadioCombate.parte(UnitKind.RIFLE, seed));
        assertTrue(lines.size() >= 2);
    }

    @Test
    void explosionYMisilTienenTextoEnEspanol() {
        assertTrue(RadioCombate.misil().contains("Misil"));
        Set<String> lines = new HashSet<>();
        for (int seed = 0; seed < 9; seed++) {
            String line = RadioCombate.explosion(seed);
            assertFalse(line.isBlank());
            assertTrue(line.endsWith("!") || line.endsWith("."), line);
            lines.add(line);
        }
        assertEquals(3, lines.size());
    }

    @Test
    void catalogoPorSituacionCompletoSinVaciasNiDuplicados() {
        assertEquals(5, RadioCombate.Situacion.values().length);
        assertTrue(RadioCombate.total() >= 20, "frases totales: " + RadioCombate.total());
        Set<String> todas = new HashSet<>();
        for (RadioCombate.Situacion situacion : RadioCombate.Situacion.values()) {
            String[] frases = RadioCombate.frases(situacion);
            assertTrue(frases.length >= 4, situacion.name());
            for (String frase : frases) {
                assertFalse(frase == null || frase.isBlank(), situacion.name());
                assertEquals(frase.trim(), frase, "espacios sobrantes: " + frase);
                assertTrue(frase.endsWith(".") || frase.endsWith("!"), frase);
                assertTrue(todas.add(frase), "frase duplicada: " + frase);
            }
        }
        assertEquals(RadioCombate.total(), todas.size());
    }

    @Test
    void seleccionPorSituacionDeterministaYSinRepeticionInmediata() {
        for (RadioCombate.Situacion situacion : RadioCombate.Situacion.values()) {
            String[] frases = RadioCombate.frases(situacion);
            Set<String> catalogo = new HashSet<>(Arrays.asList(frases));
            for (int seed = 0; seed < 50; seed++) {
                assertEquals(RadioCombate.frase(situacion, seed, null),
                        RadioCombate.frase(situacion, seed, null));
                for (String anterior : frases) {
                    String nueva = RadioCombate.frase(situacion, seed, anterior);
                    assertFalse(nueva.isBlank());
                    assertNotEquals(anterior, nueva, "repitió " + anterior);
                    assertTrue(catalogo.contains(nueva), nueva);
                }
            }
        }
    }

    @Test
    void prioridadPorSituacionYEnfriamientoCompartido() {
        assertEquals(RadioCombate.Situacion.HORDA,
                RadioCombate.masPrioritaria(RadioCombate.Situacion.RECARGA, RadioCombate.Situacion.HORDA));
        assertEquals(RadioCombate.Situacion.BAJA_PROPIA,
                RadioCombate.masPrioritaria(RadioCombate.Situacion.BAJA_PROPIA, RadioCombate.Situacion.VICTORIA));
        assertEquals(RadioCombate.Situacion.CONTACTO,
                RadioCombate.masPrioritaria(RadioCombate.Situacion.CONTACTO, null));
        assertNull(RadioCombate.masPrioritaria(null, null));

        RadioCombate.Emisora emisora = new RadioCombate.Emisora(1000);
        String primera = emisora.solicitar(RadioCombate.Situacion.CONTACTO, 3, 0);
        assertNotNull(primera);
        assertTrue(Arrays.asList(RadioCombate.frases(RadioCombate.Situacion.CONTACTO)).contains(primera));
        assertNull(emisora.solicitar(RadioCombate.Situacion.RECARGA, 4, 100));
        assertTrue(emisora.tienePendiente());
        assertNull(emisora.solicitar(RadioCombate.Situacion.HORDA, 5, 200));
        assertNull(emisora.latido(999));
        String pendiente = emisora.latido(1000);
        assertNotNull(pendiente);
        assertTrue(Arrays.asList(RadioCombate.frases(RadioCombate.Situacion.HORDA)).contains(pendiente));
        assertNull(emisora.solicitar(RadioCombate.Situacion.VICTORIA, 6, 1500));
        assertNotNull(emisora.solicitar(RadioCombate.Situacion.VICTORIA, 6, 2000));

        RadioCombate.Emisora reserva = new RadioCombate.Emisora(1000);
        assertTrue(reserva.reservar(0));
        assertFalse(reserva.reservar(500));
        assertTrue(reserva.reservar(1000));
    }

    @Test
    void emisoraNoRepiteLaFraseAnterior() {
        RadioCombate.Emisora emisora = new RadioCombate.Emisora(1000);
        String anterior = null;
        Set<String> vistas = new HashSet<>();
        for (int i = 0; i < 30; i++) {
            String nueva = emisora.solicitar(RadioCombate.Situacion.BAJA_PROPIA, i, i * 1000L);
            assertNotNull(nueva);
            assertNotEquals(anterior, nueva);
            anterior = nueva;
            vistas.add(nueva);
        }
        assertTrue(vistas.size() >= 3, "variedad insuficiente: " + vistas.size());
    }
}
