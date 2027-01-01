package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T31: dificultad configurable, multiplicadores puros y compatibilidad con partidas antiguas. */
class DificultadTest {
    private static int[] terrain(Economy.Terrain kind, int amount) {
        int[] t = new int[Economy.Terrain.values().length];
        t[kind.ordinal()] = amount;
        return t;
    }

    @Test
    void threeDifficultiesDefaultNormalAndTolerantSavedValues() {
        assertEquals(3, Dificultad.values().length);
        assertEquals(Dificultad.NORMAL, Dificultad.saved(null));
        assertEquals(Dificultad.NORMAL, Dificultad.saved(""));
        assertEquals(Dificultad.NORMAL, Dificultad.saved("   "));
        assertEquals(Dificultad.NORMAL, Dificultad.saved("DESCONOCIDA"));
        for (Dificultad d : Dificultad.values()) {
            assertEquals(d, Dificultad.saved(d.name()), "ida y vuelta de guardado: " + d);
            assertNotNull(d.label);
            assertNotNull(d.description);
            assertTrue(!d.label.isBlank() && !d.description.isBlank());
            assertEquals(d, Dificultad.of(d.name().toLowerCase()), "nombre en minúsculas: " + d);
            assertEquals(d, Dificultad.of(d.label), "etiqueta: " + d);
        }
        assertEquals(Dificultad.FACIL, Dificultad.of("Fácil"));
        assertEquals(Dificultad.FACIL, Dificultad.of("FACIL"));
        assertEquals(Dificultad.FACIL, Dificultad.of("facil"));
        assertEquals(Dificultad.NORMAL, Dificultad.of("normal"));
        assertEquals(Dificultad.DESPIADADO, Dificultad.of("DESPIADADO"));
        assertNull(Dificultad.of("otra"));
        assertNull(Dificultad.of(null));
    }

    @Test
    void normalIsIdenticalToCurrentBehavior() {
        for (int base : new int[] {0, 1, 2, 15, 35, 100, 600, 6000}) {
            assertEquals(base, Dificultad.NORMAL.hordeSize(base), "tamaño " + base);
            assertEquals(base, Dificultad.NORMAL.noise(base), "ruido " + base);
            assertEquals(base, Dificultad.NORMAL.upkeep(base), "mantenimiento " + base);
            assertEquals(base, Dificultad.NORMAL.hordeInterval(base), "intervalo " + base);
            assertEquals(base, Dificultad.NORMAL.ruinLoot(base), "botín " + base);
        }
        assertEquals(100, Dificultad.NORMAL.hordeSizePercent);
        assertEquals(100, Dificultad.NORMAL.hordeFrequencyPercent);
        assertEquals(100, Dificultad.NORMAL.noisePercent);
        assertEquals(100, Dificultad.NORMAL.upkeepPercent);
        assertEquals(100, Dificultad.NORMAL.ruinLootPercent);

        List<Economy.Unit> units = List.of(
                new Economy.Unit(BuildingType.SAWMILL, 1, terrain(Economy.Terrain.TREE, 300)),
                new Economy.Unit(BuildingType.FARM, 1, terrain(Economy.Terrain.FERTILE, 300)),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        Economy.Report old = Economy.cycle(units, 10, new int[8], false, true, Doctrina.INDUSTRIAL);
        Economy.Report normal = Economy.cycle(units, 10, new int[8], false, true, Doctrina.INDUSTRIAL,
                Dificultad.NORMAL);
        assertEquals(old.expenses(), normal.expenses());
        assertEquals(old.income(), normal.income());
        assertArrayEquals(old.net(), normal.net());
        for (int i = 0; i < units.size(); i++) {
            assertArrayEquals(old.output().get(i), normal.output().get(i));
            assertEquals(old.costs()[i], normal.costs()[i]);
        }
        for (RuinKind kind : RuinKind.values()) {
            for (int height : new int[] {0, 12, 36}) {
                for (float danger : new float[] {0, 0.5F, 1}) {
                    assertArrayEquals(kind.loot(height, danger), kind.loot(height, danger, Dificultad.NORMAL),
                            kind + " h=" + height + " d=" + danger);
                }
            }
        }
    }

    @Test
    void easyReducesHordesUpkeepAndFrequencyButKeepsLoot() {
        assertEquals(85, Dificultad.FACIL.hordeSize(100));
        assertEquals(85, Dificultad.FACIL.upkeep(100));
        assertEquals(30, Dificultad.FACIL.upkeep(35)); // 29,75 -> 30
        assertEquals(1, Dificultad.FACIL.upkeep(1));   // nunca queda gratis
        assertEquals(0, Dificultad.FACIL.upkeep(0));
        assertEquals(0, Dificultad.FACIL.upkeep(-5));
        assertEquals(100, Dificultad.FACIL.noise(100));
        assertEquals(100, Dificultad.FACIL.ruinLoot(100));
        assertTrue(Dificultad.FACIL.hordeInterval(6000) > Dificultad.NORMAL.hordeInterval(6000),
                "Fácil espacia más las hordas");
        for (int base = 1; base <= 500; base++) {
            int cost = Dificultad.FACIL.upkeep(base);
            assertTrue(cost > 0 && cost <= base, "mantenimiento acotado y positivo: " + base);
        }
    }

    @Test
    void ruthlessIncreasesHordesAndNoiseAndCutsRuinLoot() {
        assertEquals(125, Dificultad.DESPIADADO.hordeSize(100));
        assertEquals(125, Dificultad.DESPIADADO.noise(100));
        assertEquals(19, Dificultad.DESPIADADO.noise(15));
        assertEquals(100, Dificultad.DESPIADADO.upkeep(100));
        assertEquals(85, Dificultad.DESPIADADO.ruinLoot(100));
        assertEquals(0, Dificultad.DESPIADADO.ruinLoot(0));
        assertEquals(0, Dificultad.DESPIADADO.hordeSize(0));
        assertEquals(0, Dificultad.DESPIADADO.noise(0));
        assertTrue(Dificultad.DESPIADADO.hordeInterval(6000) < Dificultad.NORMAL.hordeInterval(6000),
                "Despiadado acerca las hordas");
        assertArrayEquals(new int[] {85, 0, 1}, Dificultad.DESPIADADO.ruinLoot(new int[] {100, 0, 1}));
    }

    @Test
    void multipliersAreMonotonicAcrossDifficulties() {
        for (int base = 1; base <= 1000; base++) {
            int sizeF = Dificultad.FACIL.hordeSize(base);
            int sizeN = Dificultad.NORMAL.hordeSize(base);
            int sizeD = Dificultad.DESPIADADO.hordeSize(base);
            assertTrue(sizeF <= sizeN && sizeN <= sizeD, "tamaño monótono: " + base);

            int upkeepF = Dificultad.FACIL.upkeep(base);
            int upkeepN = Dificultad.NORMAL.upkeep(base);
            int upkeepD = Dificultad.DESPIADADO.upkeep(base);
            assertTrue(upkeepF <= upkeepN && upkeepN <= upkeepD, "mantenimiento monótono: " + base);

            int noiseF = Dificultad.FACIL.noise(base);
            int noiseN = Dificultad.NORMAL.noise(base);
            int noiseD = Dificultad.DESPIADADO.noise(base);
            assertTrue(noiseF <= noiseN && noiseN <= noiseD, "ruido monótono: " + base);

            int lootF = Dificultad.FACIL.ruinLoot(base);
            int lootN = Dificultad.NORMAL.ruinLoot(base);
            int lootD = Dificultad.DESPIADADO.ruinLoot(base);
            assertTrue(lootD <= lootN && lootN <= lootF, "botín monótono (más difícil, menos botín): " + base);

            int intervalF = Dificultad.FACIL.hordeInterval(base);
            int intervalN = Dificultad.NORMAL.hordeInterval(base);
            int intervalD = Dificultad.DESPIADADO.hordeInterval(base);
            assertTrue(intervalF >= intervalN && intervalN >= intervalD, "intervalo monótono: " + base);
            assertTrue(intervalF > 0 && intervalN > 0 && intervalD > 0);
        }
    }

    @Test
    void economyAppliesMaintenanceDiscountOnlyOnEasy() {
        List<Economy.Unit> units = List.of(
                new Economy.Unit(BuildingType.SAWMILL, 1, terrain(Economy.Terrain.TREE, 300)),
                new Economy.Unit(BuildingType.FARM, 1, terrain(Economy.Terrain.FERTILE, 300)),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        Economy.Report normal = Economy.cycle(units, 20, new int[8], false, false, Doctrina.NINGUNA,
                Dificultad.NORMAL);
        Economy.Report easy = Economy.cycle(units, 20, new int[8], false, false, Doctrina.NINGUNA,
                Dificultad.FACIL);
        Economy.Report ruthless = Economy.cycle(units, 20, new int[8], false, false, Doctrina.NINGUNA,
                Dificultad.DESPIADADO);
        assertEquals(55, normal.expenses(), "20 de serrería + 35 de granja");
        assertEquals(47, easy.expenses(), "55 - 15 % = 46,75 -> 47");
        assertEquals(normal.expenses(), ruthless.expenses(), "Despiadado no toca el mantenimiento");
        assertEquals(normal.income(), easy.income());
        assertTrue(easy.net()[Economy.Resource.WOOD.ordinal()] == normal.net()[Economy.Resource.WOOD.ordinal()],
                "la dificultad no cambia la producción");
    }

    @Test
    void ruinKindAppliesRuthlessPenaltyAndKeepsEasyNormalLoot() {
        for (RuinKind kind : RuinKind.values()) {
            for (int height : new int[] {0, 12, 36}) {
                for (float danger : new float[] {0, 0.5F, 1}) {
                    int[] normal = kind.loot(height, danger, Dificultad.NORMAL);
                    int[] easy = kind.loot(height, danger, Dificultad.FACIL);
                    int[] ruthless = kind.loot(height, danger, Dificultad.DESPIADADO);
                    assertArrayEquals(normal, easy, kind + " en Fácil no cambia el botín");
                    for (int i = 0; i < normal.length; i++) {
                        assertTrue(ruthless[i] <= normal[i], kind + " botín no aumenta en Despiadado");
                        if (normal[i] == 0) {
                            assertEquals(0, ruthless[i], kind + " recurso ausente sigue en 0");
                        } else {
                            assertTrue(ruthless[i] > 0, kind + " recurso positivo no desaparece");
                            assertTrue(ruthless[i] >= normal[i] * 80 / 100, kind + " descuento acotado");
                        }
                    }
                }
            }
        }
        assertArrayEquals(new int[] {60, 153, 34, 153, 102, 51, 68, 2},
                RuinKind.EMERGENCY.loot(0, 0, Dificultad.DESPIADADO));
    }
}
