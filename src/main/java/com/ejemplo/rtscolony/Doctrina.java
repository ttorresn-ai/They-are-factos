package com.ejemplo.rtscolony;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Doctrina de la colonia (T29): una sola doctrina activa a la vez. Java puro, sin Minecraft, para
 * poder probar multiplicadores y compatibilidad de guardado. {@link #NINGUNA} es el valor por
 * defecto de las partidas anteriores: no altera ningún cálculo.
 */
public enum Doctrina {
    NINGUNA("Sin doctrina", "Sin bonificación"),
    INDUSTRIAL("Industrial", "Producción de recursos +10 %"),
    MILITAR("Militar", "Mantenimiento de tropas -10 %"),
    CIENTIFICA("Científica", "Investigación -15 % de tiempo");

    public static final int PRODUCTION_BONUS_PERCENT = 10;
    public static final int ARMY_UPKEEP_DISCOUNT_PERCENT = 10;
    public static final int RESEARCH_TIME_DISCOUNT_PERCENT = 15;
    /** Costo en oro para cambiar de una doctrina ya elegida a otra; la primera es gratis. */
    public static final int CHANGE_COST_GOLD = 300;

    public final String label;
    public final String description;

    Doctrina(String label, String description) {
        this.label = label;
        this.description = description;
    }

    /** Una doctrina activa: las tres estrategias elegibles, nunca {@link #NINGUNA}. */
    public boolean chosen() {
        return this != NINGUNA;
    }

    /** Carga tolerante desde NBT: ausente o desconocida deja la partida antigua sin doctrina. */
    public static Doctrina saved(String name) {
        if (name == null || name.isBlank()) return NINGUNA;
        try {
            return valueOf(name);
        } catch (IllegalArgumentException e) {
            return NINGUNA;
        }
    }

    /** Nombre en español para el comando (/rtscolony doctrina), sin distinguir tildes ni mayúsculas. */
    public static Doctrina of(String text) {
        if (text == null) return null;
        String plain = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").trim();
        for (Doctrina d : values()) {
            if (d.chosen() && d.name().toLowerCase(Locale.ROOT).equals(plain)) return d;
        }
        return null;
    }

    /** Oro que cuesta proclamar la doctrina indicada: 0 si aún no había ninguna elegida. */
    public static int changeCost(Doctrina current) {
        return current == null || current == NINGUNA ? 0 : CHANGE_COST_GOLD;
    }

    /** Producción por ciclo de un productor de recursos: +10 % solo con Industrial. */
    public static int production(int base, Doctrina d) {
        if (base <= 0) return Math.max(0, base);
        if (d != INDUSTRIAL) return base;
        return base * (100 + PRODUCTION_BONUS_PERCENT) / 100;
    }

    /** Mantenimiento diario de tropas: -10 % redondeado al oro más cercano solo con Militar. */
    public static int armyUpkeep(int baseGold, Doctrina d) {
        if (baseGold <= 0) return 0;
        if (d != MILITAR) return baseGold;
        return (baseGold * (100 - ARMY_UPKEEP_DISCOUNT_PERCENT) + 50) / 100;
    }

    /** Puntos de investigación necesarios para terminar; Científica recorta un 15 % el tiempo. */
    public static int requiredStudyPoints(int baseSeconds, Doctrina d) {
        if (baseSeconds <= 0) return 0;
        int base = baseSeconds * Services.STUDY_POINTS_PER_SECOND;
        if (d != CIENTIFICA) return base;
        return base * (100 - RESEARCH_TIME_DISCOUNT_PERCENT) / 100;
    }

    /** Un segundo de investigación con el bono de la Escuela y la doctrina activa. */
    public static int advanceStudy(int points, int baseSeconds, int schoolBonusPercent, Doctrina d) {
        int total = requiredStudyPoints(baseSeconds, d);
        int bonus = Math.max(0, Math.min(100, schoolBonusPercent));
        int next = Math.max(0, points)
                + Services.STUDY_POINTS_PER_SECOND * (100 + bonus) / 100;
        return Math.min(total, next);
    }

    public static boolean studyDone(int points, int baseSeconds, Doctrina d) {
        return points >= requiredStudyPoints(baseSeconds, d);
    }
}
