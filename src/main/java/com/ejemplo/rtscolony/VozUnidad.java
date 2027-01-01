package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Voces de unidad generadas off-line con ElevenLabs (T38). Lógica pura: los eventos de
 * sounds.json, los archivos .ogg y los textos deben coincidir con tools/voces_elevenlabs_manifest.json.
 *
 * Cada perfil de tropa cubre selección, ataque, retirada y baja. Las unidades comparten perfil
 * (igual que en VoiceLines) para no multiplicar el gasto de créditos ni los archivos.
 */
public final class VozUnidad {
    public enum Evento {
        SELECCION, ATAQUE, RETIRADA, BAJA
    }

    /** Línea de voz de una tropa; id = unidad_&lt;perfil&gt;_&lt;evento&gt;. */
    public record Linea(String id, String perfil, Evento tipo, String texto, int millis) {
        /** Clave en assets/rtscolony/sounds.json. */
        public String evento() {
            return "unidad." + perfil + "." + tipo.name().toLowerCase(Locale.ROOT);
        }

        /** Recurso del .ogg en assets/rtscolony/sounds/voice/. */
        public String sonido() {
            return "rtscolony:voice/" + id;
        }

        /** Ruta relativa dentro de assets/rtscolony/sounds/. */
        public String rutaOgg() {
            return "voice/" + id + ".ogg";
        }
    }

    private record Dato(String texto, int millis) {}

    public static final List<String> PERFILES = List.of(
            "exploradora", "soldado", "francotirador", "piromano", "borrachin", "caballero",
            "bruto", "doctora", "cientifico", "maquina", "perro");

    private static final Dato[][] DATOS = {
            { // exploradora
                    new Dato("¡Aquí estoy! ¿Qué se cuece?", 1760),
                    new Dato("¡Flecha lista, blanco a la vista!", 2140),
                    new Dato("¡Atrás! ¡Sin flechas no hay fiesta!", 2460),
                    new Dato("¡Uf... decidle a la taberna que no llego!", 2320)},
            { // soldado
                    new Dato("¡Presente! ¿Qué orden hay, comandante?", 2230),
                    new Dato("¡Por la colonia! ¡Fuego!", 1670),
                    new Dato("¡Repliegue! ¡Cubridnos la retirada!", 2280),
                    new Dato("¡Aaaah! ¡Mantened la línea sin mí!", 1760)},
            { // francotirador
                    new Dato("Te escucho. No levantes la voz.", 2740),
                    new Dato("Blanco fijado. Una bala basta.", 3020),
                    new Dato("Cambio de posición. Sigo cubriendo.", 2930),
                    new Dato("Me han visto... cambio de turno.", 2790)},
            { // piromano
                    new Dato("¿Alguien pidió fuego? ¡Ja, ja!", 2040),
                    new Dato("¡Todo arde conmigo!", 1580),
                    new Dato("¡Atrás! ¡Que me chamusco!", 2320),
                    new Dato("¡Aaah! ¡Mi llamita se apaga!", 2230)},
            { // borrachin
                    new Dato("Llegó el artista. ¿Dónde va el regalito?", 2460),
                    new Dato("¡Allá va el regalito! ¡Bum!", 1810),
                    new Dato("¡Reculando! ¡Que no me tiembla el pulso!", 2410),
                    new Dato("¡Ay! ¡Invitadme a la siguiente ronda!", 2140)},
            { // caballero
                    new Dato("A su servicio. ¿A quién aplastamos?", 3020),
                    new Dato("Disculpen la molestia. ¡Por la colonia!", 3160),
                    new Dato("Con permiso. Repliego el blindaje.", 2930),
                    new Dato("Mi blindaje... no era suficiente.", 2880)},
            { // bruto
                    new Dato("¡¿Qué quieres?! ¡Habla ya!", 1760),
                    new Dato("¡Sangre! ¡Los parto en dos!", 1580),
                    new Dato("¡Gruñ! ¡Me largo, pero volveré!", 1900),
                    new Dato("¡Argh! ¡Eso ni siquiera dolió...!", 1950)},
            { // doctora
                    new Dato("Doctora de guardia. ¿Otro herido?", 2230),
                    new Dato("¡Receta amarga para los infectados!", 2320),
                    new Dato("Retrocedan, heridos. Yo cubro atrás.", 4180),
                    new Dato("¡Necesito un médico!... qué ironía.", 2510)},
            { // cientifico
                    new Dato("¿Sí? Estaba calculando la trayectoria.", 2510),
                    new Dato("¡Observen esta reacción!", 1810),
                    new Dato("Repliego los instrumentos. Datos a salvo.", 3070),
                    new Dato("¡Mis experimentos... sigan sin mí!", 2600)},
            { // maquina
                    new Dato("Sistema activo. Esperando órdenes.", 2830),
                    new Dato("Objetivo fijado. Fuego autorizado.", 3020),
                    new Dato("Desplazando a posición segura.", 1900),
                    new Dato("Aviso: unidad fuera de servicio.", 2410)},
            { // perro
                    new Dato("¡Guau!", 840),
                    new Dato("¡Grrr! ¡Guau!", 1630),
                    new Dato("¡Guau, guau!", 1530),
                    new Dato("Auuu...", 880)}
    };

    private static final Linea[][] LINEAS = new Linea[PERFILES.size()][Evento.values().length];

    static {
        for (int p = 0; p < PERFILES.size(); p++) {
            String perfil = PERFILES.get(p);
            for (Evento tipo : Evento.values()) {
                Dato dato = DATOS[p][tipo.ordinal()];
                String id = "unidad_" + perfil + "_" + tipo.name().toLowerCase(Locale.ROOT);
                LINEAS[p][tipo.ordinal()] = new Linea(id, perfil, tipo, dato.texto(), dato.millis());
            }
        }
    }

    private VozUnidad() {}

    /** Perfil de voz de la tropa; debe coincidir con VoiceLines.profile (tools/voces.py). */
    public static String perfil(UnitKind kind) {
        return perfilIndex(kind) < 0 ? "soldado" : PERFILES.get(perfilIndex(kind));
    }

    private static int perfilIndex(UnitKind kind) {
        if (kind == null) return -1;
        return switch (kind) {
            case ARCHER, RANGER, SCOUT -> 0; // exploradora
            case MILITIA, SPEARMAN, SHIELD, HALBERDIER, RIFLE, ASSAULT, GUNNER, MARSHAL, DRUMMER, CARABINERO, DRIVER -> 1;
            case SNIPER, CROSSBOW, CAZADOR -> 2; // francotirador
            case FLAMER, SHOTGUN -> 3; // piromano
            case ROCKET, MORTAR, GRENADIER -> 4; // borrachin
            case COLOSSUS, WALKER -> 5; // caballero
            case BERSERKER -> 6; // bruto
            case MEDIC -> 7; // doctora
            case TESLA, GAUSS, CRYO, ACID, ENGINEER -> 8; // cientifico
            case DRONE, SENTRY -> 9; // maquina
            case DOG, BOMB_DOG -> 10; // perro
        };
    }

    /** Línea del perfil indicado para el evento; null si el perfil no existe. */
    public static Linea linea(String perfil, Evento tipo) {
        int p = PERFILES.indexOf(perfil);
        if (p < 0 || tipo == null) return null;
        return LINEAS[p][tipo.ordinal()];
    }

    /** Línea de la tropa para el evento; nunca null con una tropa y evento válidos. */
    public static Linea linea(UnitKind kind, Evento tipo) {
        int p = perfilIndex(kind);
        if (p < 0 || tipo == null) return null;
        return LINEAS[p][tipo.ordinal()];
    }

    /** Catálogo completo en orden de perfil y evento (selección, ataque, retirada, baja). */
    public static List<Linea> catalogo() {
        List<Linea> out = new ArrayList<>(PERFILES.size() * Evento.values().length);
        for (Linea[] fila : LINEAS) {
            for (Linea linea : fila) out.add(linea);
        }
        return out;
    }

    public static int total() {
        return PERFILES.size() * Evento.values().length;
    }
}
