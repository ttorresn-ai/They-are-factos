package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class EconomySimTest {
    private static final int N = Economy.Resource.values().length;
    private static final int WOOD = Economy.Resource.WOOD.ordinal();
    private static final int STONE = Economy.Resource.STONE.ordinal();
    private static final int FOOD = Economy.Resource.FOOD.ordinal();
    private static final int GOLD = Economy.Resource.GOLD.ordinal();

    private static Economy.Unit unit(BuildingType type, int level) {
        return new Economy.Unit(type, level, new int[N]);
    }

    @Test
    void investmentCostFollowsBuildingAndUpgradeRules() {
        int[] house1 = EconomySim.investmentCost(BuildingType.HOUSE, 1);
        assertEquals(40, house1[WOOD]);
        assertEquals(20, house1[STONE]);
        assertEquals(20, house1[FOOD]);
        int[] house3 = EconomySim.investmentCost(BuildingType.HOUSE, 3);
        assertEquals(160, house3[WOOD]); // 40 + 40 + 80
        assertEquals(80, house3[STONE]);
        assertEquals(80, house3[FOOD]);

        int[] hall1 = EconomySim.investmentCost(BuildingType.TOWN_HALL, 1);
        assertEquals(0, hall1[WOOD]);
        int[] hall3 = EconomySim.investmentCost(BuildingType.TOWN_HALL, 3);
        assertEquals(300, hall3[WOOD]); // 100 + 200
        assertEquals(300, hall3[STONE]);

        int[] bank1 = EconomySim.investmentCost(BuildingType.BANK, 1);
        assertEquals(80, bank1[WOOD]);
        assertEquals(120, bank1[STONE]);
        assertEquals(100, bank1[GOLD]);
        int[] bank2 = EconomySim.investmentCost(BuildingType.BANK, 2);
        assertEquals(160, bank2[WOOD]);
        assertEquals(100, bank2[GOLD]); // el oro solo se paga al construir
    }

    @Test
    void initialGuardWithoutHousingGoesBrokeEveryDay() {
        List<Economy.Unit> hall = List.of(unit(BuildingType.TOWN_HALL, 1));
        EconomySim.Simulation sim = EconomySim.simulate(hall, 0, EconomySim.START_STOCK,
                EconomySim.GUARD_UPKEEP, 3, 0);
        assertEquals(3, sim.unpaidDays());
        assertEquals(0, sim.days().get(0).income());
        assertEquals(EconomySim.GUARD_UPKEEP, sim.days().get(0).totalExpenses());
        assertEquals(0, sim.finalStock()[GOLD]);
    }

    @Test
    void oneTentCoversTheInitialUpkeep() {
        List<Economy.Unit> units = List.of(unit(BuildingType.TOWN_HALL, 1), unit(BuildingType.TENT, 1));
        EconomySim.Simulation sim = EconomySim.simulate(units, 0, EconomySim.START_STOCK,
                EconomySim.GUARD_UPKEEP, 3, 2);
        assertEquals(0, sim.unpaidDays());
        assertEquals(30, sim.days().get(0).income()); // 2 residentes en el Ayuntamiento a 15 oro
        assertEquals(66, sim.finalStock()[GOLD]); // 3 días x (30 - 8)
    }

    @Test
    void producerPaybackMatchesCycleMath() {
        EconomySim.Payback sawmill = EconomySim.producerPayback(BuildingType.SAWMILL, 1);
        assertEquals(70, sawmill.costValue());
        assertEquals(40, sawmill.dailyOutput()[WOOD]); // 2 madera/ciclo x 20 ciclos
        assertEquals(20, sawmill.dailyNetValue()); // menos 20 de mantenimiento
        assertEquals(70.0 / 20.0, sawmill.days(), 1e-9);

        EconomySim.Payback quarry = EconomySim.producerPayback(BuildingType.QUARRY, 1);
        assertEquals(60, quarry.costValue());
        assertEquals(40, quarry.dailyOutput()[STONE]); // (80/40) x 20
        assertEquals(20, quarry.dailyNetValue());
        assertEquals(60.0 / 20.0, quarry.days(), 1e-9);

        // La producción del simulador coincide con un ciclo real de Economy.
        Economy.Report report = Economy.cycle(List.of(new Economy.Unit(BuildingType.SAWMILL, 1,
                EconomySim.standardTerrain())), 4, new int[N], false);
        assertEquals(EconomySim.producerDailyOutput(BuildingType.SAWMILL, 1)[WOOD],
                report.output().get(0)[WOOD] * EconomySim.CYCLES_PER_DAY);
    }

    @Test
    void allProducersPayBackBetweenThreeAndFifteenDays() {
        for (BuildingType type : BuildingType.values()) {
            if (!Economy.isProducer(type)) continue;
            for (int level = 1; level <= BuildingType.MAX_LEVEL; level++) {
                EconomySim.Payback p = EconomySim.producerPayback(type, level);
                String id = type + " nivel " + level;
                assertTrue(p.dailyNetValue() > 0, id + " no genera valor neto");
                assertTrue(p.days() >= 3.0, id + " se paga en " + p.days() + " días (< 3)");
                assertTrue(p.days() <= 15.0, id + " tarda " + p.days() + " días (> 15)");
            }
        }
    }

    @Test
    void housingAndBankPaybackUseGoldIncome() {
        EconomySim.Payback tent = EconomySim.housingPayback(BuildingType.TENT, 1);
        assertEquals(25, tent.costValue());
        assertEquals(30, tent.dailyNetValue());
        assertEquals(25.0 / 30.0, tent.days(), 1e-9);

        EconomySim.Payback apartments = EconomySim.housingPayback(BuildingType.APARTMENTS, 1);
        assertEquals(210, apartments.costValue());
        assertEquals(400, apartments.dailyNetValue());
        assertEquals(210.0 / 400.0, apartments.days(), 1e-9);

        EconomySim.Payback bank = EconomySim.bankPayback(1);
        assertEquals(300, bank.costValue()); // 80 madera + 120 piedra + 100 oro
        assertEquals(130, bank.dailyNetValue()); // 150 - 20 de mantenimiento
        assertEquals(300.0 / 130.0, bank.days(), 1e-9);
    }

    @Test
    void marketUpgradeScalesBonusInsteadOfBeingDominated() {
        List<Economy.Unit> level1 = List.of(unit(BuildingType.HOUSE, 1), unit(BuildingType.HOUSE, 1),
                unit(BuildingType.HOUSE, 1), unit(BuildingType.HOUSE, 1), unit(BuildingType.HOUSE, 1),
                unit(BuildingType.MARKET, 1));
        List<Economy.Unit> level2 = List.of(unit(BuildingType.HOUSE, 1), unit(BuildingType.HOUSE, 1),
                unit(BuildingType.HOUSE, 1), unit(BuildingType.HOUSE, 1), unit(BuildingType.HOUSE, 1),
                unit(BuildingType.MARKET, 2));
        Economy.Report a = Economy.cycle(level1, 20, new int[N], false);
        Economy.Report b = Economy.cycle(level2, 20, new int[N], false);
        assertEquals(750, a.income()); // 600 de impuestos + 25 %
        assertEquals(900, b.income()); // 600 de impuestos + 50 %
        assertEquals(a.expenses() * 2, b.expenses());

        EconomySim.Payback p1 = EconomySim.marketPayback(1, 700);
        EconomySim.Payback p2 = EconomySim.marketPayback(2, 700);
        EconomySim.Payback p3 = EconomySim.marketPayback(3, 700);
        assertTrue(p2.dailyOutput()[GOLD] > p1.dailyOutput()[GOLD]);
        assertEquals(p1.days(), p2.days(), 1e-9); // subir a nivel 2 no empeora el retorno
        assertTrue(p3.days() > p1.days()); // nivel 3 ya rinde menos por oro invertido
    }

    @Test
    void policiesAreDeterministicAndApartmentRushLeadsGold() {
        EconomySim.Policy apts = new EconomySim.Policy("apts", List.of(BuildingType.APARTMENTS,
                BuildingType.APARTMENTS, BuildingType.BANK));
        EconomySim.PolicyResult first = EconomySim.runPolicy(apts, 5, EconomySim.START_STOCK);
        EconomySim.PolicyResult second = EconomySim.runPolicy(apts, 5, EconomySim.START_STOCK);
        assertEquals(first.goldByDay(), second.goldByDay());
        assertEquals(first.finalStock()[GOLD], second.finalStock()[GOLD]);

        EconomySim.PolicyResult tents = EconomySim.runPolicy(
                new EconomySim.Policy("tents", java.util.Collections.nCopies(10, BuildingType.TENT)),
                5, EconomySim.START_STOCK);
        EconomySim.PolicyResult houses = EconomySim.runPolicy(
                new EconomySim.Policy("houses", java.util.Collections.nCopies(5, BuildingType.HOUSE)),
                5, EconomySim.START_STOCK);
        assertTrue(first.finalStock()[GOLD] > houses.finalStock()[GOLD]);
        assertTrue(houses.finalStock()[GOLD] > tents.finalStock()[GOLD]);
        assertEquals(EconomySim.START_STOCK[WOOD] - 200, tents.finalStock()[WOOD]);
        assertEquals(EconomySim.START_STOCK[FOOD] - 50, tents.finalStock()[FOOD]);
        assertEquals(EconomySim.START_STOCK[STONE], tents.finalStock()[STONE]);
        assertEquals(1460, tents.finalStock()[GOLD]); // 5 días x (300 - 8)
    }

    @Test
    void noHousingPolicyStaysUnpaid() {
        EconomySim.PolicyResult r = EconomySim.runPolicy(
                new EconomySim.Policy("nada", List.of()), 4, EconomySim.START_STOCK);
        assertEquals(4, r.unpaidDays());
        assertEquals(0, r.finalPopulation());
        assertEquals(0, r.finalStock()[GOLD]);
        assertFalse(r.goldByDay().stream().anyMatch(g -> g > 0));
        assertTrue(r.built().isEmpty());
    }
}
