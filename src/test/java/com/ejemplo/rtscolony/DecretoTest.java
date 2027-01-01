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

/** T37: decretos cívicos del Ayuntamiento, efectos reales y compatibilidad de guardado. */
class DecretoTest {
    private static int[] terrain(Economy.Terrain kind, int amount) {
        int[] t = new int[Economy.Terrain.values().length];
        t[kind.ordinal()] = amount;
        return t;
    }

    @Test
    void hasThreeSelectableDecreesAndSafeDefault() {
        int selectable = 0;
        Set<Decreto> seen = new HashSet<>();
        for (Decreto d : Decreto.values()) {
            assertTrue(seen.add(d), "sin duplicados");
            if (d.chosen()) selectable++;
        }
        assertEquals(3, selectable);
        assertFalse(Decreto.NINGUNO.chosen());
        for (Decreto d : List.of(Decreto.RACIONES, Decreto.TOQUE_DE_QUEDA, Decreto.SERVICIO_CIVICO)) {
            assertTrue(d.chosen());
            assertNotNull(d.label);
            assertNotNull(d.description);
            assertFalse(d.label.isBlank() || d.description.isBlank());
        }
        assertEquals(Decreto.NINGUNO, Decreto.saved(null));
        assertEquals(Decreto.NINGUNO, Decreto.saved(""));
        assertEquals(Decreto.NINGUNO, Decreto.saved("NO_EXISTE"));
        for (Decreto d : Decreto.values()) assertEquals(d, Decreto.saved(d.name()));
    }

    @Test
    void parsesSpanishNamesAndChangeCost() {
        assertEquals(Decreto.RACIONES, Decreto.of("raciones"));
        assertEquals(Decreto.RACIONES, Decreto.of("RACIÓN"));
        assertEquals(Decreto.TOQUE_DE_QUEDA, Decreto.of("toque"));
        assertEquals(Decreto.TOQUE_DE_QUEDA, Decreto.of("Toque de queda"));
        assertEquals(Decreto.SERVICIO_CIVICO, Decreto.of("servicio"));
        assertEquals(Decreto.SERVICIO_CIVICO, Decreto.of("Servicio Cívico"));
        assertNull(Decreto.of("ninguno"));
        assertNull(Decreto.of("otro"));
        assertNull(Decreto.of(null));
        assertEquals(0, Decreto.changeCost(Decreto.NINGUNO));
        assertEquals(Decreto.CHANGE_COST_GOLD, Decreto.changeCost(Decreto.RACIONES));
        assertTrue(Decreto.CHANGE_COST_GOLD > 0);
    }

    @Test
    void rationingBoostsProductionAndLowersMoraleTarget() {
        assertEquals(0, Decreto.RACIONES.production(0));
        assertEquals(11, Decreto.RACIONES.production(10));
        assertEquals(22, Decreto.RACIONES.production(20));
        assertEquals(10, Decreto.NINGUNO.production(10));
        assertEquals(54, Decreto.RACIONES.moralTarget(60));
        assertEquals(0, Decreto.RACIONES.moralTarget(3));
        assertEquals(92, Decreto.RACIONES.moralTarget(98));

        List<Economy.Unit> units = List.of(
                new Economy.Unit(BuildingType.SAWMILL, 1, terrain(Economy.Terrain.TREE, 300)),
                new Economy.Unit(BuildingType.HOUSE, 1, new int[9]));
        Economy.Report base = Economy.cycle(units, 4, new int[8], false, false,
                Doctrina.NINGUNA, Dificultad.NORMAL, Moral.NEUTRAL);
        Economy.Report rationed = Economy.cycle(units, 4, new int[8], false, false,
                Doctrina.NINGUNA, Dificultad.NORMAL, Moral.NEUTRAL, Decreto.RACIONES);
        int wood = Economy.Resource.WOOD.ordinal();
        assertEquals(180, base.output().get(0)[wood]);
        assertEquals(194, rationed.output().get(0)[wood]);
        assertEquals(base.income(), rationed.income());
        assertEquals(base.expenses(), rationed.expenses());
    }

    @Test
    void serviceAndCurfewChangeResearchAndDesertion() {
        assertEquals(10, Decreto.SERVICIO_CIVICO.researchBonus());
        assertEquals(0, Decreto.NINGUNO.researchBonus());
        assertEquals(0, Decreto.RACIONES.researchBonus());
        assertEquals(10, Decreto.SERVICIO_CIVICO.production(10)); // 9,5 redondeado al alza
        assertEquals(19, Decreto.SERVICIO_CIVICO.production(20));
        assertEquals(29, Decreto.SERVICIO_CIVICO.production(30));
        assertEquals(1, Decreto.SERVICIO_CIVICO.production(1)); // nunca desaparece una producción positiva

        assertEquals(64, Decreto.TOQUE_DE_QUEDA.moralTarget(60));
        // Sin decreto se mantiene la regla de siempre.
        for (int morale = 0; morale <= 100; morale += 10) {
            assertEquals(Moral.desertores(morale, 10), Decreto.NINGUNO.deserters(morale, 10));
        }
        // Con toque de queda no hay deserciones por encima de la crisis y solo una en crisis extrema.
        assertEquals(0, Decreto.TOQUE_DE_QUEDA.deserters(30, 10));
        assertEquals(0, Decreto.TOQUE_DE_QUEDA.deserters(21, 10));
        assertEquals(0, Decreto.TOQUE_DE_QUEDA.deserters(15, 10));
        assertEquals(1, Decreto.TOQUE_DE_QUEDA.deserters(10, 10));
        assertEquals(1, Decreto.TOQUE_DE_QUEDA.deserters(0, 10));
        assertEquals(0, Decreto.TOQUE_DE_QUEDA.deserters(0, 0));
        assertEquals(2, Moral.desertores(10, 10));

        Economy.Report servicio = Economy.cycle(
                List.of(new Economy.Unit(BuildingType.MINE, 1, terrain(Economy.Terrain.IRON, 360))),
                6, new int[8], false, false, Doctrina.NINGUNA, Dificultad.NORMAL, Moral.NEUTRAL,
                Decreto.SERVICIO_CIVICO);
        assertEquals(513, servicio.output().get(0)[Economy.Resource.IRON.ordinal()]);
    }
}
