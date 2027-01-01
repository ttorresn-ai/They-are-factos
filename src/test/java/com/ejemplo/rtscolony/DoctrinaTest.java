package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T29: doctrina de colonia, tres estilos excluyentes, efectos y compatibilidad de guardado. */
class DoctrinaTest {
    private static int[] terrain(Economy.Terrain kind, int amount) {
        int[] t = new int[Economy.Terrain.values().length];
        t[kind.ordinal()] = amount;
        return t;
    }

    @Test
    void threeExclusiveDoctrinesAndDefaultNone() {
        int selectable = 0;
        Set<Doctrina> seen = new HashSet<>();
        for (Doctrina d : Doctrina.values()) {
            assertTrue(seen.add(d), "sin duplicados");
            if (d.chosen()) selectable++;
        }
        assertEquals(3, selectable, "solo hay tres doctrinas elegibles");
        assertFalse(Doctrina.NINGUNA.chosen(), "el valor por defecto no es una doctrina activa");
        for (Doctrina d : List.of(Doctrina.INDUSTRIAL, Doctrina.MILITAR, Doctrina.CIENTIFICA)) {
            assertTrue(d.chosen());
            assertNotNull(d.label);
            assertNotNull(d.description);
            assertFalse(d.label.isBlank() || d.description.isBlank());
            assertFalse(d.label.equals(Doctrina.NINGUNA.label));
        }
    }

    @Test
    void savedValueIsTolerantAndOldGamesStayWithoutDoctrine() {
        assertEquals(Doctrina.NINGUNA, Doctrina.saved(null));
        assertEquals(Doctrina.NINGUNA, Doctrina.saved(""));
        assertEquals(Doctrina.NINGUNA, Doctrina.saved("   "));
        assertEquals(Doctrina.NINGUNA, Doctrina.saved("DESCONOCIDA"));
        for (Doctrina d : Doctrina.values()) {
            assertEquals(d, Doctrina.saved(d.name()), "ida y vuelta de guardado: " + d);
        }
        assertEquals(Doctrina.INDUSTRIAL, Doctrina.of("industrial"));
        assertEquals(Doctrina.MILITAR, Doctrina.of("MILITAR"));
        assertEquals(Doctrina.CIENTIFICA, Doctrina.of("Científica"));
        assertNull(Doctrina.of("ninguna"));
        assertNull(Doctrina.of("otra"));
        assertNull(Doctrina.of(null));
        assertEquals(0, Doctrina.changeCost(Doctrina.NINGUNA));
        assertEquals(Doctrina.CHANGE_COST_GOLD, Doctrina.changeCost(Doctrina.INDUSTRIAL));
        assertTrue(Doctrina.CHANGE_COST_GOLD > 0);
    }

    @Test
    void industrialBoostsResourceProductionOnly() {
        assertEquals(0, Doctrina.production(0, Doctrina.INDUSTRIAL));
        assertEquals(11, Doctrina.production(10, Doctrina.INDUSTRIAL));
        assertEquals(22, Doctrina.production(20, Doctrina.INDUSTRIAL));
        assertEquals(10, Doctrina.production(10, Doctrina.NINGUNA));
        assertEquals(10, Doctrina.production(10, Doctrina.MILITAR));
        assertEquals(10, Doctrina.production(10, Doctrina.CIENTIFICA));

        List<Economy.Unit> units = List.of(
                new Economy.Unit(BuildingType.SAWMILL, 1, terrain(Economy.Terrain.TREE, 300)),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        Economy.Report base = Economy.cycle(units, 4, new int[8], false);
        Economy.Report none = Economy.cycle(units, 4, new int[8], false, false, Doctrina.NINGUNA);
        Economy.Report industrial = Economy.cycle(units, 4, new int[8], false, false, Doctrina.INDUSTRIAL);
        Economy.Report military = Economy.cycle(units, 4, new int[8], false, false, Doctrina.MILITAR);
        Economy.Report scientific = Economy.cycle(units, 4, new int[8], false, false, Doctrina.CIENTIFICA);
        int wood = Economy.Resource.WOOD.ordinal();
        assertEquals(180, base.output().get(0)[wood]);
        assertEquals(base.output().get(0)[wood], none.output().get(0)[wood], "el valor por defecto no cambia nada");
        assertEquals(198, industrial.output().get(0)[wood]);
        assertEquals(180, military.output().get(0)[wood]);
        assertEquals(180, scientific.output().get(0)[wood]);
        assertEquals(base.expenses(), industrial.expenses());
        assertEquals(base.income(), industrial.income());
        assertTrue(industrial.net()[wood] > base.net()[wood]);
    }

    @Test
    void militaryDiscountsArmyUpkeepOnly() {
        assertEquals(0, Doctrina.armyUpkeep(0, Doctrina.MILITAR));
        assertEquals(0, Doctrina.armyUpkeep(-10, Doctrina.MILITAR));
        assertEquals(90, Doctrina.armyUpkeep(100, Doctrina.MILITAR));
        assertEquals(32, Doctrina.armyUpkeep(35, Doctrina.MILITAR)); // 31,5 -> 32
        assertEquals(1, Doctrina.armyUpkeep(1, Doctrina.MILITAR));   // nunca queda gratis
        assertEquals(100, Doctrina.armyUpkeep(100, Doctrina.NINGUNA));
        assertEquals(100, Doctrina.armyUpkeep(100, Doctrina.INDUSTRIAL));
        assertEquals(100, Doctrina.armyUpkeep(100, Doctrina.CIENTIFICA));
        for (int cost = 1; cost <= 500; cost++) {
            int discounted = Doctrina.armyUpkeep(cost, Doctrina.MILITAR);
            assertTrue(discounted > 0 && discounted <= cost);
            assertTrue(discounted >= cost - cost / 10 - 1);
        }
        // Se apila de forma acotada con Logística de campaña, sin volverse gratis.
        assertEquals(81, Doctrina.armyUpkeep(ResearchEffects.armyUpkeep(100, true), Doctrina.MILITAR));
    }

    @Test
    void scientificCutsResearchTimeFifteenPercentAndStacksWithSchool() {
        assertEquals(6000, Doctrina.requiredStudyPoints(60, Doctrina.NINGUNA));
        assertEquals(6000, Doctrina.requiredStudyPoints(60, Doctrina.INDUSTRIAL));
        assertEquals(5100, Doctrina.requiredStudyPoints(60, Doctrina.CIENTIFICA));
        assertEquals(0, Doctrina.requiredStudyPoints(0, Doctrina.CIENTIFICA));

        int base = 60;
        int seconds = 0;
        int points = 0;
        while (!Doctrina.studyDone(points, base, Doctrina.CIENTIFICA)) {
            points = Doctrina.advanceStudy(points, base, 0, Doctrina.CIENTIFICA);
            seconds++;
        }
        assertEquals(51, seconds, "60 s de investigación con -15 % de tiempo = 51 s");
        assertTrue(Doctrina.studyDone(5100, base, Doctrina.CIENTIFICA));
        assertFalse(Doctrina.studyDone(5099, base, Doctrina.CIENTIFICA));

        int withSchool = 0;
        int schoolSeconds = 0;
        while (!Doctrina.studyDone(withSchool, base, Doctrina.CIENTIFICA)) {
            withSchool = Doctrina.advanceStudy(withSchool, base, 60, Doctrina.CIENTIFICA);
            schoolSeconds++;
        }
        int schoolOnly = Services.effectiveSeconds(base, 60);
        assertTrue(schoolSeconds < schoolOnly, "la doctrina Científica acelera también con Escuela");
        assertEquals(32, schoolSeconds);

        // Una doctrina solo aplica su propio efecto.
        assertEquals(100, Doctrina.advanceStudy(0, 60, 0, Doctrina.CIENTIFICA));
        assertEquals(6000, Doctrina.requiredStudyPoints(60, Doctrina.MILITAR));
    }
}
