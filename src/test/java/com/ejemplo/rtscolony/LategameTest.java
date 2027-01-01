package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** T39: reglas puras de lategame para Torre de Radar, Planta de Energía y Búnker. */
class LategameTest {
    @Test
    void radarRangeLeadAndPassiveScoutsScaleWithLevel() {
        assertEquals(400, Lategame.radarRange(1));
        assertEquals(650, Lategame.radarRange(2));
        assertEquals(900, Lategame.radarRange(3));
        assertEquals(900, Lategame.radarRange(99)); // nivel fuera de rango se acota al máximo
        assertEquals(400, Lategame.radarRange(0));

        assertEquals(60, Lategame.radarWarningLeadSeconds(1));
        assertEquals(120, Lategame.radarWarningLeadSeconds(2));
        assertEquals(180, Lategame.radarWarningLeadSeconds(3));

        assertEquals(0, Lategame.radarPassiveScouts(1));
        assertEquals(1, Lategame.radarPassiveScouts(2));
        assertEquals(2, Lategame.radarPassiveScouts(3));
        assertEquals(2, Lategame.radarPassiveScouts(10));
        assertTrue(Lategame.radarWarningLeadSeconds(2) > Lategame.radarWarningLeadSeconds(1));
    }

    @Test
    void radarTargetMustBeOutsideCityAndInsideRadarRange() {
        assertFalse(Lategame.validRadarTarget(1, 95));
        assertFalse(Lategame.validRadarTarget(1, -10));
        assertTrue(Lategame.validRadarTarget(1, 96));
        assertTrue(Lategame.validRadarTarget(1, 400));
        assertFalse(Lategame.validRadarTarget(1, 401));
        assertTrue(Lategame.validRadarTarget(2, 650));
        assertFalse(Lategame.validRadarTarget(2, 651));
        assertTrue(Lategame.validRadarTarget(3, 900));
        assertFalse(Lategame.validRadarTarget(3, 901));
    }

    @Test
    void radarGuidesMissileSiloStrikeOnlyInsideBothRanges() {
        assertEquals(325.0, Lategame.radarStrikeRange(1));
        assertEquals(400.0, Lategame.radarStrikeRange(2));
        assertEquals(475.0, Lategame.radarStrikeRange(3));

        assertTrue(Lategame.radarCanGuideStrike(1, 300, 325, 1));
        assertFalse(Lategame.radarCanGuideStrike(1, 300, 326, 1)); // fuera del silo
        assertFalse(Lategame.radarCanGuideStrike(1, 401, 100, 1)); // fuera del radar
        assertFalse(Lategame.radarCanGuideStrike(1, 50, 100, 1)); // demasiado cerca de la ciudad
        assertTrue(Lategame.radarCanGuideStrike(3, 800, 475, 3));
    }

    @Test
    void plantBaseOutputIsUnchangedAndCoalAddsBonus() {
        for (int lvl = 1; lvl <= 3; lvl++) {
            assertEquals(120 * lvl, Lategame.plantBaseOutput(lvl));
            assertEquals(120 * lvl, Lategame.plantOutput(lvl, false)); // partidas viejas: sin cambios
            assertEquals(60 * lvl, Lategame.plantFuelBonus(lvl));
            assertEquals(180 * lvl, Lategame.plantOutput(lvl, true));
            assertEquals(2 * lvl, Lategame.plantFuelCost(lvl));
        }
        assertEquals(0, Lategame.plantBaseOutput(0));
        assertEquals(0, Lategame.plantFuelBonus(0));
        assertEquals(0, Lategame.plantFuelCost(0));
        assertEquals(3 * 180, Lategame.plantOutput(9, true)); // nivel acotado al máximo
        assertTrue(Lategame.plantOutput(2, true) > Lategame.plantOutput(2, false));
    }

    @Test
    void fueledPlantKeepsEssentialCircuitsOnDuringBlackout() {
        assertTrue(Lategame.essentialPowered(false, false));
        assertTrue(Lategame.essentialPowered(false, true));
        assertFalse(Lategame.essentialPowered(true, false));
        assertTrue(Lategame.essentialPowered(true, true));
    }

    @Test
    void bunkerReducesDamageMoreWithLevelButNeverToZero() {
        assertEquals(0, Lategame.bunkerDamageReductionPercent(0));
        assertEquals(40, Lategame.bunkerDamageReductionPercent(1));
        assertEquals(50, Lategame.bunkerDamageReductionPercent(2));
        assertEquals(60, Lategame.bunkerDamageReductionPercent(3));
        assertEquals(60, Lategame.bunkerDamageReductionPercent(9));

        assertEquals(0, Lategame.bunkerDamageTaken(0, 1));
        assertEquals(100, Lategame.bunkerDamageTaken(100, 0)); // sin nivel no hay blindaje
        assertEquals(60, Lategame.bunkerDamageTaken(100, 1));
        assertEquals(50, Lategame.bunkerDamageTaken(100, 2));
        assertEquals(40, Lategame.bunkerDamageTaken(100, 3));
        assertEquals(1, Lategame.bunkerDamageTaken(1, 3)); // un ataque positivo nunca queda en 0
        assertTrue(Lategame.bunkerDamageTaken(120, 3) < Lategame.bunkerDamageTaken(120, 1));
    }

    @Test
    void bunkerBuildingTypeHasReinforcedSlotsDefenseAndTemplate() {
        BuildingType bunker = BuildingType.BUNKER;
        assertEquals("Búnker", bunker.label);
        assertEquals("refugio", bunker.template);
        assertEquals("refugio", bunker.templateName(0, 1));
        assertEquals("refugio", bunker.templateName(0, 3));
        assertEquals(Research.FORTIFICATIONS, bunker.requires());
        assertEquals(Lategame.BUNKER_BASE_SLOTS, bunker.garrisonSlots());
        assertEquals(Lategame.BUNKER_RANGE_BONUS, bunker.rangeBonus());
        assertTrue(bunker.hasDefense());
        assertEquals(300, bunker.baseHealth());
        assertEquals(260, bunker.baseDefense());
        assertTrue(bunker.baseDefense() > BuildingType.SHELTER.baseDefense());
        assertTrue(Economy.upkeep(bunker) > 0);
        assertEquals(60, Economy.extraCost(bunker)[Economy.Resource.IRON.ordinal()]);
        assertEquals(30, Economy.extraCost(bunker)[Economy.Resource.COPPER.ordinal()]);
        assertEquals(8, Lategame.bunkerSlots(1));
        assertEquals(10, Lategame.bunkerSlots(2));
        assertEquals(12, Lategame.bunkerSlots(3));
        assertEquals(8, Lategame.bunkerRangeBonus(1));
        assertEquals(12, Lategame.bunkerRangeBonus(3));
    }
}
