package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T30: evento de suministros periódico, punto de caída, recompensa acotada, caducidad y guardado. */
class SuministrosTest {
    @Test
    void schedulesDropsEveryConfiguredDaysAndClampsInterval() {
        assertEquals(1, Suministros.intervalo(0));
        assertEquals(1, Suministros.intervalo(-5));
        assertEquals(3, Suministros.intervalo(3));
        assertEquals(30, Suministros.intervalo(99));
        assertEquals(Suministros.DIAS_POR_DEFECTO, Suministros.intervalo(Suministros.DIAS_POR_DEFECTO));

        Suministros.Control c = new Suministros.Control();
        assertTrue(c.nextDay() < 0);
        assertFalse(c.due(0));
        c.ensureScheduled(10, 3);
        assertEquals(13, c.nextDay());
        c.ensureScheduled(11, 3); // no reinicia el calendario ya existente
        assertEquals(13, c.nextDay());
        assertFalse(c.due(12));
        assertTrue(c.due(13));

        Suministros.Activo a = c.start(13, 3, 100, -50, 42L);
        assertEquals(1, a.id());
        assertEquals(13, a.diaCaida());
        assertEquals(15, a.diaCaduca());
        assertEquals(16, c.nextDay());
        assertEquals(1, c.caidos());
        assertFalse(c.due(16), "no se lanza otro evento mientras la caja sigue activa");
        assertEquals(a, c.activo());
    }

    @Test
    void dropPointStaysBetween40And80BlocksAndIsDeterministic() {
        Set<String> distinct = new HashSet<>();
        for (long seed = 1; seed <= 500; seed++) {
            Suministros.Punto p = Suministros.punto(seed, 200, -300);
            Suministros.Punto again = Suministros.punto(seed, 200, -300);
            assertEquals(p, again, "misma semilla, mismo punto");
            double d = Math.hypot(p.dx(), p.dz());
            assertTrue(d >= 40.0 && d <= 80.0, "distancia fuera de 40-80: " + d + " con seed " + seed);
            assertTrue(p.distancia() >= Suministros.DIST_MIN && p.distancia() <= Suministros.DIST_MAX,
                    "distancia redondeada: " + p.distancia());
            distinct.add(p.dx() + "," + p.dz());
        }
        assertTrue(distinct.size() > 100, "los puntos deben variar con la semilla");
    }

    @Test
    void rewardsAndGuardiansAreDeterministicAndBounded() {
        Set<Integer> guardCounts = new HashSet<>();
        int resources = Economy.Resource.values().length;
        for (long seed = 0; seed < 300; seed++) {
            int[] r = Suministros.recompensa(seed);
            assertArrayEquals(r, Suministros.recompensa(seed), "recompensa determinista");
            assertEquals(resources, r.length);
            int total = 0;
            for (int n : r) {
                assertTrue(n >= 0, "recompensa negativa");
                total += n;
            }
            assertTrue(total > 0);
            assertTrue(total <= Suministros.MAX_RECOMPENSA, "recompensa sin tope: " + total);

            int g = Suministros.guardianes(seed);
            assertEquals(g, Suministros.guardianes(seed));
            assertTrue(g >= Suministros.GUARDIAS_MIN && g <= Suministros.GUARDIAS_MAX);
            guardCounts.add(g);

            Suministros.Activo a = new Suministros.Activo(1, 0, 0, 1, 3, g, r);
            int[] copy = a.recompensa();
            copy[0] = 999_999;
            assertEquals(r[0], a.recompensa()[0], "la recompensa del evento es inmutable desde fuera");
        }
        assertTrue(guardCounts.size() > 1, "el número de guardianes varía");
    }

    @Test
    void collectsWithRewardAndReschedulesNextDrop() {
        Suministros.Control c = new Suministros.Control();
        c.ensureScheduled(5, 3);
        Suministros.Activo a = c.start(8, 3, 0, 0, 42L);
        int[] expected = a.recompensa();
        int[] reward = c.collect(9, 3);
        assertNotNull(reward);
        assertArrayEquals(expected, reward);
        assertNull(c.activo());
        assertEquals(1, c.recogidos());
        assertEquals(1, c.caidos());
        assertNull(c.collect(9, 3), "no se cobra dos veces");
        assertFalse(c.due(11), "se respeta el intervalo tras resolver");
        assertEquals(12, c.nextDay());
        assertTrue(c.due(12));
    }

    @Test
    void expiresAfterTwoGameDaysAndSchedulesNextDrop() {
        Suministros.Control c = new Suministros.Control();
        c.ensureScheduled(5, 3);
        Suministros.Activo a = c.start(10, 3, 0, 0, 7L);
        assertEquals(10, a.diaCaida());
        assertEquals(12, a.diaCaduca());
        assertFalse(Suministros.caducado(11, a));
        assertFalse(c.expire(11, 3));
        assertEquals(a, c.activo());
        assertTrue(Suministros.caducado(12, a));
        assertTrue(c.expire(12, 3));
        assertNull(c.activo());
        assertEquals(1, c.perdidos());
        assertEquals(0, c.recogidos());
        assertFalse(c.expire(12, 3), "caducar dos veces no cuenta doble");
        assertEquals(15, c.nextDay());

        // Con intervalo corto (1 día), al resolver se respeta al menos un día desde hoy.
        Suministros.Control fast = new Suministros.Control();
        fast.start(10, 1, 0, 0, 8L);
        assertTrue(fast.expire(12, 1));
        assertEquals(13, fast.nextDay());

        // Una caja recogida antes de caducar no se pierde.
        Suministros.Control saved = new Suministros.Control();
        Suministros.Activo b = saved.start(10, 3, 0, 0, 8L);
        assertNotNull(saved.collect(11, 3));
        assertFalse(saved.expire(12, 3));
        assertEquals(0, saved.perdidos());
        assertNotNull(b);
    }

    @Test
    void saveAndLoadRoundTripAndIgnoreCorruptData() {
        Suministros.Control original = new Suministros.Control();
        original.ensureScheduled(2, 3);
        Suministros.Activo a = original.start(5, 3, 20, 30, 7L);
        List<String> saved = original.save();
        assertEquals(2, saved.size());

        Suministros.Control loaded = new Suministros.Control();
        loaded.load(saved);
        assertEquals(original.nextDay(), loaded.nextDay());
        assertEquals(original.caidos(), loaded.caidos());
        assertEquals(original.recogidos(), loaded.recogidos());
        assertEquals(original.perdidos(), loaded.perdidos());
        Suministros.Activo b = loaded.activo();
        assertNotNull(b);
        assertEquals(a.id(), b.id());
        assertEquals(a.x(), b.x());
        assertEquals(a.z(), b.z());
        assertEquals(a.diaCaida(), b.diaCaida());
        assertEquals(a.diaCaduca(), b.diaCaduca());
        assertEquals(a.guardianes(), b.guardianes());
        assertArrayEquals(a.recompensa(), b.recompensa());

        // Tolerancia a líneas corruptas y valores imposibles.
        List<String> mixed = new ArrayList<>(List.of(
                "basura",
                "C|no-numero|1|0|0|0",
                "A|1|2|3|4|5|-1|1,2,3,4,5,6,7,8",
                "A|1|2|3|4|3|1,2,3,4,5,6,7,8",
                "A|1|2|3|4|5|3|1,2,3",
                "C|40|2|1|0|0",
                "A|9|10|11|20|22|4|1,2,3,4,5,6,7,8"));
        mixed.add(null);
        Suministros.Control tolerant = new Suministros.Control();
        tolerant.load(mixed);
        assertEquals(40, tolerant.nextDay());
        assertEquals(1, tolerant.caidos());
        assertNotNull(tolerant.activo());
        assertEquals(9, tolerant.activo().id());
        assertEquals(4, tolerant.activo().guardianes());

        Suministros.Control empty = new Suministros.Control();
        empty.load(null);
        assertNull(empty.activo());
        assertTrue(empty.nextDay() < 0);
    }

    @Test
    void spanishTextsAndCollectionRadius() {
        Suministros.Activo east = new Suministros.Activo(1, 60, 0, 4, 6, 4, new int[8]);
        String notice = Suministros.aviso(0, 0, east);
        assertTrue(notice.contains("Suministros"), notice);
        assertTrue(notice.contains("este"), notice);
        assertTrue(notice.contains("X 60"), notice);
        assertTrue(notice.contains("Z 0"), notice);
        assertTrue(notice.contains("60 bloques"), notice);
        assertTrue(notice.contains("4 infectados"), notice);
        assertTrue(notice.contains("2 días"), notice);

        Suministros.Activo south = new Suministros.Activo(2, 0, 50, 4, 6, 3, new int[8]);
        assertTrue(Suministros.aviso(0, 0, south).contains("sur"));
        assertEquals("este", Suministros.direccion(0, 0, 10, 0));
        assertEquals("oeste", Suministros.direccion(0, 0, -10, 0));
        assertEquals("norte", Suministros.direccion(0, 0, 0, -10));
        assertEquals("sur", Suministros.direccion(0, 0, 0, 10));

        int[] reward = {40, 0, 0, 50, 0, 0, 0, 0};
        String text = Suministros.recompensaTexto(reward);
        assertTrue(text.contains("+40 madera"), text);
        assertTrue(text.contains("+50 oro"), text);
        assertFalse(text.contains("diamante"), text);
        assertTrue(Suministros.textoRecogida(reward).contains("Suministros recogidos"));
        assertTrue(Suministros.textoGuardianes(reward).contains("Guardianes"));
        assertTrue(Suministros.textoPerdida().contains("perdió"));
        assertEquals("ninguna", Suministros.recompensaTexto(new int[8]));

        assertTrue(Suministros.dentroDeRadio(3, 4, 0, 0, 5));
        assertTrue(Suministros.dentroDeRadio(5, 0, 0, 0, 5));
        assertFalse(Suministros.dentroDeRadio(4, 4, 0, 0, 5));
    }
}
