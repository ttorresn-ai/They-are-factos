package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class EconomyTest {
    private static int[] terrain(Economy.Terrain kind, int amount) {
        int[] t = new int[Economy.Terrain.values().length];
        t[kind.ordinal()] = amount;
        return t;
    }

    @Test
    void producerOnlyWorksWithEnoughWorkers() {
        List<Economy.Unit> units = List.of(new Economy.Unit(BuildingType.SAWMILL, 1,
                terrain(Economy.Terrain.TREE, 30)));
        Economy.Report staffed = Economy.cycle(units, 4, new int[8], false);
        assertTrue(staffed.staffed()[0]);
        assertEquals(18, staffed.output().get(0)[Economy.Resource.WOOD.ordinal()]); // 30 árboles / 30 x 18
        assertEquals(4, staffed.jobs());
        assertEquals(20, staffed.expenses());

        Economy.Report empty = Economy.cycle(units, 3, new int[8], false);
        assertFalse(empty.staffed()[0]);
        assertEquals(0, empty.output().get(0)[Economy.Resource.WOOD.ordinal()]);
        assertEquals(0, empty.expenses());
    }

    @Test
    void housesPayTaxesByResidentsAndMarketIncreasesThem() {
        List<Economy.Unit> houses = List.of(new Economy.Unit(BuildingType.HOUSE, 1, new int[9]),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        Economy.Report plain = Economy.cycle(houses, 7, new int[8], false);
        assertEquals(210, plain.income());
        assertEquals(0, plain.expenses());

        List<Economy.Unit> withMarket = List.of(new Economy.Unit(BuildingType.HOUSE, 1, new int[9]),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]),
                new Economy.Unit(BuildingType.MARKET, 1, new int[9]));
        Economy.Report boosted = Economy.cycle(withMarket, 8, new int[8], false);
        assertEquals(300, boosted.income());
        assertEquals(30, boosted.expenses());
    }

    @Test
    void settlementNeverLeavesNegativeGoldAndFlagsUnpaid() {
        int[] stock = new int[8];
        stock[Economy.Resource.GOLD.ordinal()] = 100;
        List<Economy.Unit> units = List.of(new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        Economy.Report report = Economy.cycle(units, 4, stock, false);
        Economy.Settlement paid = Economy.settle(100, report);
        assertEquals(220, paid.gold());
        assertFalse(paid.unpaid());

        Economy.Report expensive = Economy.cycle(List.of(new Economy.Unit(BuildingType.WAR_LAB, 1, new int[9])),
                10, stock, false);
        Economy.Settlement broke = Economy.settle(10, expensive);
        assertEquals(0, broke.gold());
        assertTrue(broke.unpaid());
    }

    @Test
    void applyClampsToStorageExceptGoldAndNeverDropsBelowZero() {
        int[] stock = new int[8];
        int[] net = new int[8];
        stock[Economy.Resource.WOOD.ordinal()] = 90;
        net[Economy.Resource.WOOD.ordinal()] = 30;
        stock[Economy.Resource.STONE.ordinal()] = 10;
        net[Economy.Resource.STONE.ordinal()] = -50;
        stock[Economy.Resource.GOLD.ordinal()] = 1000;
        net[Economy.Resource.GOLD.ordinal()] = 50;
        Economy.apply(stock, net, 100);
        assertEquals(100, stock[Economy.Resource.WOOD.ordinal()]);
        assertEquals(0, stock[Economy.Resource.STONE.ordinal()]);
        assertEquals(1050, stock[Economy.Resource.GOLD.ordinal()]);
    }

    @Test
    void coalPlantConsumesFuelAndStopsWithoutIt() {
        List<Economy.Unit> plant = List.of(new Economy.Unit(BuildingType.COAL_PLANT, 1, new int[9]));
        int[] coal = new int[8];
        coal[Economy.Resource.COAL.ordinal()] = 10;
        Economy.Report running = Economy.cycle(plant, 8, coal, false);
        assertTrue(running.staffed()[0]);
        assertEquals(-5, running.net()[Economy.Resource.COAL.ordinal()]);

        coal[Economy.Resource.COAL.ordinal()] = 4;
        Economy.Report starved = Economy.cycle(plant, 8, coal, false);
        assertFalse(starved.staffed()[0]);
        assertEquals(0, starved.net()[Economy.Resource.COAL.ordinal()]);
    }

    @Test
    void brokeDayHalvesProduction() {
        List<Economy.Unit> units = List.of(new Economy.Unit(BuildingType.SAWMILL, 1,
                terrain(Economy.Terrain.TREE, 60)));
        int[] stock = new int[8];
        assertEquals(36, Economy.cycle(units, 4, stock, false).net()[Economy.Resource.WOOD.ordinal()]);
        assertEquals(18, Economy.cycle(units, 4, stock, true).net()[Economy.Resource.WOOD.ordinal()]);
    }

    @Test
    void housingTaxScalesWithResidentsNotWithLevelRate() {
        assertEquals(120, Economy.tax(BuildingType.HOUSE, 1, 4));
        assertEquals(240, Economy.tax(BuildingType.HOUSE, 2, 8)); // 2x residentes, no 3x
        assertEquals(360, Economy.tax(BuildingType.HOUSE, 3, 12));
        assertEquals(800, Economy.tax(BuildingType.APARTMENTS, 2, 20));
    }

    @Test
    void marketBonusScalesWithMarketLevel() {
        List<Economy.Unit> houses = List.of(new Economy.Unit(BuildingType.HOUSE, 1, new int[9]),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]), new Economy.Unit(BuildingType.HOUSE, 1, new int[9]),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]), new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        int[] pop = new int[8];
        Economy.Report base = Economy.cycle(houses, 20, pop, false);
        assertEquals(600, base.income());
        for (int level = 1; level <= 3; level++) {
            List<Economy.Unit> withMarket = new java.util.ArrayList<>(houses);
            withMarket.add(new Economy.Unit(BuildingType.MARKET, level, new int[9]));
            Economy.Report report = Economy.cycle(withMarket, 20, pop, false);
            assertEquals(600 * (100 + 25 * level) / 100, report.income());
            assertEquals(30 * level, report.expenses());
        }
    }

    @Test
    void mineLevelsScaleOreOutput() {
        int[] terrain = new int[Economy.Terrain.values().length];
        terrain[Economy.Terrain.IRON.ordinal()] = 12;
        terrain[Economy.Terrain.COAL.ordinal()] = 12;
        List<Economy.Unit> lvl2Mine = List.of(new Economy.Unit(BuildingType.MINE, 2, terrain));
        Economy.Report report = Economy.cycle(lvl2Mine, 6, new int[8], false);
        assertTrue(report.staffed()[0]);
        assertEquals(36, report.output().get(0)[Economy.Resource.IRON.ordinal()]); // 18 base x 200 %
        assertEquals(36, report.output().get(0)[Economy.Resource.COAL.ordinal()]);
        assertEquals(0, report.output().get(0)[Economy.Resource.DIAMOND.ordinal()]);
        assertEquals(120, report.expenses()); // mina nivel 2: 60 x 2
    }

    @Test
    void fewTreesOrRocksAlreadyProduce() {
        assertEquals(6, Economy.baseOutput(BuildingType.SAWMILL, terrain(Economy.Terrain.TREE, 10))
                [Economy.Resource.WOOD.ordinal()]);
        assertEquals(4, Economy.baseOutput(BuildingType.QUARRY, terrain(Economy.Terrain.ROCK, 10))
                [Economy.Resource.STONE.ordinal()]);
    }
}
