package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CivilContenidoTest {
    @Test
    void catalogoDeFrasesCompletoSinVaciasNiDuplicados() {
        assertEquals(CivilCharla.Tema.values().length, 5);
        assertTrue(CivilCharla.total() >= 20, "frases totales: " + CivilCharla.total());
        Set<String> todas = new HashSet<>();
        for (CivilCharla.Tema tema : CivilCharla.Tema.values()) {
            String[] frases = CivilCharla.frases(tema);
            assertTrue(frases.length >= 4, tema.name());
            for (String frase : frases) {
                assertFalse(frase == null || frase.isBlank(), tema.name());
                assertEquals(frase.trim(), frase, "espacios sobrantes: " + frase);
                assertTrue(todas.add(frase), "frase duplicada: " + frase);
            }
        }
        assertEquals(CivilCharla.total(), todas.size());
    }

    @Test
    void seleccionSinRepeticionInmediataYDeterminista() {
        for (int seed = 0; seed < 50; seed++) {
            assertEquals(CivilCharla.elegir(seed), CivilCharla.elegir(seed));
            assertEquals(CivilCharla.elegir(seed), CivilCharla.elegir(seed, null));
            for (CivilCharla.Tema tema : CivilCharla.Tema.values()) {
                assertEquals(CivilCharla.frase(tema, seed, null), CivilCharla.frase(tema, seed, null));
                for (String anterior : CivilCharla.frases(tema)) {
                    String nueva = CivilCharla.frase(tema, seed, anterior);
                    assertFalse(nueva.isBlank());
                    assertNotEquals(anterior, nueva, "repitió " + anterior);
                }
            }
        }
        String anterior = null;
        Set<String> vistas = new HashSet<>();
        Set<CivilCharla.Tema> temas = EnumSet.noneOf(CivilCharla.Tema.class);
        for (int i = 0; i < 120; i++) {
            CivilCharla.Frase frase = CivilCharla.elegir(i * 37 + 3, anterior);
            assertFalse(frase.texto().isBlank());
            assertNotEquals(anterior, frase.texto());
            anterior = frase.texto();
            vistas.add(anterior);
            temas.add(frase.tema());
        }
        assertTrue(vistas.size() >= 20, "variedad insuficiente: " + vistas.size());
        assertEquals(CivilCharla.Tema.values().length, temas.size());
    }

    @Test
    void perfilesMantienenNombresYTodosLosOficiosComunesSalen() {
        Set<CivilProfile.Trade> oficios = EnumSet.noneOf(CivilProfile.Trade.class);
        Set<String> rasgos = new HashSet<>();
        Set<String> nombres = new HashSet<>();
        for (int seed = 0; seed < 800; seed++) {
            CivilProfile p = CivilProfile.of(seed);
            assertNotNull(p.name());
            assertFalse(p.name().isBlank());
            assertFalse(p.job().isBlank());
            assertFalse(p.trait().isBlank());
            assertFalse(p.habit().isBlank());
            assertFalse(p.story().isBlank());
            assertFalse(p.voice().isBlank());
            assertTrue(p.describe().contains(p.name()));
            assertTrue(p.describe().contains(p.job().toLowerCase(Locale.ROOT)));
            oficios.add(p.trade());
            rasgos.add(p.trait());
            nombres.add(p.name());
        }
        assertFalse(oficios.contains(CivilProfile.Trade.MAYOR));
        assertFalse(oficios.contains(CivilProfile.Trade.COMMANDER));
        assertEquals(14, oficios.size(), "oficios comunes: " + oficios);
        for (CivilProfile.Trade nuevo : new CivilProfile.Trade[] {CivilProfile.Trade.CARPINTERO,
                CivilProfile.Trade.PANADERO, CivilProfile.Trade.HERRERO, CivilProfile.Trade.TELEGRAFISTA,
                CivilProfile.Trade.MAESTRO, CivilProfile.Trade.SASTRE}) {
            assertTrue(oficios.contains(nuevo), nuevo.name());
        }
        for (CivilProfile.Trade viejo : new CivilProfile.Trade[] {CivilProfile.Trade.MINER,
                CivilProfile.Trade.ENGINEER, CivilProfile.Trade.FARMER, CivilProfile.Trade.HUNTER,
                CivilProfile.Trade.NURSE, CivilProfile.Trade.MERCHANT, CivilProfile.Trade.SCHOLAR,
                CivilProfile.Trade.LOOKOUT}) {
            assertTrue(oficios.contains(viejo), viejo.name());
        }
        assertTrue(rasgos.size() >= 16, "rasgos distintos: " + rasgos.size());
        assertTrue(nombres.size() >= 20, "nombres distintos: " + nombres.size());
    }

    @Test
    void cargosSiguenForzandoseYDeterministas() {
        for (int seed = 1; seed <= 30; seed++) {
            CivilProfile alcalde = CivilProfile.of(seed, CivilProfile.Trade.MAYOR);
            CivilProfile comandante = CivilProfile.of(seed, CivilProfile.Trade.COMMANDER);
            assertEquals(CivilProfile.Trade.MAYOR, alcalde.trade());
            assertEquals(CivilProfile.Trade.COMMANDER, comandante.trade());
            assertTrue(alcalde.job().equals("Alcalde") || alcalde.job().equals("Alcaldesa"),
                    alcalde.job());
            assertEquals(alcalde, CivilProfile.of(seed, CivilProfile.Trade.MAYOR));
        }
    }

    @Test
    void texturasDeTodosLosOficiosExisten() {
        for (CivilProfile.Trade trade : CivilProfile.Trade.values()) {
            for (String sexo : new String[] {"f", "m"}) {
                for (int tono = 0; tono < 2; tono++) {
                    String path = "/assets/rtscolony/textures/entity/civil/"
                            + trade.name().toLowerCase(Locale.ROOT) + "_" + sexo + tono + ".png";
                    try (InputStream in = CivilContenidoTest.class.getResourceAsStream(path)) {
                        assertNotNull(in, "falta textura " + path);
                    } catch (java.io.IOException e) {
                        throw new AssertionError(e);
                    }
                }
            }
        }
    }
}
