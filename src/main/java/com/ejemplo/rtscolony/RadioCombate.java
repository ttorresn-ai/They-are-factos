package com.ejemplo.rtscolony;

/**
 * Catálogo puro de partes por radio de combate, en español y con tono de trinchera.
 * Evita frases que prometan algo que el evento no garantiza (un impacto no siempre es una baja).
 */
public final class RadioCombate {
    private RadioCombate() {}

    /** Frase de un disparo de la tropa indicada. seed elige la variante de forma determinista. */
    public static String parte(UnitKind kind, int seed) {
        String[] lineas = switch (kind) {
            case SNIPER -> new String[] {"¡Blanco alcanzado!", "Tengo visual. Disparando.", "Ajustando la mira."};
            case GUNNER -> new String[] {"¡Fuego de supresión!", "¡Cinta nueva, no paro!", "¡Los tengo clavados!"};
            case SHOTGUN -> new String[] {"¡Despejando a corta distancia!", "¡Se acercan, a quemarropa!"};
            case GRENADIER -> new String[] {"¡Granada fuera!", "¡Cúbranse!"};
            default -> new String[] {"¡Contacto! Abriendo fuego.", "Base, hostiles a la vista. Cambio.",
                    "¡Mantengan la línea!", "Recibido, enfrentando. Cambio."};
        };
        return kind.label + ": " + lineas[Math.floorMod(seed, lineas.length)];
    }

    /** Parte tras una explosión. */
    public static String explosion(int seed) {
        String[] lineas = {"¡Impacto confirmado!", "¡Fuego en el agujero!", "Zona batida. Cambio."};
        return lineas[Math.floorMod(seed, lineas.length)];
    }

    /** Aviso del silo de misiles. */
    public static String misil() {
        return "Silo: ¡Misil en el aire!";
    }
}
