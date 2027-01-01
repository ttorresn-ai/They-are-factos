package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HitosTest {
    private static Hitos.Snapshot empty() {
        return new Hitos.Snapshot(0, 0, false, false, 0, false, 0, false, false, false, 0);
    }

    @Test
    void catalogHasTwelveValidMilestonesWithBoundedRewards() {
        Hitos.Hito[] all = Hitos.Hito.values();
        assertEquals(12, all.length);
        Set<String> labels = new HashSet<>();
        int totalReward = 0;
        for (Hitos.Hito h : all) {
            assertTrue(labels.add(h.label), "etiqueta repetida: " + h.label);
            assertFalse(h.label.isBlank());
            assertFalse(h.description.isBlank());
            int[] reward = h.reward();
            assertEquals(Economy.Resource.values().length, reward.length);
            int sum = 0;
            for (int n : reward) {
                assertTrue(n >= 0, h + " tiene recompensa negativa");
                sum += n;
            }
            assertTrue(sum > 0, h + " debe dar alguna recompensa");
            assertTrue(sum <= Hitos.MAX_REWARD_PER_MILESTONE, h + " da una recompensa demasiado grande");
            totalReward += sum;
            // La recompensa devuelta es una copia: modificarla no altera el catálogo.
            int original = reward[0];
            reward[0] = 999_999;
            assertEquals(original, h.reward()[0]);
        }
        assertTrue(totalReward <= 1800, "el total de los 12 hitos debe seguir siendo pequeño");
        assertEquals(all.length, Hitos.count(Hitos.allMask()));
        assertEquals(0, Hitos.count(0));
    }

    @Test
    void unlockIsIdempotentAndRewardsOnlyOnce() {
        Hitos.Progreso p = new Hitos.Progreso();
        int[] stock = new int[Economy.Resource.values().length];
        Hitos.Hito h = Hitos.Hito.FIRST_HOUSE;
        int[] reward = h.reward();

        assertFalse(p.has(h));
        assertTrue(p.unlock(h, stock, 1000));
        assertTrue(p.has(h));
        assertEquals(1, Hitos.count(p.mask()));
        for (int i = 0; i < stock.length; i++) assertEquals(reward[i], stock[i]);

        int[] afterFirst = stock.clone();
        assertFalse(p.unlock(h, stock, 1000));
        assertFalse(p.unlock(h));
        assertEquals(1, Hitos.count(p.mask()));
        for (int i = 0; i < stock.length; i++) assertEquals(afterFirst[i], stock[i]);
    }

    @Test
    void rewardsRespectStorageCapExceptGold() {
        int cap = 100;
        int len = Economy.Resource.values().length;
        int[] stock = new int[len];

        // Primer nido: +100 madera, +50 piedra, +50 comida; el almacén al 60 de 100 solo admite 40 de madera.
        stock[Economy.Resource.WOOD.ordinal()] = 60;
        Hitos.Progreso p = new Hitos.Progreso();
        assertTrue(p.unlock(Hitos.Hito.FIRST_NEST_DESTROYED, stock, cap));
        assertEquals(100, stock[Economy.Resource.WOOD.ordinal()]);
        assertEquals(50, stock[Economy.Resource.STONE.ordinal()]);
        assertEquals(50, stock[Economy.Resource.FOOD.ordinal()]);

        // Primera investigación: +50 oro y +40 madera; el oro no tiene tope de almacén.
        int[] stock2 = new int[len];
        stock2[Economy.Resource.WOOD.ordinal()] = 90;
        assertTrue(p.unlock(Hitos.Hito.FIRST_RESEARCH, stock2, cap));
        assertEquals(100, stock2[Economy.Resource.WOOD.ordinal()]);
        assertEquals(50, stock2[Economy.Resource.GOLD.ordinal()]);
    }

    @Test
    void loadAndSaveAreCompatibleWithOldAndCorruptSaves() {
        Hitos.Progreso old = new Hitos.Progreso(0);
        assertEquals(0, Hitos.count(old.mask()));
        assertFalse(old.has(Hitos.Hito.FIRST_HOUSE));

        Hitos.Progreso p = new Hitos.Progreso();
        assertTrue(p.unlock(Hitos.Hito.FIRST_HOUSE));
        assertTrue(p.unlock(Hitos.Hito.TROOPS_25));
        long saved = p.save();
        Hitos.Progreso loaded = new Hitos.Progreso(saved);
        assertTrue(loaded.has(Hitos.Hito.FIRST_HOUSE));
        assertTrue(loaded.has(Hitos.Hito.TROOPS_25));
        assertFalse(loaded.has(Hitos.Hito.FIRST_LABORATORY));
        assertEquals(saved, loaded.save());
        assertEquals(2, Hitos.count(loaded.mask()));

        loaded.load(0);
        assertEquals(0, loaded.mask());
        assertEquals(Hitos.allMask(), Hitos.clean(~0L), "se descartan los bits fuera del catálogo");
        assertEquals(0, new Hitos.Progreso(1L << 63).mask());
    }

    @Test
    void snapshotUnlocksEachMilestoneAndThresholds() {
        assertTrue(Hitos.cumplidos(empty()).isEmpty());

        assertTrue(Hitos.cumple(Hitos.Hito.FIRST_HOUSE, new Hitos.Snapshot(1, 0, false, false, 0, false, 0,
                false, false, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.FIRST_LABORATORY, new Hitos.Snapshot(0, 1, false, false, 0, false, 0,
                false, false, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.FIRST_RESEARCH, new Hitos.Snapshot(0, 0, true, false, 0, false, 0,
                false, false, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.FIRST_HORDE_CONTAINED, new Hitos.Snapshot(0, 0, false, true, 0, false,
                0, false, false, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.FIRST_VEHICLE, new Hitos.Snapshot(0, 0, false, false, 0, true, 0,
                false, false, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.FIRST_NEST_DESTROYED, new Hitos.Snapshot(0, 0, false, false, 0, false,
                1, false, false, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.BANK_BUILT, new Hitos.Snapshot(0, 0, false, false, 0, false, 0,
                true, false, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.WALL_COMPLETED, new Hitos.Snapshot(0, 0, false, false, 0, false, 0,
                false, true, false, 0)));
        assertTrue(Hitos.cumple(Hitos.Hito.FIRST_HEAVY_MACHINE, new Hitos.Snapshot(0, 0, false, false, 0, false, 0,
                false, false, true, 0)));

        Hitos.Snapshot nine = new Hitos.Snapshot(0, 0, false, false, 9, false, 0, false, false, false, 0);
        assertFalse(Hitos.cumple(Hitos.Hito.TROOPS_10, nine));
        Hitos.Snapshot ten = new Hitos.Snapshot(0, 0, false, false, 10, false, 0, false, false, false, 0);
        assertTrue(Hitos.cumple(Hitos.Hito.TROOPS_10, ten));
        assertFalse(Hitos.cumple(Hitos.Hito.TROOPS_25, ten));
        Hitos.Snapshot twentyFive = new Hitos.Snapshot(0, 0, false, false, 25, false, 0, false, false, false, 0);
        assertTrue(Hitos.cumple(Hitos.Hito.TROOPS_10, twentyFive));
        assertTrue(Hitos.cumple(Hitos.Hito.TROOPS_25, twentyFive));

        Hitos.Snapshot nineteen = new Hitos.Snapshot(0, 0, false, false, 0, false, 0, false, false, false,
                Hitos.DAYS_FOR_SURVIVAL - 1);
        assertFalse(Hitos.cumple(Hitos.Hito.DAYS_20, nineteen));
        Hitos.Snapshot twenty = new Hitos.Snapshot(0, 0, false, false, 0, false, 0, false, false, false,
                Hitos.DAYS_FOR_SURVIVAL);
        assertTrue(Hitos.cumple(Hitos.Hito.DAYS_20, twenty));

        Hitos.Snapshot all = new Hitos.Snapshot(1, 1, true, true, 25, true, 1, true, true, true,
                Hitos.DAYS_FOR_SURVIVAL);
        List<Hitos.Hito> unlocked = Hitos.cumplidos(all);
        assertEquals(Hitos.Hito.values().length, unlocked.size());
        assertEquals(unlocked.size(), unlocked.stream().distinct().count());
    }

    @Test
    void announcementsAndHeavyMachinesStayInSpanish() {
        for (Hitos.Hito h : Hitos.Hito.values()) {
            String text = Hitos.announce(h);
            assertTrue(text.contains("Hito"), text);
            assertTrue(text.contains(h.label), text);
            assertTrue(text.contains("Recompensa"), text);
            assertFalse(Hitos.rewardText(h).isBlank());
        }
        assertTrue(Hitos.esMaquinaPesada(BuildingType.TANK_FACTORY));
        assertTrue(Hitos.esMaquinaPesada(BuildingType.ARTILLERY_PARK));
        assertTrue(Hitos.esMaquinaPesada(BuildingType.TESLA_SPIRE));
        assertFalse(Hitos.esMaquinaPesada(BuildingType.HOUSE));
        assertFalse(Hitos.esMaquinaPesada(BuildingType.FARM));
        assertFalse(Hitos.esMaquinaPesada(BuildingType.WALL));
        assertFalse(Hitos.esMaquinaPesada(null));
        assertNotEquals("", Hitos.rewardText(Hitos.Hito.FIRST_HOUSE));
    }
}
