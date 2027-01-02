package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T33: Modo Historia procedimental, misiones reactivas, recompensas y guardado del registro. */
class HistoriaTest {

    /** Constructor fluido de instantáneas para las pruebas; no es código de juego. */
    private static final class Est {
        int dia = 1;
        final int[] stock = new int[Economy.Resource.values().length];
        int poblacion = 2, tropas = 4, casas, productores, laboratorios, bancos, hospitales, escuelas;
        int murallas, defensas, plantas, investigaciones, infectados, diasEnPie = 1;
        boolean ayuntamiento = true, sinPagar, apagon, fundada = true;

        Est dia(int d) {
            dia = d;
            diasEnPie = Math.max(diasEnPie, d);
            return this;
        }

        Est stock(Economy.Resource r, int n) {
            stock[r.ordinal()] = n;
            return this;
        }

        Historia.Estado build() {
            return new Historia.Estado(dia, stock, poblacion, tropas, casas, productores, laboratorios,
                    bancos, hospitales, escuelas, murallas, defensas, plantas, investigaciones, infectados,
                    diasEnPie, ayuntamiento, sinPagar, apagon, fundada);
        }
    }

    private static Cronica.Entrada entrada(int dia, int hora, String texto) {
        return new Cronica.Entrada(dia, hora, texto);
    }

    private static Cronica.Entrada fundacion() {
        return entrada(1, 6, "Colonia fundada: Ayuntamiento en 0, 64, 0");
    }

    private static Historia.Mision misionDeArco(Historia.Registro r) {
        return r.activas().stream().filter(Historia.Mision::deArco).findFirst().orElse(null);
    }

    @Test
    void catalogOfArcsProfilesAndRewardsIsCompleteAndBounded() {
        assertEquals(5, Historia.Perfil.values().length);
        Set<String> labels = new HashSet<>();
        for (Historia.Perfil p : Historia.Perfil.values()) {
            assertTrue(labels.add(p.label), "perfil repetido: " + p.label);
            assertFalse(p.label.isBlank());
            assertFalse(p.estilo.isBlank());
        }
        assertEquals(5, Historia.Arco.values().length);
        Set<String> titles = new HashSet<>();
        for (Historia.Arco a : Historia.Arco.values()) {
            assertFalse(a.label.isBlank());
            assertFalse(a.premisa.isBlank());
            assertNotNull(a.perfil);
            assertTrue(a.capitulos().size() >= 3, a + " debe encadenar al menos 3 capítulos");
            for (Historia.Plantilla p : a.capitulos()) {
                assertTrue(titles.add(p.titulo()), "título repetido: " + p.titulo());
                assertFalse(p.titulo().isBlank());
                assertFalse(p.descripcion().isBlank());
                assertNotNull(p.objetivo());
                int total = 0;
                assertEquals(Economy.Resource.values().length, p.recompensa().length);
                for (int n : p.recompensa()) {
                    assertTrue(n >= 0, p.titulo() + " tiene recompensa negativa");
                    total += n;
                }
                assertTrue(total > 0 && total <= Historia.MAX_RECOMPENSA,
                        p.titulo() + " tiene una recompensa fuera de rango: " + total);
                int[] copy = p.recompensa();
                copy[0] = 999_999;
                assertNotEquals(999_999, p.recompensa()[0], "la recompensa de la plantilla debe ser inmutable");
            }
        }
    }

    @Test
    void classifiesRealColonyChronicleEventsInSpanish() {
        assertEquals(Set.of(Historia.Evento.FUNDACION),
                Historia.clasificar("Colonia fundada: Ayuntamiento en 0, 64, 0"));
        assertEquals(Historia.Evento.INVESTIGACION,
                Historia.principal(Historia.clasificar("Investigación completada: Pólvora")));
        assertEquals(Historia.Evento.HITO,
                Historia.principal(Historia.clasificar("Hito desbloqueado: Primera casa")));
        assertEquals(Historia.Evento.HORDA,
                Historia.principal(Historia.clasificar("Horda en marcha: 20 infectados")));
        assertEquals(Historia.Evento.HORDA_CONTENIDA,
                Historia.principal(Historia.clasificar("Horda contenida: nido exterminado tras su marcha")));
        assertEquals(Historia.Evento.BAJA,
                Historia.principal(Historia.clasificar("Cayó en combate: Fusilero")));
        assertEquals(Historia.Evento.DERROTA,
                Historia.principal(Historia.clasificar("Derrota: el Ayuntamiento fue destruido")));
        assertEquals(Historia.Evento.DESTRUIDO,
                Historia.principal(Historia.clasificar("Destruido: Casa en X 1, Z 2")));
        assertEquals(Historia.Evento.INFECTADO,
                Historia.principal(Historia.clasificar("Infectado: Casa en X 1, Z 2")));
        assertEquals(Historia.Evento.APAGON, Historia.principal(Historia.clasificar("Apagón")));
        assertEquals(Historia.Evento.QUIEBRA,
                Historia.principal(Historia.clasificar("No alcanzó el oro para pagar los gastos")));
        assertEquals(Historia.Evento.SUMINISTROS,
                Historia.principal(Historia.clasificar("Se perdió un envío de suministros en X 1, Z 2")));
        assertEquals(Historia.Evento.NACIMIENTO,
                Historia.principal(Historia.clasificar("Llegaron 4 sobrevivientes")));
        assertEquals(Historia.Evento.SUERTE,
                Historia.principal(Historia.clasificar("Plano recuperado: Villa")));
        assertEquals(Historia.Evento.OTRO, Historia.principal(Historia.clasificar("Texto sin pistas")));

        // La crónica viva no se realimenta a sí misma.
        assertTrue(Historia.clasificar(Historia.PREFIJO_NARRATIVA + "Alcalde: todo sigue en pie").isEmpty());
        assertTrue(Historia.clasificar(null).isEmpty());
        assertTrue(Historia.clasificar("   ").isEmpty());
        assertEquals(Historia.Evento.OTRO, Historia.principal(null));
    }

    @Test
    void foundingStartsTheStoryAndIsIdempotent() {
        Historia.Registro r = new Historia.Registro();
        Est e = new Est();
        List<Cronica.Entrada> cr = List.of(fundacion());
        List<Historia.Aviso> out = r.paso(e.build(), cr, 42L);

        assertTrue(out.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.NARRATIVA));
        assertTrue(out.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.NUEVA_MISION));
        assertEquals(1, r.activas().size());
        Historia.Mision m = misionDeArco(r);
        assertNotNull(m);
        assertEquals(Historia.Arco.RECONSTRUCCION, m.arco());
        assertEquals(Historia.Objetivo.CASAS, m.objetivo());
        assertEquals(1, m.cantidad());
        assertEquals(0, m.diaLimite());
        assertEquals(Historia.Perfil.ALCALDE, m.perfil());
        assertTrue(m.recompensa().length == Economy.Resource.values().length);
        assertFalse(Historia.cumple(m, e.build()));

        // Repetir el mismo tick no duplica misiones ni avisos.
        assertTrue(r.paso(e.build(), cr, 42L).isEmpty());
        assertEquals(1, r.activas().size());
        assertEquals(1, r.generadas());
        assertEquals(2, r.nextId());
    }

    @Test
    void objectiveValuesProgressAndDynamicTargetsWork() {
        Est e = new Est();
        e.stock(Economy.Resource.WOOD, 11).stock(Economy.Resource.STONE, 22)
                .stock(Economy.Resource.FOOD, 33).stock(Economy.Resource.GOLD, 44)
                .stock(Economy.Resource.IRON, 55).stock(Economy.Resource.COAL, 66)
                .stock(Economy.Resource.COPPER, 77).stock(Economy.Resource.DIAMOND, 88);
        e.poblacion = 9;
        e.tropas = 8;
        e.casas = 7;
        e.productores = 6;
        e.laboratorios = 5;
        e.bancos = 4;
        e.hospitales = 3;
        e.escuelas = 2;
        e.murallas = 10;
        e.defensas = 9;
        e.plantas = 8;
        e.investigaciones = 7;
        e.infectados = 0;
        e.diasEnPie = 12;
        Historia.Estado s = e.build();

        assertEquals(7, Historia.valor(Historia.Objetivo.CASAS, null, s));
        assertEquals(6, Historia.valor(Historia.Objetivo.PRODUCTORES, null, s));
        assertEquals(5, Historia.valor(Historia.Objetivo.LABORATORIOS, null, s));
        assertEquals(4, Historia.valor(Historia.Objetivo.BANCOS, null, s));
        assertEquals(3, Historia.valor(Historia.Objetivo.HOSPITALES, null, s));
        assertEquals(2, Historia.valor(Historia.Objetivo.ESCUELAS, null, s));
        assertEquals(10, Historia.valor(Historia.Objetivo.MURALLAS, null, s));
        assertEquals(9, Historia.valor(Historia.Objetivo.DEFENSAS, null, s));
        assertEquals(8, Historia.valor(Historia.Objetivo.PLANTAS, null, s));
        assertEquals(8, Historia.valor(Historia.Objetivo.TROPAS, null, s));
        assertEquals(9, Historia.valor(Historia.Objetivo.POBLACION, null, s));
        assertEquals(7, Historia.valor(Historia.Objetivo.INVESTIGACIONES, null, s));
        assertEquals(44, Historia.valor(Historia.Objetivo.RECURSO, Economy.Resource.GOLD, s));
        assertEquals(12, Historia.valor(Historia.Objetivo.SUPERVIVENCIA, null, s));
        assertEquals(1, Historia.valor(Historia.Objetivo.AYUNTAMIENTO, null, s));
        assertEquals(1, Historia.valor(Historia.Objetivo.SIN_INFECCION, null, s));
        assertEquals(1, Historia.valor(Historia.Objetivo.SOLVENTE, null, s));
        assertEquals(1, Historia.valor(Historia.Objetivo.SIN_APAGON, null, s));

        Est mal = new Est();
        mal.infectados = 2;
        mal.sinPagar = true;
        mal.apagon = true;
        mal.ayuntamiento = false;
        Historia.Estado sm = mal.build();
        assertEquals(0, Historia.valor(Historia.Objetivo.SIN_INFECCION, null, sm));
        assertEquals(0, Historia.valor(Historia.Objetivo.SOLVENTE, null, sm));
        assertEquals(0, Historia.valor(Historia.Objetivo.SIN_APAGON, null, sm));
        assertEquals(0, Historia.valor(Historia.Objetivo.AYUNTAMIENTO, null, sm));

        int[] reward = new int[Economy.Resource.values().length];
        Historia.Mision comida = new Historia.Mision(1, null, Historia.Perfil.ALCALDE, "Comida", "Desc",
                Historia.Objetivo.RECURSO, 60, Economy.Resource.FOOD, reward, 5, 0);
        assertEquals(33, Historia.progreso(comida, s));
        assertFalse(Historia.cumple(comida, s));
        assertTrue(Historia.progresoTexto(comida, s).contains("33/60"));
        assertTrue(Historia.progresoTexto(comida, s).contains("comida"));
        Historia.Estado conComida = new Est().stock(Economy.Resource.FOOD, 60).build();
        assertEquals(60, Historia.progreso(comida, conComida));
        assertTrue(Historia.cumple(comida, conComida));

        // Los objetivos piden avance real respecto al estado actual, no una meta ya cumplida.
        Est lleno = new Est();
        lleno.casas = 5;
        lleno.stock(Economy.Resource.FOOD, 100);
        lleno.diasEnPie = 14;
        Historia.Estado sl = lleno.build();
        assertTrue(Historia.ajustarCantidad(Historia.Objetivo.CASAS, 1, null, sl) > 5);
        assertTrue(Historia.ajustarCantidad(Historia.Objetivo.RECURSO, 100, Economy.Resource.FOOD, sl) > 100);
        assertTrue(Historia.ajustarCantidad(Historia.Objetivo.SUPERVIVENCIA, 3, null, sl) > 14);
        assertEquals(1, Historia.ajustarCantidad(Historia.Objetivo.SIN_INFECCION, 5, null, sl));
    }

    @Test
    void reactiveCasesProduceNarrativeAndSideMissions() {
        // Horda con pocas murallas -> misión de murallas firmada por el Coronel.
        Historia.Registro horda = new Historia.Registro();
        Est eh = new Est();
        eh.dia(2);
        eh.murallas = 0;
        List<Historia.Aviso> out = horda.paso(eh.build(),
                List.of(entrada(2, 12, "Horda en marcha: 20 infectados")), 7L);
        assertTrue(out.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.NARRATIVA
                && a.texto().startsWith(Historia.PREFIJO_NARRATIVA)
                && a.texto().contains(Historia.Perfil.CORONEL.label)));
        Historia.Mision reactiva = horda.activas().stream().filter(m -> !m.deArco())
                .filter(m -> m.objetivo() == Historia.Objetivo.MURALLAS).findFirst().orElse(null);
        assertNotNull(reactiva, "la horda debe generar una misión reactiva de murallas");
        assertEquals(Historia.Perfil.CORONEL, reactiva.perfil());
        assertEquals(2 + Historia.DIAS_LATERALES, reactiva.diaLimite());

        // Derrota sin Ayuntamiento -> reconstruirlo.
        Historia.Registro derrota = new Historia.Registro();
        Est ed = new Est();
        ed.ayuntamiento = false;
        derrota.paso(ed.build(), List.of(entrada(3, 18, "Derrota: el Ayuntamiento fue destruido")), 8L);
        Historia.Mision mDerrota = derrota.activas().stream().filter(m -> !m.deArco())
                .filter(m -> m.objetivo() == Historia.Objetivo.AYUNTAMIENTO).findFirst().orElse(null);
        assertNotNull(mDerrota);
        assertEquals(Historia.Perfil.ALCALDE, mDerrota.perfil());

        // Quiebra -> recuperar solvencia; apagón -> devolver la luz; infección -> contener el brote.
        Historia.Registro quiebra = new Historia.Registro();
        Est eq = new Est();
        eq.sinPagar = true;
        quiebra.paso(eq.build(), List.of(entrada(4, 9, "No alcanzó el oro para pagar los gastos")), 9L);
        assertTrue(quiebra.activas().stream().anyMatch(m -> m.objetivo() == Historia.Objetivo.SOLVENTE
                && m.perfil() == Historia.Perfil.ALCALDE));
        assertFalse(Historia.cumple(quiebra.activas().stream()
                .filter(m -> m.objetivo() == Historia.Objetivo.SOLVENTE).findFirst().orElseThrow(), eq.build()));

        Historia.Registro apagon = new Historia.Registro();
        Est ea = new Est();
        ea.apagon = true;
        apagon.paso(ea.build(), List.of(entrada(4, 10, "Apagón")), 10L);
        assertTrue(apagon.activas().stream().anyMatch(m -> m.objetivo() == Historia.Objetivo.SIN_APAGON
                && m.perfil() == Historia.Perfil.INGENIERO));

        Historia.Registro brote = new Historia.Registro();
        Est ei = new Est();
        ei.infectados = 2;
        brote.paso(ei.build(), List.of(entrada(4, 11, "Brote dentro de la colonia")), 11L);
        assertTrue(brote.activas().stream().anyMatch(m -> m.objetivo() == Historia.Objetivo.SIN_INFECCION
                && m.perfil() == Historia.Perfil.MEDICO));
    }

    @Test
    void repeatedEventsRespectDailyCooldownButReappearNextDay() {
        Historia.Registro r = new Historia.Registro();
        Est e = new Est();
        List<Cronica.Entrada> cr = new ArrayList<>();
        cr.add(entrada(1, 10, "Cayó en combate: Fusilero"));
        List<Historia.Aviso> first = r.paso(e.build(), cr, 5L);
        assertTrue(first.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.NARRATIVA
                && a.texto().contains(Historia.Perfil.CORONEL.label)));

        cr.add(entrada(1, 14, "Cayó en combate: Miliciano"));
        assertTrue(r.paso(e.build(), cr, 5L).isEmpty(), "misma baja el mismo día no repite reacción");

        Est manana = new Est();
        manana.dia(2);
        cr.add(entrada(2, 9, "Cayó en combate: Arquero"));
        List<Historia.Aviso> next = r.paso(manana.build(), cr, 5L);
        assertTrue(next.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.NARRATIVA));
    }

    @Test
    void sideMissionsExpireAfterTheirDeadline() {
        Historia.Registro r = new Historia.Registro();
        Est e = new Est();
        e.murallas = 0;
        List<Cronica.Entrada> cr = List.of(entrada(1, 12, "Horda en marcha: 20 infectados"));
        r.paso(e.build(), cr, 3L);
        Historia.Mision reactiva = r.activas().stream().filter(m -> !m.deArco()).findFirst().orElse(null);
        assertNotNull(reactiva);
        assertEquals(1 + Historia.DIAS_LATERALES, reactiva.diaLimite());

        Est tarde = new Est();
        tarde.dia(reactiva.diaLimite() + 1);
        List<Historia.Aviso> out = r.paso(tarde.build(), cr, 3L);
        assertTrue(out.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.MISION_FALLIDA
                && a.mision().id() == reactiva.id()));
        assertTrue(r.activas().stream().noneMatch(m -> m.id() == reactiva.id()));
        assertEquals(1, r.fallidas());
        assertEquals(0, r.completadas());
        assertTrue(out.stream().filter(a -> a.tipo() == Historia.TipoAviso.MISION_FALLIDA)
                .allMatch(a -> a.texto().startsWith(Historia.PREFIJO_NARRATIVA)));
        assertTrue(r.historial().stream().anyMatch(h -> h.contains("Fallida: " + reactiva.titulo())));
    }

    @Test
    void storyArcAdvancesThroughChaptersAndThenChangesArc() {
        Historia.Registro r = new Historia.Registro();
        Est e = new Est();
        List<Cronica.Entrada> cr = List.of(fundacion());
        r.paso(e.build(), cr, 99L);
        Historia.Mision m1 = misionDeArco(r);
        assertNotNull(m1);
        assertEquals("Un techo sobre las ruinas", m1.titulo());
        assertEquals(Historia.Objetivo.CASAS, m1.objetivo());

        e.casas = 1;
        List<Historia.Aviso> out = r.paso(e.build(), cr, 99L);
        assertTrue(out.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.MISION_COMPLETADA
                && a.mision().id() == m1.id()));
        Historia.Aviso completada = out.stream()
                .filter(a -> a.tipo() == Historia.TipoAviso.MISION_COMPLETADA).findFirst().orElseThrow();
        assertNotNull(completada.recompensa());
        assertEquals(1, r.completadas());

        Historia.Mision m2 = misionDeArco(r);
        assertNotNull(m2);
        assertEquals("La despensa no se llena sola", m2.titulo());
        assertEquals(Historia.Objetivo.PRODUCTORES, m2.objetivo());
        assertEquals(2, m2.cantidad());

        e.productores = 2;
        r.paso(e.build(), cr, 99L);
        Historia.Mision m3 = misionDeArco(r);
        assertNotNull(m3);
        assertEquals("Un banco para la obra", m3.titulo());
        assertEquals(Historia.Objetivo.BANCOS, m3.objetivo());

        e.bancos = 1;
        List<Historia.Aviso> cierre = r.paso(e.build(), cr, 99L);
        assertTrue(cierre.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.MISION_COMPLETADA
                && a.mision().id() == m3.id()));
        assertTrue(cierre.stream().anyMatch(a -> a.tipo() == Historia.TipoAviso.ARCO_COMPLETADO));
        assertEquals(1, r.arcosCompletados());
        assertEquals(1, r.activas().stream().filter(Historia.Mision::deArco).count(),
                "solo debe haber un hilo argumental activo");
        Historia.Mision next = misionDeArco(r);
        assertNotNull(next);
        assertNotEquals(Historia.Arco.RECONSTRUCCION, next.arco());
        assertEquals(4, r.generadas());
    }

    @Test
    void saveLoadRoundTripAndCorruptLinesAreTolerant() {
        Historia.Registro r = new Historia.Registro();
        Est e = new Est();
        List<Cronica.Entrada> cr = new ArrayList<>();
        cr.add(fundacion());
        r.paso(e.build(), cr, 5L);
        cr.add(entrada(1, 12, "Horda en marcha: 20 infectados"));
        r.paso(e.build(), cr, 5L);
        e.casas = 1;
        r.paso(e.build(), cr, 5L);

        List<String> saved = r.save();
        assertTrue(saved.get(0).startsWith("C|"));
        assertTrue(saved.stream().anyMatch(l -> l.startsWith("R|")));
        assertTrue(saved.stream().anyMatch(l -> l.startsWith("M|")));
        assertTrue(saved.stream().anyMatch(l -> l.startsWith("H|")));

        Historia.Registro loaded = new Historia.Registro();
        loaded.load(saved);
        assertEquals(saved, loaded.save());
        assertEquals(r.activas().size(), loaded.activas().size());
        assertEquals(r.completadas(), loaded.completadas());
        assertEquals(r.fallidas(), loaded.fallidas());
        assertEquals(r.generadas(), loaded.generadas());
        assertEquals(r.arcoActual(), loaded.arcoActual());
        assertEquals(r.capitulo(), loaded.capitulo());
        assertEquals(r.ultimaClave(), loaded.ultimaClave());
        for (int i = 0; i < r.activas().size(); i++) {
            Historia.Mision a = r.activas().get(i), b = loaded.activas().get(i);
            assertEquals(a.id(), b.id());
            assertEquals(a.arco(), b.arco());
            assertEquals(a.perfil(), b.perfil());
            assertEquals(a.titulo(), b.titulo());
            assertEquals(a.descripcion(), b.descripcion());
            assertEquals(a.objetivo(), b.objetivo());
            assertEquals(a.cantidad(), b.cantidad());
            assertEquals(a.recurso(), b.recurso());
            assertArrayEquals(a.recompensa(), b.recompensa());
            assertEquals(a.diaInicio(), b.diaInicio());
            assertEquals(a.diaLimite(), b.diaLimite());
        }

        Historia.Registro corrupt = new Historia.Registro();
        corrupt.load(new ArrayList<>(java.util.Arrays.asList(
                null, "basura", "C|x|y", "M|1|NO_EXISTE|X|t|d|CASAS|1||0,0,0,0,0,0,0,0|1|0",
                "R|NO_EXISTE|3", "H|", "C|99|0|0|1|0|0|0|1|12|texto|con|barras")));
        assertTrue(corrupt.activas().isEmpty());
        assertTrue(corrupt.arcoActual() == null);
        assertTrue(corrupt.ultimaClave().contains("texto|con|barras"),
                "la clave con | debe sobrevivir al guardado");
        assertEquals(1, corrupt.nextId());
        corrupt.load(null);
        assertTrue(corrupt.activas().isEmpty());
        assertEquals(0, corrupt.generadas());
    }

    @Test
    void chatLinesShowArcMissionsProgressAndCounters() {
        Historia.Registro r = new Historia.Registro();
        Est e = new Est();
        r.paso(e.build(), List.of(fundacion()), 3L);
        List<String> lines = Historia.lineasChat(r, e.build());
        assertFalse(lines.isEmpty());
        assertTrue(lines.get(0).startsWith(Historia.TITULO));
        assertTrue(lines.get(0).contains(Historia.Arco.RECONSTRUCCION.label));
        assertTrue(lines.stream().anyMatch(l -> l.startsWith("Premisa:")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Misiones activas (1/3)")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Un techo sobre las ruinas")
                && l.contains("0/1") && l.contains("Recompensa:") && l.contains("Alcalde")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Completadas: 0")
                && l.contains("Fallidas: 0") && l.contains("Arcos completados: 0")));
        assertFalse(lines.stream().anyMatch(String::isBlank));
        assertTrue(Historia.lineasChat(null, e.build()).isEmpty());

        List<String> empty = Historia.lineasChat(new Historia.Registro(), e.build());
        assertTrue(empty.stream().anyMatch(l -> l.contains("Misiones activas (0/3)")));
    }

    @Test
    void generationIsDeterministicAndScalesWithState() {
        Est e = new Est();
        e.casas = 3;
        e.stock(Economy.Resource.FOOD, 100);
        Historia.Registro r1 = new Historia.Registro(), r2 = new Historia.Registro();
        List<Historia.Aviso> out1 = r1.paso(e.build(), List.of(fundacion()), 123L);
        List<Historia.Aviso> out2 = r2.paso(e.build(), List.of(fundacion()), 123L);
        assertEquals(out1.size(), out2.size());
        for (int i = 0; i < out1.size(); i++) {
            assertEquals(out1.get(i).tipo(), out2.get(i).tipo());
            assertEquals(out1.get(i).texto(), out2.get(i).texto());
            assertEquals(out1.get(i).mision() == null, out2.get(i).mision() == null);
            if (out1.get(i).mision() != null) {
                assertEquals(out1.get(i).mision().titulo(), out2.get(i).mision().titulo());
                assertEquals(out1.get(i).mision().cantidad(), out2.get(i).mision().cantidad());
                assertArrayEquals(out1.get(i).mision().recompensa(), out2.get(i).mision().recompensa());
            }
        }
        Historia.Mision m = misionDeArco(r1);
        assertNotNull(m);
        assertEquals(4, m.cantidad(), "con 3 casas, la primera misión debe pedir la cuarta");
        assertFalse(Historia.cumple(m, e.build()));

        String n1 = Historia.narrativa(Historia.Evento.HORDA, e.build(), 1L, "horda");
        String n2 = Historia.narrativa(Historia.Evento.HORDA, e.build(), 1L, "horda");
        String n3 = Historia.narrativa(Historia.Evento.HORDA, e.build(), 2L, "horda");
        assertEquals(n1, n2);
        assertTrue(n1.startsWith(Historia.PREFIJO_NARRATIVA));
        assertNotEquals(n1, n3, "la semilla debe variar la frase plantilla");
    }

    @Test
    void preFoundingDoesNotStartStoryAndNullsAreSafe() {
        Historia.Registro r = new Historia.Registro();
        Est e = new Est();
        e.fundada = false;
        e.ayuntamiento = false;
        List<Cronica.Entrada> cr = List.of(fundacion());
        assertTrue(r.paso(e.build(), cr, 1L).isEmpty());
        assertTrue(r.activas().isEmpty());
        assertEquals("", r.ultimaClave());
        assertTrue(r.paso(null, cr, 1L).isEmpty());

        Est f = new Est();
        List<Historia.Aviso> out = r.paso(f.build(), cr, 1L);
        assertFalse(out.isEmpty());
        assertFalse(r.activas().isEmpty());
        assertEquals(1, r.generadas());
    }
}
