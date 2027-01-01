package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T35: formaciones tácticas, rutas de patrulla entre puntos y retaguardia puros. */
class OrdenesTest {
    private static final int TANK = UnitKind.TANK, MELEE = UnitKind.MELEE_LINE, FIRE = UnitKind.FIRE_LINE,
            RANGED = UnitKind.RANGED, SUPPORT = UnitKind.SUPPORT;

    @Test
    void formationsCatalogMatchesArmyAndIsSpanish() {
        assertEquals(Ordenes.FORMACIONES, Ordenes.ETIQUETAS.length);
        assertEquals(7, Ordenes.FORMACIONES);
        assertEquals("Bloque", Ordenes.etiqueta(Ordenes.BLOCK));
        assertEquals("Línea", Ordenes.etiqueta(Ordenes.LINE));
        assertEquals("Columna", Ordenes.etiqueta(Ordenes.COLUMN));
        assertEquals("Dispersa", Ordenes.etiqueta(Ordenes.SPREAD));
        assertEquals("Cuña", Ordenes.etiqueta(Ordenes.WEDGE));
        assertEquals("Círculo", Ordenes.etiqueta(Ordenes.CIRCLE));
        assertEquals("Táctica", Ordenes.etiqueta(Ordenes.TACTICAL));
        // Un valor inválido del paquete cae en Táctica sin romper el cálculo.
        assertEquals("Táctica", Ordenes.etiqueta(99));
        assertEquals(0, Ordenes.formacion(Ordenes.LINE, new int[0], new double[0], null).length);
        assertEquals(Ordenes.TACTICAL, Ordenes.normalizar(-1));
        assertEquals(Ordenes.BLOCK, Ordenes.normalizar(Ordenes.BLOCK));
    }

    @Test
    void lineAndColumnAndSpreadKeepTheirGeometry() {
        int[] roles = {MELEE, MELEE, MELEE, MELEE, MELEE, MELEE};
        double[] ranges = new double[6];
        Ordenes.Puesto[] line = Ordenes.formacion(Ordenes.LINE, roles, ranges, null);
        assertEquals(6, line.length);
        for (Ordenes.Puesto p : line) assertEquals(0, p.fondo(), 1e-9, "la línea tiene una sola fila");
        double min = line[0].lateral(), max = line[0].lateral();
        for (Ordenes.Puesto p : line) {
            min = Math.min(min, p.lateral());
            max = Math.max(max, p.lateral());
        }
        assertTrue(max - min > 1, "la línea se extiende a lo ancho");
        assertEquals(0, (min + max) / 2, 1e-9, "la línea queda centrada");

        Ordenes.Puesto[] column = Ordenes.formacion(Ordenes.COLUMN, roles, ranges, null);
        assertEquals(2, Math.round(column[1].lateral() - column[0].lateral()), "columna de 2 de frente");
        assertEquals(2, column[2].fondo(), 1e-9, "la tercera unidad abre la segunda fila");
        assertEquals(0, column[0].fondo(), 1e-9, "la primera fila va en el frente");

        Ordenes.Puesto[] block = Ordenes.formacion(Ordenes.BLOCK, roles, ranges, null);
        Ordenes.Puesto[] spread = Ordenes.formacion(Ordenes.SPREAD, roles, ranges, null);
        assertTrue(Math.abs(spread[1].lateral() - spread[0].lateral())
                > Math.abs(block[1].lateral() - block[0].lateral()), "dispersa abre más el hueco");
        assertEquals(2, block[1].lateral() - block[0].lateral(), 1e-9, "bloque usa 2 de hueco");
        assertEquals(4, spread[1].lateral() - spread[0].lateral(), 1e-9, "dispersa usa 4 de hueco");
    }

    @Test
    void wedgeHasPointInFrontAndCircleIsRound() {
        int[] roles = {MELEE, MELEE, MELEE, MELEE, MELEE, MELEE};
        double[] ranges = new double[6];
        Ordenes.Puesto[] wedge = Ordenes.formacion(Ordenes.WEDGE, roles, ranges, null);
        assertEquals(0, wedge[0].lateral(), 1e-9, "la punta va al centro");
        assertEquals(0, wedge[0].fondo(), 1e-9, "la punta va delante");
        assertEquals(1, Math.round(wedge[2].fondo() / 2), "la segunda fila queda un paso detrás");
        assertTrue(wedge[1].lateral() < 0 && wedge[2].lateral() > 0, "la cuña se abre a ambos lados");

        Ordenes.Puesto[] circle = Ordenes.formacion(Ordenes.CIRCLE, roles, ranges, null);
        double radius = Math.hypot(circle[0].lateral(), circle[0].fondo());
        assertTrue(radius >= 2);
        for (Ordenes.Puesto p : circle) {
            assertEquals(radius, Math.hypot(p.lateral(), p.fondo()), 1e-6, "todos a la misma distancia");
        }
    }

    @Test
    void tacticalOrdersRolesFrontToBackAndRearguardGoesFurtherBack() {
        int[] roles = {SUPPORT, RANGED, FIRE, MELEE, TANK};
        double[] ranges = {10, 20, 30, 2, 3};
        Ordenes.Puesto[] out = Ordenes.formacion(Ordenes.TACTICAL, roles, ranges, null);
        // Se conserva el índice de entrada: tanque delante, apoyo al fondo.
        assertTrue(out[4].fondo() < out[3].fondo(), "tanque delante de cuerpo a cuerpo");
        assertTrue(out[3].fondo() < out[2].fondo(), "cuerpo a cuerpo delante de línea de fuego");
        assertTrue(out[2].fondo() < out[1].fondo(), "línea de fuego delante de distancia");
        assertTrue(out[1].fondo() < out[0].fondo(), "distancia delante de apoyo");

        boolean[] rearguard = {true, false, false, false, false};
        Ordenes.Puesto[] withRear = Ordenes.formacion(Ordenes.TACTICAL, roles, ranges, rearguard);
        assertEquals(out[0].fondo() + Ordenes.RETAGUARDIA_FONDO, withRear[0].fondo(), 1e-9);
        assertEquals(out[4].fondo(), withRear[4].fondo(), 1e-9, "el resto no se mueve");
        assertTrue(withRear[0].retaguardia());
        assertFalse(withRear[2].retaguardia());
    }

    @Test
    void rearGuardHoldsGroundAndOnlyChasesForcedTargets() {
        assertTrue(Ordenes.mantienePuesto(true, true, false));
        assertFalse(Ordenes.mantienePuesto(true, true, true), "un blanco fijado manda");
        assertFalse(Ordenes.mantienePuesto(true, false, false), "marchando no se atrinchera");
        assertFalse(Ordenes.mantienePuesto(false, true, false), "sin retaguardia maniobra normal");
        assertFalse(Ordenes.puedePerseguir(true, false));
        assertTrue(Ordenes.puedePerseguir(true, true));
        assertTrue(Ordenes.puedePerseguir(false, false));
    }

    @Test
    void patrolRouteGoesThroughAllCheckpointsAndBack() {
        RutaPatrulla.Punto origen = new RutaPatrulla.Punto(0, 64, 0);
        RutaPatrulla.Punto a = new RutaPatrulla.Punto(10, 64, 0);
        RutaPatrulla.Punto b = new RutaPatrulla.Punto(10, 64, 10);
        RutaPatrulla.Punto c = new RutaPatrulla.Punto(20, 64, 10);
        RutaPatrulla ruta = RutaPatrulla.crear(origen, List.of(a, b, c));
        assertEquals(4, ruta.puntos().size());
        assertEquals(1, ruta.indice());
        assertEquals(a, ruta.actual());

        RutaPatrulla r = ruta.avanzar();
        assertEquals(b, r.actual());
        r = r.avanzar();
        assertEquals(c, r.actual());
        r = r.avanzar(); // vuelve por b
        assertEquals(b, r.actual());
        assertEquals(-1, r.sentido());
        r = r.avanzar();
        assertEquals(a, r.actual());
        r = r.avanzar();
        assertEquals(origen, r.actual());
        r = r.avanzar(); // vuelve a empezar la ida
        assertEquals(a, r.actual());
        assertEquals(1, r.sentido());
    }

    @Test
    void patrolRouteToleratesDuplicatesOldSavesAndExtraCheckpoints() {
        RutaPatrulla.Punto origen = new RutaPatrulla.Punto(0, 64, 0);
        RutaPatrulla.Punto a = new RutaPatrulla.Punto(10, 64, 0);
        RutaPatrulla ruta = RutaPatrulla.crear(origen, List.of(origen, a, a));
        assertEquals(2, ruta.puntos().size(), "sin duplicados consecutivos");
        assertEquals(a, ruta.actual());

        RutaPatrulla added = ruta.conPunto(new RutaPatrulla.Punto(20, 64, 5));
        assertEquals(3, added.puntos().size());
        assertEquals(ruta.actual(), added.actual(), "añadir no cambia el tramo en curso");
        assertSame(added, added.conPunto(new RutaPatrulla.Punto(20, 64, 5)), "repetido no crece");
        RutaPatrulla one = RutaPatrulla.crear(origen, List.of());
        assertEquals(1, one.puntos().size());
        assertSame(one, one.avanzar(), "un solo punto no recorre nada");

        List<RutaPatrulla.Punto> many = new java.util.ArrayList<>();
        for (int i = 0; i < 40; i++) many.add(new RutaPatrulla.Punto(i + 1, 64, 0));
        RutaPatrulla capped = RutaPatrulla.crear(origen, many);
        assertEquals(RutaPatrulla.MAX_PUNTOS, capped.puntos().size());
        assertSame(capped, capped.conPunto(new RutaPatrulla.Punto(99, 64, 99)));

        assertNull(RutaPatrulla.desdeGuardado(List.of(), 0, 1));
        RutaPatrulla saved = RutaPatrulla.desdeGuardado(List.of(origen, a), 99, -7);
        assertEquals(1, saved.indice());
        assertEquals(-1, saved.sentido());
        RutaPatrulla old = RutaPatrulla.crear(origen, List.of(a));
        RutaPatrulla loaded = RutaPatrulla.desdeGuardado(old.puntos(), old.indice(), old.sentido());
        assertEquals(old.actual(), loaded.actual());
        assertEquals(old.sentido(), loaded.sentido());
    }
}
