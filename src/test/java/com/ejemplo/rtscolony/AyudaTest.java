package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T32: ayuda en español, controles, bucle de juego y seis objetivos iniciales puros. */
class AyudaTest {
    @Test
    void catalogHasSixInitialObjectivesInOrderAndSpanish() {
        Ayuda.Objetivo[] all = Ayuda.Objetivo.values();
        assertEquals(6, all.length);
        assertEquals(List.of("AYUNTAMIENTO", "PRIMERA_CALLE", "PRIMERA_CASA", "PRIMER_PRODUCTOR",
                "LABORATORIO", "PRIMERA_INVESTIGACION"),
                java.util.Arrays.stream(all).map(Enum::name).toList());
        Set<String> labels = new HashSet<>();
        for (Ayuda.Objetivo o : all) {
            assertTrue(labels.add(o.label), "etiqueta repetida: " + o.label);
            assertFalse(o.label.isBlank());
            assertFalse(o.hint.isBlank());
        }
        assertEquals("Ayuda y primeros pasos", Ayuda.TITULO);
    }

    @Test
    void emptySnapshotStartsWithoutAnyObjective() {
        Ayuda.Snapshot empty = Ayuda.Snapshot.vacio();
        assertEquals(0, Ayuda.completados(empty));
        assertTrue(Ayuda.cumplidos(empty).isEmpty());
        assertEquals("0/6", Ayuda.progreso(empty));
        for (Ayuda.Objetivo o : Ayuda.Objetivo.values()) {
            assertFalse(Ayuda.cumple(o, empty));
            assertEquals("[ ]", Ayuda.marca(o, empty));
        }
        // Tolerancia a nulos: nunca marca objetivos por error.
        assertTrue(Ayuda.cumplidos(null).isEmpty());
        assertFalse(Ayuda.cumple(Ayuda.Objetivo.AYUNTAMIENTO, null));
        assertFalse(Ayuda.cumple(null, empty));
    }

    @Test
    void eachObjectiveMarksOnlyItsOwnCondition() {
        assertOnly(new Ayuda.Snapshot(true, 0, 0, 0, 0, false), Ayuda.Objetivo.AYUNTAMIENTO);
        assertOnly(new Ayuda.Snapshot(false, 1, 0, 0, 0, false), Ayuda.Objetivo.PRIMERA_CALLE);
        assertOnly(new Ayuda.Snapshot(false, 0, 1, 0, 0, false), Ayuda.Objetivo.PRIMERA_CASA);
        assertOnly(new Ayuda.Snapshot(false, 0, 0, 1, 0, false), Ayuda.Objetivo.PRIMER_PRODUCTOR);
        assertOnly(new Ayuda.Snapshot(false, 0, 0, 0, 1, false), Ayuda.Objetivo.LABORATORIO);
        assertOnly(new Ayuda.Snapshot(false, 0, 0, 0, 0, true), Ayuda.Objetivo.PRIMERA_INVESTIGACION);
    }

    private static void assertOnly(Ayuda.Snapshot s, Ayuda.Objetivo expected) {
        List<Ayuda.Objetivo> done = Ayuda.cumplidos(s);
        assertEquals(List.of(expected), done);
        assertEquals(1, Ayuda.completados(s));
        assertEquals("1/6", Ayuda.progreso(s));
        assertEquals("[x]", Ayuda.marca(expected, s));
        for (Ayuda.Objetivo o : Ayuda.Objetivo.values()) {
            if (o != expected) {
                assertFalse(Ayuda.cumple(o, s), o + " no debería cumplirse con " + s);
                assertEquals("[ ]", Ayuda.marca(o, s));
            }
        }
    }

    @Test
    void allObjectivesCompleteAndProgressIsMonotonic() {
        Ayuda.Snapshot all = new Ayuda.Snapshot(true, 4, 3, 2, 1, true);
        assertEquals(6, Ayuda.completados(all));
        assertEquals("6/6", Ayuda.progreso(all));
        assertEquals(List.of(Ayuda.Objetivo.values()), Ayuda.cumplidos(all));
        for (Ayuda.Objetivo o : Ayuda.Objetivo.values()) {
            assertTrue(Ayuda.cumple(o, all));
            assertEquals("[x]", Ayuda.marca(o, all));
        }

        Ayuda.Snapshot partial = new Ayuda.Snapshot(true, 2, 1, 0, 0, false);
        int before = Ayuda.completados(partial);
        Ayuda.Snapshot more = new Ayuda.Snapshot(true, 2, 1, 1, 1, true);
        assertTrue(Ayuda.completados(more) >= before, "cumplir más objetivos nunca quita marcas");
        for (Ayuda.Objetivo o : Ayuda.cumplidos(partial)) {
            assertTrue(Ayuda.cumple(o, more), "se conserva " + o);
        }
    }

    @Test
    void controlsAndGameLoopAreCompleteInSpanish() {
        List<Ayuda.Control> controls = Ayuda.controles();
        assertTrue(controls.size() >= 10);
        Set<String> keys = new HashSet<>();
        for (Ayuda.Control c : controls) {
            assertFalse(c.tecla().isBlank());
            assertFalse(c.accion().isBlank());
            assertTrue(keys.add(c.tecla()), "control repetido: " + c.tecla());
        }
        String allKeys = String.join(" ", keys);
        for (String key : new String[] {"K", "F2", "X", "Z", "P", "C", "R", "F", "V", "U", "J", "H", "B", "N"}) {
            assertTrue(keys.contains(key) || allKeys.contains(key), "falta el control " + key);
        }
        assertTrue(controls.stream().anyMatch(c -> c.accion().contains("Ctrl+1")),
                "faltan los grupos de tropas");

        List<Ayuda.Paso> loop = Ayuda.bucle();
        assertEquals(5, loop.size());
        String[] expected = {"fundar", "construir", "producir", "investigar", "defenderse"};
        for (int i = 0; i < expected.length; i++) {
            Ayuda.Paso p = loop.get(i);
            assertFalse(p.titulo().isBlank());
            assertFalse(p.texto().isBlank());
            assertTrue(p.titulo().toLowerCase(Locale.ROOT).contains(expected[i]),
                    "paso " + i + " debería ser " + expected[i] + ": " + p.titulo());
        }
        String loopText = loop.stream().map(p -> p.titulo() + " " + p.texto()).reduce("", (a, b) -> a + " " + b);
        assertTrue(loopText.contains("Ayuntamiento"));
        assertTrue(loopText.contains("Laboratorio"));
        assertTrue(loopText.contains("30 s"));
        assertTrue(loopText.contains("hordas"));
    }

    @Test
    void chatLinesShowControlsLoopAndAutomaticMarks() {
        List<String> empty = Ayuda.lineasChat(Ayuda.Snapshot.vacio());
        assertFalse(empty.isEmpty());
        assertTrue(empty.get(0).contains("Ayuda y primeros pasos"));
        assertTrue(empty.get(0).contains("F2"));
        assertTrue(empty.contains("Controles:"));
        assertTrue(empty.contains("Bucle de juego:"));
        assertTrue(empty.stream().anyMatch(l -> l.contains("Objetivos iniciales (0/6)")));
        assertTrue(empty.stream().anyMatch(l -> l.startsWith("  [ ] ")));
        assertFalse(empty.stream().anyMatch(l -> l.startsWith("  [x] ")));
        assertFalse(empty.stream().anyMatch(String::isBlank));

        List<String> complete = Ayuda.lineasChat(new Ayuda.Snapshot(true, 1, 1, 1, 1, true));
        assertTrue(complete.stream().anyMatch(l -> l.contains("Objetivos iniciales (6/6)")));
        long done = complete.stream().filter(l -> l.startsWith("  [x] ")).count();
        assertEquals(6, done);
        assertFalse(complete.stream().anyMatch(l -> l.startsWith("  [ ] ")));

        List<String> partial = Ayuda.lineasChat(new Ayuda.Snapshot(true, 1, 0, 1, 0, false));
        assertTrue(partial.stream().anyMatch(l -> l.contains("Objetivos iniciales (3/6)")));
        assertEquals(3, partial.stream().filter(l -> l.startsWith("  [x] ")).count());
        assertEquals(3, partial.stream().filter(l -> l.startsWith("  [ ] ")).count());
    }
}
