package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ResearchTest {
    @Test
    void researchOrderFitsSaveBitsAndHasValidPrerequisites() {
        assertTrue(Research.values().length <= 64, "el orden se guarda en un long de 64 bits");
        for (Research r : Research.values()) {
            if (r.reserved()) continue;
            assertNotNull(r.label);
            assertFalse(r.label.isBlank());
            assertTrue(r.seconds > 0, r + " debe tardar algo");
            assertTrue(r.wood >= 0 && r.stone >= 0 && r.iron >= 0 && r.copper >= 0
                    && r.gold >= 0 && r.diamond >= 0, r + " tiene costos negativos");
            assertTrue(r.labLevel >= 1, r + " necesita nivel de laboratorio");
            if (r.requires != null) assertFalse(r.requires.reserved(), r + " depende de una casilla reservada");
            assertNotNull(r.lab());
        }
    }

    @Test
    void reservedSlotsStayHiddenAndSaveOrderIsStable() {
        assertEquals(Research.GUNPOWDER, Research.valueOf("GUNPOWDER"));
        for (Research r : Research.values()) {
            if (r.reserved() && r != Research.SHOTGUNS) assertNull(r.saved(r.name()));
        }
        assertEquals(Research.RIFLES, Research.saved("RIFLES"));
        assertEquals(Research.GUNPOWDER, Research.saved("SPEARS"));
        assertEquals(Research.GUNPOWDER, Research.saved("SHOTGUNS"));
    }

    @Test
    void migrateAddsGunpowderAndClearsReservedBits() {
        long old = 1L << Research.RIFLES.ordinal();
        old |= 1L << Research.SHOTGUNS.ordinal();
        old |= 1L << Research.ARCHERY.ordinal();
        old |= 1L << Research.CROSSBOWS.ordinal();
        long migrated = Research.migrate(old);
        assertTrue((migrated & (1L << Research.GUNPOWDER.ordinal())) != 0);
        assertTrue((migrated & (1L << Research.RIFLES.ordinal())) != 0);
        for (Research r : Research.values()) {
            if (r.reserved()) assertEquals(0, migrated & (1L << r.ordinal()), r + " debe quedar limpia");
        }
    }

    @Test
    void newResearchesAtTheEndKeepOldBitsAndHaveValidEffects() {
        assertEquals(Research.AETHER.ordinal() + 1, Research.CAMPAIGN_LOGISTICS.ordinal());
        assertEquals(Research.CAMPAIGN_LOGISTICS.ordinal() + 1, Research.IMPROVED_POWDER.ordinal());
        assertEquals(Research.values().length - 1, Research.IMPROVED_POWDER.ordinal());
        assertFalse(Research.CAMPAIGN_LOGISTICS.reserved());
        assertFalse(Research.IMPROVED_POWDER.reserved());
        assertEquals(BuildingType.LABORATORY, Research.CAMPAIGN_LOGISTICS.lab());
        assertEquals(BuildingType.LABORATORY, Research.IMPROVED_POWDER.lab());
        assertEquals(Research.RIFLES, Research.CAMPAIGN_LOGISTICS.requires);
        assertEquals(Research.GUNPOWDER, Research.IMPROVED_POWDER.requires);
        assertEquals(1, Research.CAMPAIGN_LOGISTICS.labLevel);
        assertEquals(2, Research.IMPROVED_POWDER.labLevel);
        assertEquals(Research.CAMPAIGN_LOGISTICS, Research.saved("CAMPAIGN_LOGISTICS"));
        assertEquals(Research.IMPROVED_POWDER, Research.saved("IMPROVED_POWDER"));
        assertNotNull(ResearchEffects.description(Research.CAMPAIGN_LOGISTICS));
        assertNotNull(ResearchEffects.description(Research.IMPROVED_POWDER));

        long oldBits = (1L << Research.GUNPOWDER.ordinal()) | (1L << Research.AETHER.ordinal());
        long withNew = oldBits | (1L << Research.CAMPAIGN_LOGISTICS.ordinal())
                | (1L << Research.IMPROVED_POWDER.ordinal());
        assertEquals(withNew, Research.migrate(withNew));
    }

    @Test
    void everyRecruitableUnitPointsToAvailableResearch() {
        for (UnitKind k : UnitKind.values()) {
            if (k.retired()) continue;
            if (k.research != null) {
                assertFalse(k.research.reserved(), k + " depende de una investigación reservada");
                assertNotNull(k.research.label);
            }
            assertTrue(k.wood >= 0 && k.stone >= 0 && k.food >= 0, k + " tiene costos negativos");
            assertTrue(k.health > 0, k + " debe tener vida");
            assertTrue(k.supply() >= 1, k + " debe ocupar plazas");
            assertTrue(k.upkeep() >= 2, k + " debe costar mantenimiento");
        }
    }
}
