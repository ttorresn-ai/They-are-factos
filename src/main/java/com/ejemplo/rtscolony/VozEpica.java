package com.ejemplo.rtscolony;

/**
 * Voces épicas off-line generadas por tools/voces_elevenlabs.py (sin claves ni créditos en juego).
 * Lógica pura: los eventos de sounds.json y los textos deben coincidir con tools/voces_elevenlabs_manifest.json.
 */
public final class VozEpica {
    public enum Aviso {
        HORDA_1("aviso.horda_1", "rtscolony:voice/aviso_horda_1",
                "¡Atención, colonia! Horda infectada acercándose por el sector norte. ¡Todas las unidades a sus puestos!",
                6800, 0xFFFF8A7A),
        HORDA_2("aviso.horda_2", "rtscolony:voice/aviso_horda_2",
                "¡No es un simulacro! Movimiento masivo de infectados a las puertas. Refuercen la línea de fuego.",
                8200, 0xFFFF8A7A),
        VICTORIA("aviso.victoria_1", "rtscolony:voice/aviso_victoria_1",
                "Sector despejado. La colonia resiste un día más gracias a ustedes, soldados.",
                4800, 0xFFA8D672),
        DERROTA("aviso.derrota_1", "rtscolony:voice/aviso_derrota_1",
                "Han perforado el perímetro. Replegarse al ayuntamiento. ¡No todo está perdido!",
                5700, 0xFFFF6B5E),
        INVESTIGACION("aviso.investigacion_1", "rtscolony:voice/aviso_investigacion_1",
                "¡Investigación completada! La colonia domina una tecnología nueva. Ajusten defensas y preparen el siguiente avance.",
                9000, 0xFF9FD8E8),
        NIDO("aviso.nido_1", "rtscolony:voice/aviso_nido_1",
                "¡Nido destruido! El foco de infección ha caído. Saqueen lo que quede y refuercen la posición.",
                8600, 0xFFA8D672),
        HORDA_CONTENIDA("aviso.horda_contenida_1", "rtscolony:voice/aviso_horda_contenida_1",
                "¡Horda contenida! El ataque se rompió contra el perímetro. Reagrupen heridos y reparen las defensas.",
                6300, 0xFFFFD27A),
        PRIMERA_NOCHE("aviso.primera_noche_1", "rtscolony:voice/aviso_primera_noche_1",
                "Cae la primera noche sobre la Frontera. Cierren filas, apaguen las luces y mantengan la guardia despierta.",
                7100, 0xFFFFB454);

        private final String evento;
        private final String sonido;
        private final String texto;
        private final int millis;
        private final int color;

        Aviso(String evento, String sonido, String texto, int millis, int color) {
            this.evento = evento;
            this.sonido = sonido;
            this.texto = texto;
            this.millis = millis;
            this.color = color;
        }

        /** Clave en assets/rtscolony/sounds.json. */
        public String evento() {
            return evento;
        }

        /** Recurso del .ogg en assets/rtscolony/sounds/voice/. */
        public String sonido() {
            return sonido;
        }

        /** Frase que se muestra como subtítulo mientras suena el aviso. */
        public String texto() {
            return texto;
        }

        /** Duración aproximada del audio en milisegundos (para mantener el subtítulo en pantalla). */
        public int millis() {
            return millis;
        }

        /** Color del subtítulo: amenaza en rojo cálido, victoria en verde, derrota en rojo. */
        public int color() {
            return color;
        }
    }

    private VozEpica() {}
}
