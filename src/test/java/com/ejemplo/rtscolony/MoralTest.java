package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T36: fórmula de moral, efectos de producción/defensa, deserciones y compatibilidad. */
class MoralTest {
    private static int[] terrain(Economy.Terrain kind, int amount) {
        int[] t = new int[Economy.Terrain.values().length];
        t[kind.ordinal()] = amount;
        return t;
    }

    private static Moral.Factores base() {
        return new Moral.Factores(15, 10, 0, 0, 0, false, 3, 2, 0);
    }

    @Test
    void neutralDefaultsAndNormalizationAreSafe() {
        assertEquals(60, Moral.NEUTRAL);
        assertEquals(Moral.NEUTRAL, Moral.objetivo(null));
        assertEquals(0, Moral.normalizar(-50));
        assertEquals(100, Moral.normalizar(250));
        assertEquals(60, Moral.normalizar(Moral.NEUTRAL));
        assertEquals(Moral.NEUTRAL, Moral.actualizar(Moral.NEUTRAL, Moral.NEUTRAL));
        assertFalse(Moral.estadoCompleto(100).isBlank());
        assertTrue(Moral.estadoCompleto(60).contains("60/100"));
        assertTrue(Moral.estadoCompleto(10).contains("crisis"));
        assertTrue(Moral.estadoCompleto(90).contains("Euforia"));
        assertEquals("sin cambios", Moral.efectos(Moral.NEUTRAL));
        assertTrue(Moral.efectos(90).contains("producción"));
        assertTrue(Moral.efectos(90).contains("defensa"));
    }

    @Test
    void hungerCasualtiesHordesBlackoutAndDamagedBuildingsLowerTarget() {
        int normal = Moral.objetivo(base());
        int hungry = Moral.objetivo(new Moral.Factores(0, 10, 0, 0, 0, false, 3, 2, 0));
        int scarce = Moral.objetivo(new Moral.Factores(4, 10, 0, 0, 0, false, 3, 2, 0));
        int fed = Moral.objetivo(new Moral.Factores(30, 10, 0, 0, 0, false, 3, 2, 0));
        assertTrue(hungry < scarce && scarce < normal, "el hambre baja la moral de forma escalonada");
        assertTrue(fed > normal, "la despensa holgada sube un poco la moral");

        int casualties = Moral.objetivo(new Moral.Factores(15, 10, 2, 3, 0, false, 3, 2, 0));
        int soldiersOnly = Moral.objetivo(new Moral.Factores(15, 10, 2, 0, 0, false, 3, 2, 0));
        int civilsOnly = Moral.objetivo(new Moral.Factores(15, 10, 0, 3, 0, false, 3, 2, 0));
        assertTrue(casualties < normal);
        assertTrue(soldiersOnly < normal);
        assertTrue(civilsOnly < soldiersOnly, "las bajas civiles pesan más que las de soldados");

        int horde = Moral.objetivo(new Moral.Factores(15, 10, 0, 0, 2, false, 3, 2, 0));
        assertTrue(horde < normal, "las hordas recientes pesan en la moral");

        int dark = Moral.objetivo(new Moral.Factores(15, 10, 0, 0, 0, true, 3, 2, 0));
        int noLights = Moral.objetivo(new Moral.Factores(15, 10, 0, 0, 0, false, 0, 2, 0));
        assertTrue(dark < noLights && noLights < normal, "el apagón y la falta de luces bajan la moral");

        int damaged = Moral.objetivo(new Moral.Factores(15, 10, 0, 0, 0, false, 3, 2, 2));
        int healthy = Moral.objetivo(new Moral.Factores(15, 10, 0, 0, 0, false, 3, 5, 0));
        assertTrue(damaged < normal && healthy > normal, "los edificios públicos sanos suman y los dañados restan");
        assertEquals(0, Moral.objetivo(new Moral.Factores(0, 50, 20, 50, 20, true, 0, 0, 20)));
        int max = Moral.objetivo(new Moral.Factores(100, 2, 0, 0, 0, false, 99, 99, 0));
        assertTrue(max >= Moral.UMBRAL_EUFORIA && max <= Moral.MAX, "la euforia es alcanzable sin pasar de 100");
    }

    @Test
    void moraleMovesGraduallyTowardsTarget() {
        assertEquals(61, Moral.actualizar(60, 80));
        assertEquals(59, Moral.actualizar(60, 20));
        assertEquals(70, Moral.actualizar(60, 70, 50), "no se pasa del objetivo");
        assertEquals(60, Moral.actualizar(60, 70, 0), "paso cero no cambia");
        int value = 60;
        for (int i = 0; i < 100; i++) value = Moral.actualizar(value, 20);
        assertEquals(20, value);
    }

    @Test
    void productionAndDefenseBonusesAreMonotonicAndBounded() {
        assertTrue(Moral.produccionPercent(10) < Moral.produccionPercent(20));
        assertTrue(Moral.produccionPercent(20) < Moral.produccionPercent(29));
        assertTrue(Moral.produccionPercent(29) < Moral.produccionPercent(50));
        assertEquals(100, Moral.produccionPercent(60));
        assertTrue(Moral.produccionPercent(90) > Moral.produccionPercent(75));
        assertTrue(Moral.produccionPercent(75) > 100);
        assertTrue(Moral.defensaPercent(10) < Moral.defensaPercent(20));
        assertEquals(100, Moral.defensaPercent(60));
        assertTrue(Moral.defensaPercent(90) > Moral.defensaPercent(75));
        assertTrue(Moral.defensaPercent(75) > 100);

        assertEquals(10, Moral.rendimiento(10, 60));
        assertTrue(Moral.rendimiento(10, 90) > 10);
        assertTrue(Moral.rendimiento(10, 10) < 10);
        assertEquals(0, Moral.rendimiento(0, 90));
        assertEquals(10F, Moral.defensa(10F, 60), 1e-6);
        assertTrue(Moral.defensa(10F, 90) > 10F);
        assertTrue(Moral.defensa(10F, 10) < 10F);
        assertEquals(0F, Moral.defensa(0F, 90), 1e-6);
    }

    @Test
    void economyAppliesMoralEfficiencyOnlyToProduction() {
        List<Economy.Unit> units = List.of(
                new Economy.Unit(BuildingType.SAWMILL, 1, terrain(Economy.Terrain.TREE, 300)),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        Economy.Report neutral = Economy.cycle(units, 4, new int[8], false, false,
                Doctrina.NINGUNA, Dificultad.NORMAL, Moral.NEUTRAL);
        Economy.Report high = Economy.cycle(units, 4, new int[8], false, false,
                Doctrina.NINGUNA, Dificultad.NORMAL, 90);
        Economy.Report low = Economy.cycle(units, 4, new int[8], false, false,
                Doctrina.NINGUNA, Dificultad.NORMAL, 10);
        Economy.Report legacy = Economy.cycle(units, 4, new int[8], false, false, Doctrina.NINGUNA);
        int wood = Economy.Resource.WOOD.ordinal();
        assertEquals(neutral.output().get(0)[wood], legacy.output().get(0)[wood],
                "las llamadas antiguas no cambian la producción");
        assertTrue(high.output().get(0)[wood] > neutral.output().get(0)[wood]);
        assertTrue(low.output().get(0)[wood] < neutral.output().get(0)[wood]);
        assertEquals(neutral.income(), high.income());
        assertEquals(neutral.expenses(), low.expenses());
    }

    @Test
    void desertionOnlyHappensInLowMoraleAndIsBounded() {
        assertEquals(0, Moral.desertores(60, 10));
        assertEquals(0, Moral.desertores(21, 10));
        assertEquals(1, Moral.desertores(20, 10));
        assertEquals(2, Moral.desertores(10, 10));
        assertEquals(0, Moral.desertores(0, 0));
        assertEquals(1, Moral.desertores(0, 1));
    }

    @Test
    void publicBuildingsCatalogMatchesCivicServices() {
        assertTrue(Moral.esPublico(BuildingType.TOWN_HALL));
        assertTrue(Moral.esPublico(BuildingType.SCHOOL));
        assertTrue(Moral.esPublico(BuildingType.HOSPITAL));
        assertTrue(Moral.esPublico(BuildingType.POLICE));
        assertTrue(Moral.esPublico(BuildingType.FIRE));
        assertTrue(Moral.esPublico(BuildingType.PARK));
        assertFalse(Moral.esPublico(null));
        assertFalse(Moral.esPublico(BuildingType.HOUSE));
        assertFalse(Moral.esPublico(BuildingType.SAWMILL));
        assertFalse(Moral.esPublico(BuildingType.WALL));
    }
}
