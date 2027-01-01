package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CronicaTest {
    @Test
    void dayHourAndSpanishFormat() {
        assertEquals(1, Cronica.dia(0));
        assertEquals(5, Cronica.dia(4));
        assertEquals(1, Cronica.dia(-3));

        assertEquals(6, Cronica.hora(0));
        assertEquals(12, Cronica.hora(6000));
        assertEquals(18, Cronica.hora(12000));
        assertEquals(0, Cronica.hora(18000));
        assertEquals(6, Cronica.hora(24000));
        assertEquals(5, Cronica.hora(-1000));

        Cronica.Entrada e = new Cronica.Entrada(3, 14, "Investigación completada: Pólvora");
        String text = Cronica.formato(e);
        assertTrue(text.startsWith("Día 3 · 14:00 — "), text);
        assertTrue(text.contains("Investigación completada: Pólvora"), text);
        assertEquals("Día 1 · 06:00 — Nada", Cronica.formato(new Cronica.Entrada(1, 6, "Nada")));
    }

    @Test
    void keepsChronologicalOrderAndTruncatesOldest() {
        Cronica.Registro r = new Cronica.Registro();
        for (int i = 0; i < 105; i++) {
            assertTrue(r.add(i + 1, i % 24, "Evento " + i));
        }
        assertEquals(Cronica.MAX_ENTRADAS, r.size());
        List<Cronica.Entrada> entries = r.entradas();
        assertEquals(Cronica.MAX_ENTRADAS, entries.size());
        assertEquals("Evento 5", entries.get(0).texto());
        assertEquals("Evento 104", entries.get(99).texto());
        for (int i = 1; i < entries.size(); i++) {
            assertTrue(entries.get(i - 1).dia() <= entries.get(i).dia(), "orden roto en " + i);
        }
        assertThrows(UnsupportedOperationException.class, () -> entries.add(new Cronica.Entrada(1, 0, "x")));
    }

    @Test
    void avoidsDuplicatesAndSanitizesText() {
        Cronica.Registro r = new Cronica.Registro();
        assertTrue(r.add(2, 8, "Primer evento"));
        assertFalse(r.add(2, 8, "Primer evento"), "no debe repetir una entrada idéntica");
        assertFalse(r.add(2, 8, "  Primer   evento  "), "el texto se normaliza antes de comparar");
        assertEquals(1, r.size());

        assertFalse(r.add(2, 8, "   "));
        assertFalse(r.add(2, 8, null));
        assertEquals(1, r.size());

        assertTrue(r.add(2, 9, "Texto\ncon\tlíneas   repetidas"));
        assertEquals("Texto con líneas repetidas", r.entradas().get(1).texto());
        assertTrue(r.add(2, 25, "Hora fuera de rango"));
        assertEquals(1, r.entradas().get(2).hora());
        assertTrue(r.add(2, -1, "Hora negativa"));
        assertEquals(23, r.entradas().get(3).hora());
    }

    @Test
    void saveAndLoadRoundTripAndIgnoreCorruptLines() {
        Cronica.Registro original = new Cronica.Registro();
        assertTrue(original.add(1, 7, "Colonia fundada"));
        assertTrue(original.add(1, 8, "Investigación completada: Pólvora | rama principal"));
        assertTrue(original.add(2, 23, "Horda contenida"));

        List<String> saved = original.save();
        assertEquals(3, saved.size());
        assertTrue(saved.get(0).startsWith("1|7|"));
        assertTrue(saved.get(1).contains("Pólvora | rama principal"), "el texto con | debe sobrevivir");

        Cronica.Registro loaded = new Cronica.Registro();
        loaded.load(saved);
        assertEquals(original.entradas(), loaded.entradas());
        assertEquals(saved, loaded.save());

        Cronica.Registro corrupt = new Cronica.Registro();
        List<String> mixed = new ArrayList<>(List.of("basura", "1|2", "x|3|texto", "2|4|válida"));
        mixed.add(null);
        mixed.add("3|5|válida");
        corrupt.load(mixed);
        assertEquals(2, corrupt.size());
        assertEquals("válida", corrupt.entradas().get(0).texto());
        assertEquals(4, corrupt.entradas().get(0).hora());
        corrupt.load(null);
        assertTrue(corrupt.isEmpty());
    }

    @Test
    void loadTruncatesAndDeduplicatesOldSaves() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 120; i++) lines.add((i + 1) + "|12|Evento " + i);
        lines.add("120|12|Evento 119");
        Cronica.Registro r = new Cronica.Registro();
        r.load(lines);
        assertEquals(Cronica.MAX_ENTRADAS, r.size());
        assertEquals("Evento 20", r.entradas().get(0).texto());
        assertEquals("Evento 119", r.entradas().get(99).texto());
    }
}
