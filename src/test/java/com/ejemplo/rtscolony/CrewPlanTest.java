package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class CrewPlanTest {
    @Test
    void crewSizeDependsOnLotSide() {
        assertEquals(4, CrewPlan.size(15));
        assertEquals(4, CrewPlan.size(16));
        assertEquals(6, CrewPlan.size(17));
        assertEquals(6, CrewPlan.size(30));
    }

    @Test
    void assignsNearestFreeCivilianFirstAndSkipsFarOnes() {
        List<CrewPlan.Spot> free = List.of(
                new CrewPlan.Spot(1, 0),
                new CrewPlan.Spot(100, 0),
                new CrewPlan.Spot(2, 0));
        List<CrewPlan.Site> sites = List.of(new CrewPlan.Site(new CrewPlan.Spot(0, 0), 2, 0));
        int[] assigned = CrewPlan.assign(free, sites);
        assertArrayEquals(new int[] {0, -1, 0}, assigned);
    }

    @Test
    void respectsExistingCrewAndFillsSitesInTurns() {
        List<CrewPlan.Spot> free = List.of(
                new CrewPlan.Spot(0, 0),
                new CrewPlan.Spot(1, 0),
                new CrewPlan.Spot(2, 0),
                new CrewPlan.Spot(3, 0));
        List<CrewPlan.Site> sites = List.of(
                new CrewPlan.Site(new CrewPlan.Spot(0, 0), 4, 3),
                new CrewPlan.Site(new CrewPlan.Spot(0, 0), 4, 0),
                new CrewPlan.Site(new CrewPlan.Spot(0, 0), 4, 4));
        int[] assigned = CrewPlan.assign(free, sites);
        assertArrayEquals(new int[] {0, 1, 1, 1}, assigned);
    }
}
