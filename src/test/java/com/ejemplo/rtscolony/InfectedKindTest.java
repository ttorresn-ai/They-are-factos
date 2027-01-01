package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InfectedKindTest {
    @Test
    void weightsSumHundredAndKeepAboutSixtyFivePercentFresh() {
        assertEquals(100, InfectedKind.totalWeight());
        assertEquals(65, InfectedKind.freshPercent());
        int[] counts = new int[InfectedKind.values().length];
        for (int roll = 0; roll < 100; roll++) counts[InfectedKind.roll(roll).ordinal()]++;
        for (InfectedKind kind : InfectedKind.values()) {
            assertEquals(kind.weight, counts[kind.ordinal()], kind.name());
        }
        assertTrue(InfectedKind.CORREDOR.weight > 0);
        assertTrue(InfectedKind.BRUTO.weight > 0);
    }

    @Test
    void everyVariantHasValidPositiveAttributes() {
        for (InfectedKind kind : InfectedKind.values()) {
            assertFalse(kind.label.isBlank(), kind.name());
            assertTrue(kind.health > 0, kind.name() + " vida");
            assertTrue(kind.speed > 0, kind.name() + " velocidad");
            assertTrue(kind.damage > 0, kind.name() + " daño");
            assertTrue(kind.scale > 0, kind.name() + " escala");
            assertTrue(kind.armor >= 0, kind.name() + " armadura");
            assertTrue(kind.weight > 0, kind.name() + " peso");
        }
    }

    @Test
    void corredorIsFastAndFragileAndBrutoIsSlowAndTough() {
        assertTrue(InfectedKind.CORREDOR.speed > InfectedKind.FRESH.speed);
        assertTrue(InfectedKind.CORREDOR.health < InfectedKind.SLOW.health);
        assertTrue(InfectedKind.BRUTO.speed < InfectedKind.FAT.speed);
        assertTrue(InfectedKind.BRUTO.health > InfectedKind.FAT.health);
        assertTrue(InfectedKind.BRUTO.armor > InfectedKind.FAT.armor);
        assertEquals("Corredor", InfectedKind.CORREDOR.label);
        assertEquals("Bruto", InfectedKind.BRUTO.label);
    }

    @Test
    void rollRespectsBoundariesAndRejectsOutOfRange() {
        assertEquals(InfectedKind.FRESH, InfectedKind.roll(0));
        assertEquals(InfectedKind.FRESH, InfectedKind.roll(64));
        assertEquals(InfectedKind.SLOW, InfectedKind.roll(65));
        assertEquals(InfectedKind.BRUTO, InfectedKind.roll(99));
        assertThrows(IllegalArgumentException.class, () -> InfectedKind.roll(-1));
        assertThrows(IllegalArgumentException.class, () -> InfectedKind.roll(100));
    }
}
