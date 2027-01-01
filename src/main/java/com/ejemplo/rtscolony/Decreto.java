package com.ejemplo.rtscolony;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Decretos cívicos del Ayuntamiento (T37). Solo hay uno activo a la vez y ninguno por defecto en las
 * partidas anteriores. Cada decreto cambia una regla real y tiene una contrapartida para que elegir importe.
 */
public enum Decreto {
    NINGUNO("Sin decreto", "Sin efecto", 100, 0, 0, false),
    RACIONES("Raciones de guerra", "Producción +8 %, moral objetivo -6", 108, -6, 0, false),
    TOQUE_DE_QUEDA("Toque de queda", "Moral objetivo +4; evita deserciones salvo en crisis extrema",
            100, 4, 0, true),
    SERVICIO_CIVICO("Servicio cívico", "Investigación +10 %, producción -5 %", 95, 0, 10, false);

    /** Costo en oro para cambiar de un decreto ya activo a otro; el primero es gratis. */
    public static final int CHANGE_COST_GOLD = 100;

    public final String label;
    public final String description;
    public final int productionPercent;
    public final int moralOffset;
    public final int researchBonusPercent;
    public final boolean desertionRelief;

    Decreto(String label, String description, int productionPercent, int moralOffset,
            int researchBonusPercent, boolean desertionRelief) {
        this.label = label;
        this.description = description;
        this.productionPercent = productionPercent;
        this.moralOffset = moralOffset;
        this.researchBonusPercent = researchBonusPercent;
        this.desertionRelief = desertionRelief;
    }

    public boolean chosen() {
        return this != NINGUNO;
    }

    /** Carga tolerante desde NBT: ausente o desconocida deja la partida sin decreto. */
    public static Decreto saved(String name) {
        if (name == null || name.isBlank()) return NINGUNO;
        try {
            return valueOf(name);
        } catch (IllegalArgumentException e) {
            return NINGUNO;
        }
    }

    /** Nombre en español para /rtscolony decreto, sin distinguir tildes ni mayúsculas. */
    public static Decreto of(String text) {
        if (text == null) return null;
        String plain = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").trim();
        for (Decreto d : values()) {
            if (!d.chosen()) continue;
            String name = d.name().toLowerCase(Locale.ROOT);
            String label = Normalizer.normalize(d.label.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "");
            if (name.equals(plain) || label.equals(plain)) return d;
            if (d == TOQUE_DE_QUEDA && (plain.equals("toque") || plain.equals("toquedequeda"))) return d;
            if (d == SERVICIO_CIVICO && (plain.equals("servicio") || plain.equals("serviciocivico"))) return d;
            if (d == RACIONES && plain.equals("racion")) return d;
        }
        return null;
    }

    public static int changeCost(Decreto current) {
        return current == null || current == NINGUNO ? 0 : CHANGE_COST_GOLD;
    }

    /** Producción de recursos por ciclo: aplica el porcentaje del decreto con redondeo y mínimo 1. */
    public int production(int base) {
        if (base <= 0) return Math.max(0, base);
        if (productionPercent == 100) return base;
        return Math.max(1, (base * productionPercent + 50) / 100);
    }

    /** Ajusta el objetivo de moral de la ciudad quedándolo entre 0 y 100. */
    public int moralTarget(int base) {
        return Moral.normalizar(base + moralOffset);
    }

    /** Puntos porcentuales extra de velocidad de investigación (se suman al bono de la Escuela). */
    public int researchBonus() {
        return researchBonusPercent;
    }

    /** Deserciones al cambiar el día; Toque de queda las suaviza sin eliminarlas en crisis extrema. */
    public int deserters(int moral, int population) {
        if (!desertionRelief) return Moral.desertores(moral, population);
        if (population <= 0) return 0;
        int m = Moral.normalizar(moral);
        if (m > Moral.UMBRAL_CRITICO) return 0;
        return m <= 10 ? Math.min(population, 1) : 0;
    }
}
