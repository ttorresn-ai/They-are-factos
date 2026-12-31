package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;

/**
 * Reglas puras de legibilidad de los avisos de combate y de los subtítulos (sin Minecraft).
 * Aquí se deciden textos, colores, envoltura de líneas y duración de los avisos para poder probarlos con JUnit.
 */
public final class AvisosCombate {
    /** Color de fondo del cuero de la interfaz (Steam.LEATHER sin alfa). */
    public static final int FONDO_CUERO = 0xFF241A12;
    public static final int TEXTO_UNIDAD = 0xFFF2C8;
    public static final int TEXTO_RADIO = 0xFF9FD8E8;

    /** Gravedad de un aviso de edificio: infectado, atacado ahora o enemigos cerca. */
    public enum Nivel { INFECTADO, ATACADO, CERCA }

    private AvisosCombate() {}

    /** Texto del aviso sobre un edificio, sin símbolos Unicode que puedan faltar en la fuente. */
    public static String textoAlerta(Nivel nivel, String edificio, int porcentaje, String rumbo) {
        String nombre = edificio == null ? "" : edificio;
        String donde = rumbo == null ? "" : rumbo;
        return switch (nivel) {
            case INFECTADO -> "INFECTADO: " + nombre + "  " + donde;
            case ATACADO -> "¡Atacan " + nombre + "! Defensa " + Math.max(0, Math.min(100, porcentaje)) + "%  " + donde;
            case CERCA -> "Enemigos cerca: " + nombre + "  " + donde;
        };
    }

    /**
     * Fondo del aviso. Los tres son lo bastante opacos y oscuros para que el texto blanco se lea
     * sobre terreno claro; el atacado alterna dos rojos para parpadear sin perder contraste.
     */
    public static int colorAlerta(Nivel nivel, boolean pulso) {
        return switch (nivel) {
            case INFECTADO -> 0xE0306B1E;
            case ATACADO -> pulso ? 0xE0B3201C : 0xE0701410;
            case CERCA -> 0xE08A5A10;
        };
    }

    /** Alto que ocupa la lista de avisos (hasta 3) más la línea de ayuda "[Espacio]". */
    public static int alturaAvisos(int cantidad) {
        return cantidad <= 0 ? 0 : Math.min(3, cantidad) * 13 + 11;
    }

    /** Caracteres por línea de subtítulo según el ancho de la pantalla, con tope para no tapar el radar. */
    public static int columnasSubtitulo(int anchoPantalla) {
        return Math.max(20, Math.min(64, (anchoPantalla - 16) / 6));
    }

    /** Parte el texto en líneas de hasta maxCaracteres sin romper palabras; conserva acentos y signos. */
    public static List<String> envolver(String texto, int maxCaracteres) {
        int max = Math.max(8, maxCaracteres);
        String limpio = texto == null ? "" : texto.trim();
        if (limpio.isEmpty()) return List.of("");
        List<String> lineas = new ArrayList<>();
        for (String parrafo : limpio.split("\\R")) {
            String actual = "";
            for (String original : parrafo.trim().split("\\s+")) {
                String palabra = original;
                if (palabra.isEmpty()) continue;
                while (palabra.length() > max) {
                    if (!actual.isEmpty()) {
                        lineas.add(actual);
                        actual = "";
                    }
                    lineas.add(palabra.substring(0, max));
                    palabra = palabra.substring(max);
                }
                if (actual.isEmpty()) {
                    actual = palabra;
                } else if (actual.length() + 1 + palabra.length() <= max) {
                    actual += " " + palabra;
                } else {
                    lineas.add(actual);
                    actual = palabra;
                }
            }
            if (!actual.isEmpty()) lineas.add(actual);
        }
        if (lineas.isEmpty()) lineas.add("");
        return lineas;
    }

    /** Duración en pantalla de una parte por radio: crece con el texto, entre 1,8 y 5 s. */
    public static int duracionRadio(String texto) {
        int largo = texto == null ? 0 : texto.length();
        return (int) Math.max(1800, Math.min(5000, 1400 + 50L * largo));
    }

    /** Relación de contraste WCAG entre dos colores RGB (ignora el alfa). */
    public static double contraste(int rgbA, int rgbB) {
        double a = luminancia(rgbA), b = luminancia(rgbB);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminancia(int rgb) {
        double r = canal((rgb >> 16) & 0xFF), g = canal((rgb >> 8) & 0xFF), b = canal(rgb & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double canal(int valor) {
        double c = valor / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
