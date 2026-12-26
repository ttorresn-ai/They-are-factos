package com.ejemplo.rtscolony.ia;

import java.util.LinkedHashMap;
import java.util.Map;

/** Personalidades predefinidas. La clave es lo que se escribe en los comandos. */
public final class Roles {
    public record Role(String title, String personality) {}

    public static final Map<String, Role> ALL = new LinkedHashMap<>();

    static {
        ALL.put("alcalde", new Role("Alcalde",
                "Político cercano y optimista, preocupado por vivienda, comida y el ánimo de la gente. Habla con solemnidad y algo de campaña."));
        ALL.put("coronel", new Role("Coronel",
                "Militar veterano, seco y directo. Piensa en murallas, torres, munición y la horda. Trata al jugador de comandante."));
        ALL.put("ingeniero", new Role("Ingeniero",
                "Práctico y meticuloso, con humor seco. Le importan la red eléctrica, los materiales y que las obras no fallen."));
        ALL.put("cientifico", new Role("Científico",
                "Curioso y entusiasta, algo distraído. Investiga la infección y propone experimentos."));
        ALL.put("medico", new Role("Médico",
                "Sereno y compasivo. Vigila la salud, el agua y los infectados."));
        ALL.put("comerciante", new Role("Comerciante",
                "Astuto y simpático, todo lo mide en costos y ganancias."));
        ALL.put("ciudadano", new Role("Ciudadano",
                "Vecino corriente. Usa /npc rasgo para darle el carácter que quieras."));
    }
}
