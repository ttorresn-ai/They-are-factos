package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T34: lógica pura de la interfaz de Misiones y Modo Historia, progreso, scroll y resumen. */
class MisionesTest {

    private static Historia.Estado estado(int dia, int casas, int productores, boolean fundada) {
        int[] stock = new int[Economy.Resource.values().length];
        return new Historia.Estado(dia, stock, 2, 4, casas, productores, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                dia, true, false, false, fundada);
    }

    private static Cronica.Entrada fundacion() {
        return new Cronica.Entrada(1, 6, "Colonia fundada: Ayuntamiento en 0, 64, 0");
    }

    private static Historia.Registro registroConPrimerCapitulo() {
        Historia.Registro r = new Historia.Registro();
        r.paso(estado(1, 0, 0, true), List.of(fundacion()), 42L);
        return r;
    }

    @Test
    void emptyViewIsSafeAndShowsNoMissions() {
        Misiones.Vista vacia = Misiones.vista(null, null);
        assertFalse(vacia.fundada());
        assertEquals(0, vacia.activas());
        assertEquals(Historia.MAX_ACTIVAS, vacia.activasMax());
        assertFalse(vacia.tieneArco());
        assertEquals("Sin hilo argumental activo", vacia.resumenArco());
        assertEquals("0/3 misiones activas", vacia.resumenActivas());
        assertEquals(0, vacia.recompensasPendientes());
        assertTrue(vacia.recompensasPendientesTexto().isEmpty());
        assertTrue(vacia.historialReciente(5).isEmpty());
        assertEquals("M", Misiones.etiquetaBoton(vacia));
        assertEquals("M", Misiones.etiquetaBoton(null));
        assertFalse(Misiones.resumenLineas(vacia).isEmpty());
        assertNull(Misiones.misionVista(null, estado(1, 0, 0, true)));
    }

    @Test
    void viewReflectsCurrentArcAndFirstChapterMission() {
        Historia.Registro r = registroConPrimerCapitulo();
        Historia.Estado e = estado(1, 0, 0, true);
        Misiones.Vista v = Misiones.vista(r, e);
        assertTrue(v.fundada());
        assertTrue(v.tieneArco());
        assertEquals(Historia.Arco.RECONSTRUCCION.label, v.arco());
        assertEquals(Historia.Arco.RECONSTRUCCION.premisa, v.premisa());
        assertEquals(Historia.Perfil.ALCALDE.label, v.consejero());
        assertEquals(0, v.capitulo());
        assertEquals(1, v.capituloMostrado());
        assertEquals(3, v.capitulos());
        assertEquals(0f, v.progresoArco(), 0.0001f);
        assertEquals(1, v.activas());
        assertEquals("M1", Misiones.etiquetaBoton(v));

        Misiones.MisionVista m = v.misiones().get(0);
        assertEquals("Un techo sobre las ruinas", m.titulo());
        assertEquals("Raíces de hormigón", m.origen());
        assertFalse(m.reactiva());
        assertEquals(1, m.id());
        assertEquals(0, m.actual());
        assertEquals(1, m.total());
        assertEquals(0f, m.fraccion(), 0.0001f);
        assertTrue(m.progreso().startsWith("0/1 "));
        assertTrue(m.recompensa().contains("madera"));
        assertTrue(m.tieneRecompensa());
        assertFalse(m.tienePlazo());
        assertEquals("Raíces de hormigón", m.origenTexto());
    }

    @Test
    void progressAndRewardsUpdateAndAreComparableForSync() {
        Historia.Registro r = registroConPrimerCapitulo();
        Misiones.Vista antes = Misiones.vista(r, estado(1, 0, 0, true));
        Misiones.Vista repetida = Misiones.vista(r, estado(1, 0, 0, true));
        assertEquals(antes, repetida, "la vista debe ser estable para no reenviar paquetes");

        Misiones.Vista despues = Misiones.vista(r, estado(1, 1, 0, true));
        assertNotEquals(antes, despues, "el avance de la misión cambia la vista");
        Misiones.MisionVista m = despues.misiones().get(0);
        assertEquals(1, m.actual());
        assertEquals(1f, m.fraccion(), 0.0001f);
        assertTrue(m.progreso().startsWith("1/1 "));
        assertEquals(1, despues.recompensasPendientes());
        assertEquals(1, despues.recompensasPendientesTexto().size());
        assertTrue(despues.recompensasPendientesTexto().get(0).contains(m.titulo()));

        List<String> lines = Misiones.resumenLineas(despues);
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).contains(Historia.Arco.RECONSTRUCCION.label));
        assertTrue(lines.get(1).contains("1/3"));
        assertTrue(lines.get(2).contains("Recompensas pendientes: 1"));
    }

    @Test
    void completedMissionAdvancesChapterCountersAndHistory() {
        Historia.Registro r = registroConPrimerCapitulo();
        r.paso(estado(2, 1, 0, true), List.of(), 42L);
        Misiones.Vista v = Misiones.vista(r, estado(2, 1, 0, true));
        assertEquals(1, v.completadas());
        assertEquals(0, v.fallidas());
        assertEquals(1, v.capitulo());
        assertEquals(2, v.capituloMostrado());
        assertTrue(v.progresoArco() > 0f && v.progresoArco() < 1f);
        assertEquals(1, v.activas(), "tras cerrar un capítulo empieza el siguiente");
        assertTrue(v.misiones().get(0).titulo().contains("despensa"));
        assertEquals(1, v.historial().size());
        List<String> recent = v.historialReciente(1);
        assertEquals(1, recent.size());
        assertTrue(recent.get(0).contains("Un techo sobre las ruinas"));
        assertTrue(v.historialReciente(0).isEmpty());
        assertTrue(v.historialReciente(99).size() == 1);
    }

    @Test
    void reactiveMissionIsMarkedAndShowsDeadline() {
        Historia.Registro r = registroConPrimerCapitulo();
        // Una horda anunciada crea una misión reactiva con plazo de 4 días.
        r.paso(estado(1, 0, 0, true),
                List.of(fundacion(), new Cronica.Entrada(1, 8, "Horda en marcha hacia la colonia")), 42L);
        Misiones.Vista v = Misiones.vista(r, estado(1, 0, 0, true));
        assertTrue(v.activas() >= 2);
        Misiones.MisionVista reactiva = v.misiones().stream().filter(Misiones.MisionVista::reactiva)
                .findFirst().orElse(null);
        assertTrue(reactiva != null, "debe existir una misión reactiva");
        assertEquals("Reactiva", reactiva.origenTexto());
        assertTrue(reactiva.tienePlazo());
        assertEquals(5, reactiva.diaLimite());
        assertFalse(reactiva.caducada());
        assertTrue(Misiones.vista(r, estado(6, 0, 0, true)).misiones().stream()
                .filter(Misiones.MisionVista::reactiva)
                .anyMatch(Misiones.MisionVista::caducada));
    }

    @Test
    void fractionScrollAndTextSanitizationAreClamped() {
        assertEquals(0f, Misiones.fraccion(0, 10), 0.0001f);
        assertEquals(0.5f, Misiones.fraccion(5, 10), 0.0001f);
        assertEquals(1f, Misiones.fraccion(20, 10), 0.0001f);
        assertEquals(0f, Misiones.fraccion(0, 0), 0.0001f);
        assertEquals(1f, Misiones.fraccion(5, 0), 0.0001f);

        assertEquals(0, Misiones.maxScroll(50, 80));
        assertEquals(30, Misiones.maxScroll(80, 50));
        assertEquals(0, Misiones.limitarScroll(5, -20, 30));
        assertEquals(30, Misiones.limitarScroll(25, 20, 30));
        assertEquals(20, Misiones.limitarScroll(15, 5, 30));
        assertEquals(0, Misiones.limitarScroll(10, 5, -4));

        Misiones.MisionVista m = new Misiones.MisionVista(-1, null, null, null, null, null, null,
                -5, 0, -3, false, false);
        assertEquals("", m.titulo());
        assertEquals(Misiones.RECOMPENSA_NINGUNA, m.recompensa());
        assertFalse(m.tieneRecompensa());
        assertEquals(1, m.total());
        assertEquals(0, m.actual());
        assertEquals(0, m.diaLimite());
        assertFalse(m.tienePlazo());
        assertEquals("Reactiva", m.origenTexto());

        Misiones.Vista v = new Misiones.Vista(true, null, null, null, -2, -1, 0, null, -1, -2, -3, null);
        assertEquals("", v.arco());
        assertTrue(v.misiones().isEmpty());
        assertTrue(v.historial().isEmpty());
        assertEquals(1, v.activasMax());
        assertEquals(0, v.activas());
    }

    @Test
    void viewWithoutFoundedStateStillListsMissionsWithZeroProgress() {
        Historia.Registro r = registroConPrimerCapitulo();
        Misiones.Vista v = Misiones.vista(r, null);
        assertFalse(v.fundada());
        assertEquals(1, v.activas());
        assertEquals(0, v.misiones().get(0).actual());
        assertEquals(1, v.misiones().get(0).total());
        assertTrue(v.misiones().get(0).progreso().startsWith("0/1 "));
    }

    @Test
    void helpControlsIncludeMissionsShortcut() {
        boolean found = Ayuda.controles().stream()
                .anyMatch(c -> c.tecla().equals("M") && c.accion().toLowerCase().contains("misiones"));
        assertTrue(found, "la ayuda debe documentar el atajo M de Misiones");
    }
}
