package com.ejemplo.rtscolony;

import java.util.EnumMap;
import java.util.Map;

/**
 * Catálogo puro de partes por radio de combate, en español y con tono de trinchera.
 * Evita frases que prometan algo que el evento no garantiza (un impacto no siempre es una baja).
 * Incluye un catálogo por situación y una emisora con enfriamiento, prioridad y sin repetición inmediata.
 */
public final class RadioCombate {
    /** Situaciones del catálogo, de menor a mayor prioridad táctica. */
    public enum Situacion {
        RECARGA(1),
        CONTACTO(2),
        VICTORIA(3),
        BAJA_PROPIA(4),
        HORDA(5);

        private final int prioridad;

        Situacion(int prioridad) {
            this.prioridad = prioridad;
        }

        public int prioridad() {
            return prioridad;
        }
    }

    private static final String[][] FRASES = {
            { // RECARGA
                    "Cambiando cargador. ¡Cúbranme!",
                    "Sin balas en el cargador; recargando. Un momento.",
                    "Cerrojo atrás y recarga en marcha. Sigan disparando.",
                    "Me quedo corto de munición. Cubran el hueco mientras recargo.",
                    "Recargando. Que el de al lado no afloje."
            },
            { // CONTACTO
                    "Base, contacto visual. Abrimos fuego. Cambio.",
                    "¡Hay movimiento entre las ruinas! Ojos bien abiertos.",
                    "Contacto al frente. Aguanten la línea y no desperdicien balas.",
                    "Se oye arrastrar de pies por el flanco. Todos alerta.",
                    "Primer disparo confirmado. Esto apenas empieza."
            },
            { // VICTORIA
                    "Sector despejado. Por esta vez respiramos.",
                    "Los infectados se retiran. Recuento de munición y heridos.",
                    "Lo hemos contenido. Que el siguiente turno sepa lo que pasó aquí.",
                    "Nadie dijo que fuera fácil. Seguimos en pie.",
                    "Cese el fuego. La colonia vive un día más."
            },
            { // BAJA_PROPIA
                    "¡Nos han quitado a uno! Cierren el hueco.",
                    "Un camarada ha caído. No se detengan; cubran el flanco.",
                    "Tenemos una baja en la línea. Que nadie retroceda.",
                    "Han caído en el sector. Ahora toca aguantar por ellos.",
                    "Baja confirmada entre los nuestros. Necesitamos relevo."
            },
            { // HORDA
                    "¡Horda a la vista! Son muchos más de los que contábamos.",
                    "¡Vienen en masa! Todas las armas al frente.",
                    "Se acerca una marea de infectados. Economía de balas y puntería.",
                    "¡Aguanten las trincheras! La horda está a punto de estrellarse.",
                    "El horizonte se mueve. Prepárense para lo que viene."
            }
    };

    private RadioCombate() {}

    /** Copia de las frases de una situación, para consultas y pruebas. */
    public static String[] frases(Situacion situacion) {
        return FRASES[situacion.ordinal()].clone();
    }

    public static int total() {
        int n = 0;
        for (String[] lista : FRASES) n += lista.length;
        return n;
    }

    /** Elige una frase de la situación; si coincide con la anterior, toma la siguiente. */
    public static String frase(Situacion situacion, int seed, String anterior) {
        String[] lista = FRASES[situacion.ordinal()];
        int i = Math.floorMod(mezclar(seed), lista.length);
        String texto = lista[i];
        if (texto.equals(anterior)) texto = lista[(i + 1) % lista.length];
        return texto;
    }

    /** Situación de mayor prioridad de las dos; null si ambas lo son. */
    public static Situacion masPrioritaria(Situacion a, Situacion b) {
        if (a == null) return b;
        if (b == null) return a;
        return b.prioridad() > a.prioridad() ? b : a;
    }

    /**
     * Emisora pura de partes de radio: comparte un único enfriamiento entre todos los eventos,
     * guarda solo la situación más prioritaria mientras espera turno y evita repetir la frase anterior.
     */
    public static final class Emisora {
        private final long enfriamientoMs;
        private final Map<Situacion, String> ultimas = new EnumMap<>(Situacion.class);
        private long disponible;
        private Situacion pendiente;
        private int pendienteSeed;

        public Emisora(long enfriamientoMs) {
            this.enfriamientoMs = Math.max(0, enfriamientoMs);
        }

        public void reiniciar() {
            ultimas.clear();
            disponible = 0;
            pendiente = null;
            pendienteSeed = 0;
        }

        /** Pide una situación: emite si toca, o guarda solo la más prioritaria si está en enfriamiento. */
        public String solicitar(Situacion situacion, int seed, long nowMs) {
            if (nowMs >= disponible) {
                disponible = nowMs + enfriamientoMs;
                pendiente = null;
                return siguiente(situacion, seed);
            }
            if (pendiente == null || situacion.prioridad() > pendiente.prioridad()) {
                pendiente = situacion;
                pendienteSeed = seed;
            }
            return null;
        }

        /** Emite la situación pendiente más prioritaria cuando termina el enfriamiento. */
        public String latido(long nowMs) {
            if (pendiente == null || nowMs < disponible) return null;
            Situacion situacion = pendiente;
            int seed = pendienteSeed;
            pendiente = null;
            disponible = nowMs + enfriamientoMs;
            return siguiente(situacion, seed);
        }

        /** Reserva el turno para una frase ya elegida (catálogo por tropa); false si sigue en enfriamiento. */
        public boolean reservar(long nowMs) {
            if (nowMs < disponible) return false;
            disponible = nowMs + enfriamientoMs;
            pendiente = null;
            return true;
        }

        public boolean tienePendiente() {
            return pendiente != null;
        }

        private String siguiente(Situacion situacion, int seed) {
            String texto = RadioCombate.frase(situacion, seed, ultimas.get(situacion));
            ultimas.put(situacion, texto);
            return texto;
        }
    }

    /** Frase de un disparo de la tropa indicada. seed elige la variante de forma determinista. */
    public static String parte(UnitKind kind, int seed) {
        String[] lineas = switch (kind) {
            case SNIPER, CAZADOR -> new String[] {"¡Blanco alcanzado!", "Tengo visual. Disparando.", "Ajustando la mira."};
            case GUNNER -> new String[] {"¡Fuego de supresión!", "¡Cinta nueva, no paro!", "¡Los tengo clavados!"};
            case CARABINERO -> new String[] {"¡Carabina lista, disparo a pulso!", "¡Uno a uno, sin prisa!"};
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

    private static int mezclar(int seed) {
        int x = seed * 0x9E3779B9;
        x ^= x >>> 16;
        x *= 0x85EBCA6B;
        x ^= x >>> 13;
        return x;
    }
}
