package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AvisosCombateTest {
    @Test
    void textosDeAlertaSonClarosYNoUsanSimbolosExoticos() {
        String infected = AvisosCombate.textoAlerta(AvisosCombate.Nivel.INFECTADO, "Granja", 0, "N 120 m");
        String hit = AvisosCombate.textoAlerta(AvisosCombate.Nivel.ATACADO, "Granja", 42, "E 80 m");
        String near = AvisosCombate.textoAlerta(AvisosCombate.Nivel.CERCA, "Granja", 100, "S 30 m");
        assertTrue(infected.contains("Granja") && infected.contains("INFECTADO") && infected.contains("120 m"));
        assertTrue(hit.contains("¡Atacan Granja!") && hit.contains("42%") && hit.contains("80 m"));
        assertTrue(near.contains("Enemigos cerca") && near.contains("Granja") && near.contains("30 m"));
        for (String text : List.of(infected, hit, near)) {
            for (int i = 0; i < text.length(); i++) {
                assertTrue(text.charAt(i) <= 0xFF, "símbolo fuera de Latin-1: " + text);
            }
            assertFalse(text.contains("☣") || text.contains("⚠"), text);
        }
        assertTrue(AvisosCombate.textoAlerta(AvisosCombate.Nivel.ATACADO, "X", 150, "").contains("100%"));
        assertTrue(AvisosCombate.textoAlerta(AvisosCombate.Nivel.ATACADO, "X", -5, "").contains("0%"));
    }

    @Test
    void fondosDeAlertaTienenContrasteSuficienteConTextoBlanco() {
        for (AvisosCombate.Nivel nivel : AvisosCombate.Nivel.values()) {
            for (boolean pulso : new boolean[] {false, true}) {
                int color = AvisosCombate.colorAlerta(nivel, pulso);
                assertTrue((color >>> 24) >= 0xE0, "fondo poco opaco: " + nivel + " " + Integer.toHexString(color));
                double ratio = AvisosCombate.contraste(0xFFFFFF, color);
                assertTrue(ratio >= 4.5, "contraste insuficiente " + nivel + " pulso=" + pulso + ": " + ratio);
            }
        }
        assertTrue(AvisosCombate.contraste(0x000000, 0xFFFFFF) > 20);
    }

    @Test
    void alturaDeAvisosCoincideConLoDibujado() {
        assertEquals(0, AvisosCombate.alturaAvisos(0));
        assertEquals(24, AvisosCombate.alturaAvisos(1));
        assertEquals(37, AvisosCombate.alturaAvisos(2));
        assertEquals(50, AvisosCombate.alturaAvisos(3));
        assertEquals(50, AvisosCombate.alturaAvisos(8));
    }

    @Test
    void envolverRespetaElAnchoYConservaAcentos() {
        String frase = "¡Atención, colonia! Horda infectada acercándose por el sector norte. ¡Todas las unidades a sus puestos!";
        List<String> lines = AvisosCombate.envolver(frase, 28);
        assertTrue(lines.size() > 1);
        for (String line : lines) {
            assertFalse(line.isBlank());
            assertTrue(line.length() <= 28, line);
        }
        assertEquals(frase, String.join(" ", lines));
        assertEquals(List.of(""), AvisosCombate.envolver("  ", 20));
        List<String> hard = AvisosCombate.envolver("Supercalifragilisticoespialidoso", 8);
        assertTrue(hard.size() >= 4);
        for (String line : hard) assertTrue(line.length() <= 8);
        assertEquals("Supercalifragilisticoespialidoso", String.join("", hard));
    }

    @Test
    void duracionDeRadioCreceConElTextoYSelimita() {
        int corta = AvisosCombate.duracionRadio("[Radio] Contacto.");
        int larga = AvisosCombate.duracionRadio("[Radio] Base, hostiles a la vista. Cambio.");
        assertTrue(corta >= 1800 && corta < larga && larga <= 5000);
        assertEquals(1800, AvisosCombate.duracionRadio(""));
        assertEquals(5000, AvisosCombate.duracionRadio("x".repeat(500)));
    }

    @Test
    void columnasDeSubtituloSeAdaptanSinTaparElRadar() {
        assertEquals(20, AvisosCombate.columnasSubtitulo(120));
        assertEquals(64, AvisosCombate.columnasSubtitulo(640));
        assertEquals(64, AvisosCombate.columnasSubtitulo(1600));
        assertEquals(30, AvisosCombate.columnasSubtitulo(200));
        assertTrue(AvisosCombate.columnasSubtitulo(240) < AvisosCombate.columnasSubtitulo(480));
    }
}
