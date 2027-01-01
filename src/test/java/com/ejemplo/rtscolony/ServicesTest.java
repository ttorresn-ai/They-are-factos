package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ServicesTest {
    @Test
    void schoolBonusScalesWithLevelAndNeedsWorkers() {
        assertEquals(0, Services.schoolBonus(1, false));
        assertEquals(0, Services.schoolBonus(3, false));
        assertEquals(20, Services.schoolBonus(1, true));
        assertEquals(40, Services.schoolBonus(2, true));
        assertEquals(60, Services.schoolBonus(3, true));
        assertEquals(Services.SCHOOL_BONUS_MAX, Services.schoolBonus(9, true));
        assertEquals(0, Services.schoolBonus(0, true));
    }

    @Test
    void schoolAcceleratesResearchDeterministically() {
        int base = 60; // Pólvora: 60 s
        assertEquals(60, Services.effectiveSeconds(base, 0));
        assertEquals(50, Services.effectiveSeconds(base, 20));
        assertEquals(43, Services.effectiveSeconds(base, 40));
        assertEquals(38, Services.effectiveSeconds(base, 60));
        assertTrue(Services.effectiveSeconds(base, 60) < Services.effectiveSeconds(base, 40));
        assertTrue(Services.effectiveSeconds(base, 40) < Services.effectiveSeconds(base, 20));

        int points = 0;
        int seconds = 0;
        while (!Services.studyDone(points, base)) {
            points = Services.advanceStudy(points, base, 60);
            seconds++;
        }
        assertEquals(Services.effectiveSeconds(base, 60), seconds);
        assertEquals(base * Services.STUDY_POINTS_PER_SECOND, points);
    }

    @Test
    void oldResearchSaveMigratesWithoutLosingProgress() {
        assertEquals(0, Services.migrateStudyPoints(0));
        assertEquals(700, Services.migrateStudyPoints(7));
        assertEquals(7, Services.studiedSeconds(Services.migrateStudyPoints(7)));
        assertFalse(Services.studyDone(Services.migrateStudyPoints(7), 60));

        int done = Services.advanceStudy(60 * Services.STUDY_POINTS_PER_SECOND, 60, 0);
        assertEquals(60 * Services.STUDY_POINTS_PER_SECOND, done);
        assertTrue(Services.studyDone(done, 60));
    }

    @Test
    void hospitalHealScalesWithLevelAndNeedsWorkers() {
        assertEquals(0, Services.hospitalHeal(1, false));
        assertEquals(0, Services.hospitalHeal(3, false));
        assertEquals(1, Services.hospitalHeal(1, true));
        assertEquals(2, Services.hospitalHeal(2, true));
        assertEquals(3, Services.hospitalHeal(3, true));
        assertEquals(0, Services.hospitalHeal(0, true));
        assertEquals(3, Services.hospitalHeal(9, true));
        // Cada nivel cura más por minuto: 12, 24 y 36 de vida con el latido de 5 s.
        assertTrue(Services.hospitalHeal(2, true) * 60 / Services.HOSPITAL_PERIOD_SECONDS
                > Services.hospitalHeal(1, true) * 60 / Services.HOSPITAL_PERIOD_SECONDS);
    }

    @Test
    void schoolAndHospitalRequireWorkersInEconomy() {
        assertEquals(Services.SCHOOL_JOBS, Economy.jobs(BuildingType.SCHOOL));
        assertEquals(Services.HOSPITAL_JOBS, Economy.jobs(BuildingType.HOSPITAL));
        assertTrue(Services.SCHOOL_JOBS > 0 && Services.HOSPITAL_JOBS > 0);

        List<Economy.Unit> school = List.of(new Economy.Unit(BuildingType.SCHOOL, 1, new int[9]));
        Economy.Report staffed = Economy.cycle(school, Services.SCHOOL_JOBS, new int[8], false);
        assertTrue(staffed.staffed()[0]);
        assertEquals(50, staffed.expenses());
        Economy.Report empty = Economy.cycle(school, Services.SCHOOL_JOBS - 1, new int[8], false);
        assertFalse(empty.staffed()[0]);
        assertEquals(0, empty.expenses());

        List<Economy.Unit> hospital = List.of(new Economy.Unit(BuildingType.HOSPITAL, 1, new int[9]));
        assertTrue(Economy.cycle(hospital, Services.HOSPITAL_JOBS, new int[8], false).staffed()[0]);
        assertFalse(Economy.cycle(hospital, Services.HOSPITAL_JOBS - 1, new int[8], false).staffed()[0]);
    }
}
