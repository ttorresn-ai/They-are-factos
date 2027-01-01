package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Verifica que cada plantilla que usa BuildingType existe en los recursos (y su variante infectada). */
class RecursosVisualesTest {
    private static final String DIR = "/data/rtscolony/structure/";
    private static final String[] ARMS = {"n", "s", "e", "w", "ns", "ne", "nw", "se", "sw", "ew",
            "nse", "nsw", "new", "sew", "nsew"};

    private static void exists(String file) {
        assertNotNull(RecursosVisualesTest.class.getResourceAsStream(DIR + file + ".nbt"),
                "falta la plantilla " + file + ".nbt");
    }

    @Test
    void todasLasPlantillasDeEdificiosExisten() {
        int checked = 0;
        for (BuildingType type : BuildingType.values()) {
            if (type.template == null || type.isDesign()) continue;
            if (type.isPole()) {
                exists(type.template);
                checked++;
            } else if (type == BuildingType.SHELTER || type == BuildingType.BUNKER) {
                exists(type.template);
                checked++;
            } else if (type == BuildingType.RUNWAY) {
                exists("pista_ew_1");
                exists("pista_ns_1");
                checked += 2;
            } else if (type == BuildingType.WALL) {
                for (int level = 1; level <= BuildingType.MAX_LEVEL; level++) {
                    for (String arms : ARMS) {
                        exists("muralla_" + arms + "_" + level);
                        exists("muralla_" + arms + "_" + level + "_inf");
                        checked += 2;
                    }
                }
            } else if (type == BuildingType.GATE) {
                for (int level = 1; level <= BuildingType.MAX_LEVEL; level++) {
                    for (String axis : new String[] {"ns", "ew"}) {
                        exists("puerta_" + axis + "_" + level);
                        exists("puerta_" + axis + "_" + level + "_inf");
                        checked += 2;
                    }
                }
            } else if (type == BuildingType.HOUSE) {
                for (int style = 0; style < BuildingType.HOUSE_STYLES; style++) {
                    for (int level = 1; level <= BuildingType.MAX_LEVEL; level++) {
                        exists("casa_" + style + "_" + level);
                        exists("casa_" + style + "_" + level + "_inf");
                        checked += 2;
                    }
                }
            } else {
                for (int level = 1; level <= BuildingType.MAX_LEVEL; level++) {
                    exists(type.template + "_" + level);
                    exists(type.template + "_" + level + "_inf");
                    checked += 2;
                }
            }
        }
        assertTrue(checked > 300, "se esperaban cientos de plantillas verificadas, van " + checked);
    }
}
