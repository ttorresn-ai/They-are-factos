package com.ejemplo.rtscolony;

import java.util.Random;

/**
 * Quién es cada civil. Sale entero de una semilla, así que servidor y cliente obtienen lo mismo
 * guardando solo un número. Ambientación: colonia victoriana con vapor que sobrevive a los
 * infectados; tono de tensión y esperanza, sin crudeza. Sin clases de Minecraft.
 */
public record CivilProfile(Trade trade, boolean female, String name, String trait, String habit,
                           String story, String voice) {

    public enum Trade {
        MINER("Minero", "Minera", "las vetas, los derrumbes y el ruido de los picos"),
        ENGINEER("Mecánico", "Mecánica", "calderas, engranajes y que la electricidad no falle"),
        FARMER("Granjero", "Granjera", "la cosecha, el clima y que alcance la comida"),
        HUNTER("Cazador", "Cazadora", "los rastros en el bosque y lo que se mueve fuera"),
        NURSE("Enfermero", "Enfermera", "la higiene, los heridos y vigilar la infección"),
        MERCHANT("Comerciante", "Comerciante", "precios, impuestos y oportunidades de negocio"),
        SCHOLAR("Erudito", "Erudita", "libros, inventos y el origen de la infección"),
        LOOKOUT("Vigía", "Vigía", "las murallas, las torres y los ruidos de la noche"),
        // Cargos únicos: no salen al azar.
        MAYOR("Alcalde", "Alcaldesa", "el estado de la ciudad, sus cuentas, obras y habitantes"),
        COMMANDER("Comandante", "Comandante", "las tropas, las murallas y la defensa");

        public final String male, female, topics;

        Trade(String male, String female, String topics) {
            this.male = male;
            this.female = female;
            this.topics = topics;
        }
    }

    private static final String[] MEN = {"Tomás", "Elías", "Bruno", "Mateo", "Anselmo", "Jacinto",
            "Horacio", "Fermín", "Lázaro", "Ramiro", "Augusto", "Simón"};
    private static final String[] WOMEN = {"Rosa", "Amalia", "Inés", "Clara", "Remedios", "Julia",
            "Matilde", "Elvira", "Candela", "Aurora", "Berta", "Lucía"};
    /** Cada rasgo en masculino y femenino. */
    private static final String[][] TRAITS = {
            {"optimista", "optimista"}, {"desconfiado", "desconfiada"}, {"bromista", "bromista"},
            {"tranquilo", "tranquila"}, {"nervioso", "nerviosa"}, {"gruñón pero leal", "gruñona pero leal"},
            {"curioso", "curiosa"}, {"soñador", "soñadora"}, {"práctico", "práctica"},
            {"amable y hablador", "amable y habladora"}};
    private static final String[] HABITS = {
            "revisa dos veces que la puerta esté cerrada", "tararea mientras trabaja",
            "lleva la cuenta de las raciones", "pone apodos a todo el mundo",
            "cita refranes de su pueblo", "mira el reloj de bolsillo sin parar",
            "colecciona tornillos y botones", "siempre ofrece algo de beber"};
    private static final String[] STORIES = {
            "llegó en el último tren antes de que cortaran las vías",
            "perdió su taller cuando cayó la ciudad vieja y quiere abrir otro",
            "cruzó el bosque a pie y todavía recuerda el camino",
            "nació cerca de aquí y conoce cada colina",
            "escribe cartas a un hermano que está en otra colonia",
            "antes trabajaba en una fábrica de la capital",
            "vino siguiendo el humo de las chimeneas y decidió quedarse",
            "ahorra para tener una casa con jardín"};
    // Voces predefinidas de Gemini.
    private static final String[] MALE_VOICES = {"Puck", "Charon", "Fenrir", "Orus", "Iapetus", "Achird"};
    private static final String[] FEMALE_VOICES = {"Kore", "Aoede", "Leda", "Callirrhoe", "Despina", "Sulafat"};

    private static final int COMMON = 8; // oficios que se reparten al azar

    public static CivilProfile of(int seed) {
        return of(seed, null);
    }

    /** office: MAYOR o COMMANDER para los cargos; null para un civil corriente. */
    public static CivilProfile of(int seed, Trade office) {
        Random r = new Random(seed * 0x5DEECE66DL);
        r.nextInt(); // la primera salida de Random se parece mucho entre semillas cercanas
        Trade trade = Trade.values()[r.nextInt(COMMON)];
        if (office != null) trade = office;
        boolean female = r.nextBoolean();
        String name = pick(r, female ? WOMEN : MEN);
        String trait = TRAITS[r.nextInt(TRAITS.length)][female ? 1 : 0];
        String habit = pick(r, HABITS), story = pick(r, STORIES);
        String voice = pick(r, female ? FEMALE_VOICES : MALE_VOICES);
        return new CivilProfile(trade, female, name, trait, habit, story, voice);
    }

    private static String pick(Random r, String[] list) {
        return list[r.nextInt(list.length)];
    }

    public String job() {
        return female ? trade.female : trade.male;
    }

    public String title() {
        return name + " · " + job();
    }

    /** Descripción para el modelo de lenguaje. */
    public String describe() {
        return "Te llamas " + name + ", eres " + job().toLowerCase(java.util.Locale.ROOT) + " y eres "
                + trait + ". Costumbre: " + habit + ". Historia: " + story + ". Sueles hablar de " + trade.topics + ".";
    }
}
