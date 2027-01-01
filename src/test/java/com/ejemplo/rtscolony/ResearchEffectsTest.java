package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T28: efectos puros de Logística de campaña y Pólvora mejorada. */
class ResearchEffectsTest {
    private static int[] terrain(Economy.Terrain kind, int amount) {
        int[] t = new int[Economy.Terrain.values().length];
        t[kind.ordinal()] = amount;
        return t;
    }

    @Test
    void campaignUpkeepDiscountsTenPercentBoundedAndRounded() {
        assertEquals(0, ResearchEffects.campaignUpkeep(0));
        assertEquals(0, ResearchEffects.campaignUpkeep(-10));
        assertEquals(90, ResearchEffects.campaignUpkeep(100));
        assertEquals(18, ResearchEffects.campaignUpkeep(20));
        assertEquals(32, ResearchEffects.campaignUpkeep(35)); // 31,5 -> 32
        assertEquals(2, ResearchEffects.campaignUpkeep(2));   // los costos pequeños no desaparecen
        assertEquals(1, ResearchEffects.campaignUpkeep(1));
        for (int base = 1; base <= 500; base++) {
            int discounted = ResearchEffects.campaignUpkeep(base);
            assertTrue(discounted <= base, "no puede subir el mantenimiento");
            assertTrue(discounted >= base - base / 10 - 1, "no puede bajar más de un 10 % redondeado");
            assertTrue(discounted > 0, "un edificio u tropa con costo no queda gratis");
        }
        assertEquals(100, ResearchEffects.armyUpkeep(100, false));
        assertEquals(90, ResearchEffects.armyUpkeep(100, true));
        assertEquals(0, ResearchEffects.armyUpkeep(0, true));
    }

    @Test
    void economyAppliesCampaignLogisticsOnlyWhenRequested() {
        List<Economy.Unit> units = List.of(new Economy.Unit(BuildingType.SAWMILL, 1,
                terrain(Economy.Terrain.TREE, 30)));
        Economy.Report base = Economy.cycle(units, 4, new int[8], false);
        Economy.Report discounted = Economy.cycle(units, 4, new int[8], false, true);
        assertEquals(20, base.expenses());
        assertEquals(18, discounted.expenses());
        assertEquals(18, discounted.costs()[0]);
        assertEquals(base.output().get(0)[Economy.Resource.WOOD.ordinal()],
                discounted.output().get(0)[Economy.Resource.WOOD.ordinal()]);
        assertEquals(base.income(), discounted.income());
        assertEquals(0, Economy.cycle(units, 0, new int[8], false, true).expenses());
    }

    @Test
    void powderAttackOnlyCoversGunpowderWeapons() {
        for (UnitKind kind : List.of(UnitKind.RIFLE, UnitKind.SHOTGUN, UnitKind.SNIPER, UnitKind.GRENADIER,
                UnitKind.ROCKET, UnitKind.MORTAR, UnitKind.BOMB_DOG, UnitKind.MARSHAL, UnitKind.ASSAULT,
                UnitKind.GUNNER, UnitKind.CARABINERO, UnitKind.CAZADOR, UnitKind.WALKER)) {
            assertTrue(ResearchEffects.powderAttack(kind), kind + " usa pólvora");
        }
        for (UnitKind kind : List.of(UnitKind.MILITIA, UnitKind.SPEARMAN, UnitKind.ARCHER, UnitKind.SHIELD,
                UnitKind.FLAMER, UnitKind.MEDIC, UnitKind.TESLA, UnitKind.COLOSSUS, UnitKind.CRYO,
                UnitKind.ACID, UnitKind.DOG, UnitKind.ENGINEER, UnitKind.DRONE, UnitKind.SENTRY)) {
            assertFalse(ResearchEffects.powderAttack(kind), kind + " no usa pólvora");
        }
        assertFalse(ResearchEffects.powderAttack(null));
    }

    @Test
    void improvedPowderAddsBoundedTenPercentOnlyToPowderDamage() {
        assertEquals(20F, ResearchEffects.powderDamage(20F, UnitKind.GRENADIER, false), 1e-6);
        assertEquals(22F, ResearchEffects.powderDamage(20F, UnitKind.GRENADIER, true), 1e-6);
        assertEquals(9.9F, ResearchEffects.powderDamage(9F, UnitKind.RIFLE, true), 1e-5);
        assertEquals(20F, ResearchEffects.powderDamage(20F, UnitKind.MILITIA, true), 1e-6);
        assertEquals(20F, ResearchEffects.powderDamage(20F, UnitKind.TESLA, true), 1e-6);
        assertEquals(0F, ResearchEffects.powderDamage(0F, UnitKind.GRENADIER, true), 1e-6);
        assertEquals(0F, ResearchEffects.powderDamage(-5F, UnitKind.GRENADIER, true), 1e-6);
        float boosted = ResearchEffects.powderDamage(100F, UnitKind.MORTAR, true);
        assertTrue(boosted <= 100F * (100 + ResearchEffects.IMPROVED_POWDER_BONUS_PERCENT) / 100F + 1e-5);

        assertEquals(6F, ResearchEffects.powderDefenseDamage(6F, false), 1e-6);
        assertEquals(6.6F, ResearchEffects.powderDefenseDamage(6F, true), 1e-5);
        assertEquals(0F, ResearchEffects.powderDefenseDamage(0F, true), 1e-6);
    }

    @Test
    void descriptionIsInSpanishAndOnlyForTheNewEffects() {
        String logistics = ResearchEffects.description(Research.CAMPAIGN_LOGISTICS);
        String powder = ResearchEffects.description(Research.IMPROVED_POWDER);
        assertTrue(logistics.contains("mantenimiento"));
        assertTrue(logistics.contains("10"));
        assertTrue(powder.contains("pólvora"));
        assertTrue(powder.contains("10"));
        assertNull(ResearchEffects.description(Research.GUNPOWDER));
        assertNull(ResearchEffects.description(Research.RIFLES));
    }
}
