package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FronteraDotsTest {
    /** Referencia: el recorrido lineal original de FronteraDots.move. */
    private static int bruteNearest(double[] xs, double[] zs, double x, double z, double range, double[] out) {
        double best = range * range;
        int bestIndex = -1;
        for (int i = 0; i < xs.length; i++) {
            double dx = xs[i] - x, dz = zs[i] - z, dist = dx * dx + dz * dz;
            if (dist < best) {
                best = dist;
                bestIndex = i;
                if (out != null && out.length >= 3) {
                    out[0] = dx;
                    out[1] = dz;
                    out[2] = dist;
                }
            }
        }
        return bestIndex;
    }

    @Test
    void spatialIndexMatchesLinearSearch() {
        DotsIndex index = new DotsIndex(24, 16); // capacidad pequeña para ejercitar el crecimiento
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            // Determinista, con coordenadas negativas y cruces de celda.
            double x = ((i * 37) % 211) - 105.5;
            double z = ((i * 53) % 197) - 98.25;
            points.add(new double[] {x, z});
            assertEquals(i, index.add(x, z));
        }
        double[] xs = points.stream().mapToDouble(p -> p[0]).toArray();
        double[] zs = points.stream().mapToDouble(p -> p[1]).toArray();
        for (int q = 0; q < 120; q++) {
            double x = ((q * 29) % 180) - 90.0;
            double z = ((q * 41) % 170) - 85.0;
            for (double range : new double[] {0.5, 5, 24, 40}) {
                double[] got = new double[3];
                double[] expected = new double[3];
                int gotIndex = index.nearest(x, z, range, got);
                int expectedIndex = bruteNearest(xs, zs, x, z, range, expected);
                assertEquals(expectedIndex, gotIndex, "índice en consulta " + q + " r=" + range);
                if (expectedIndex >= 0) {
                    assertEquals(expected[0], got[0], 1e-12);
                    assertEquals(expected[1], got[1], 1e-12);
                    assertEquals(expected[2], got[2], 1e-12);
                }
            }
        }
    }

    @Test
    void spatialIndexKeepsFirstIndexOnTieAndStrictRange() {
        DotsIndex index = new DotsIndex(16);
        index.add(3, 0);  // índice 0
        index.add(-3, 0); // índice 1: misma distancia
        index.add(10, 0); // índice 2
        double[] out = new double[3];
        assertEquals(0, index.nearest(0, 0, 10, out));
        assertEquals(3, out[0], 1e-12);
        // Distancia exactamente igual al radio no entra (comparación estricta).
        assertEquals(-1, index.nearest(0, 0, 3, out));
        assertEquals(0, index.nearest(0, 0, 3.0001, out));
        // Lejos de todo devuelve -1.
        assertEquals(-1, index.nearest(1000, 1000, 24, out));
    }

    @Test
    void spatialIndexCanBeClearedAndReused() {
        DotsIndex index = new DotsIndex(24);
        index.add(1, 1);
        index.add(2, 2);
        assertEquals(2, index.size());
        index.clear();
        assertEquals(0, index.size());
        assertEquals(-1, index.nearest(1, 1, 10, new double[3]));
        index.add(5, 5);
        assertEquals(1, index.size());
        assertEquals(0, index.nearest(5, 5, 1, new double[3]));
    }

    @Test
    void spawnBudgetRespectsPerSecondAndRoom() {
        assertEquals(40, DotsRules.spawnBudget(40, 100));
        assertEquals(25, DotsRules.spawnBudget(40, 25));
        assertEquals(0, DotsRules.spawnBudget(40, 0));
        assertEquals(0, DotsRules.spawnBudget(40, -5));
        assertEquals(0, DotsRules.spawnBudget(0, 100));
    }

    @Test
    void spawnBudgetIsDeterministicPerSecond() {
        int perSecond = 40;
        int room = 100;
        int spawned = 0;
        int[] perTick = new int[5];
        for (int tick = 0; tick < perTick.length; tick++) {
            int budget = DotsRules.spawnBudget(perSecond, room);
            perTick[tick] = budget;
            room -= budget;
            spawned += budget;
            assertTrue(budget >= 0 && budget <= perSecond);
        }
        assertEquals(40, perTick[0]);
        assertEquals(40, perTick[1]);
        assertEquals(20, perTick[2]);
        assertEquals(0, perTick[3]);
        assertEquals(0, perTick[4]);
        assertEquals(100, spawned);
        assertEquals(0, room);
    }

    @Test
    void capacityAndLookLimitsAreRespected() {
        assertTrue(DotsRules.canAdd(19999, 20000));
        assertFalse(DotsRules.canAdd(20000, 20000));
        assertFalse(DotsRules.canAdd(20001, 20000));
        assertEquals(10, DotsRules.remainingCapacity(19990, 20000));
        assertEquals(0, DotsRules.remainingCapacity(20000, 20000));
        assertEquals(0, DotsRules.remainingCapacity(25000, 20000));

        assertEquals(4, DotsRules.lookSize(60, 3));
        assertEquals(4, DotsRules.lookSize(20, 8));
        assertEquals(3, DotsRules.lookSize(25, 3));
        assertEquals(3, DotsRules.lookSize(20, 4.5));
        assertEquals(2, DotsRules.lookSize(20, 3));
    }
}
