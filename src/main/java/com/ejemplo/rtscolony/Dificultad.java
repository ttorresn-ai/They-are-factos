package com.ejemplo.rtscolony;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Dificultad configurable por mundo (T31). Java puro, sin Minecraft, para poder probar los
 * multiplicadores y la compatibilidad de guardado. {@link #NORMAL} es el valor por defecto de las
 * partidas anteriores: todos sus multiplicadores son 100 % y no alteran ningún cálculo existente.
 */
public enum Dificultad {
    FACIL("Fácil", "Hordas y mantenimiento -15 %", 85, 85, 100, 85, 100),
    NORMAL("Normal", "Valores actuales", 100, 100, 100, 100, 100),
    DESPIADADO("Despiadado", "Hordas y ruido +25 %, botín de ruinas -15 %", 125, 125, 125, 100, 85);

    /** Tamaño (y tope de marchadores) de las hordas en porcentaje. */
    public final int hordeSizePercent;
    /** Frecuencia de hordas en porcentaje: más frecuencia = intervalos más cortos. */
    public final int hordeFrequencyPercent;
    /** Ruido acumulado en porcentaje. */
    public final int noisePercent;
    /** Mantenimiento diario de edificios y tropas en porcentaje. */
    public final int upkeepPercent;
    /** Botín de ruinas en porcentaje. */
    public final int ruinLootPercent;

    public final String label;
    public final String description;

    Dificultad(String label, String description, int hordeSizePercent, int hordeFrequencyPercent,
               int noisePercent, int upkeepPercent, int ruinLootPercent) {
        this.label = label;
        this.description = description;
        this.hordeSizePercent = hordeSizePercent;
        this.hordeFrequencyPercent = hordeFrequencyPercent;
        this.noisePercent = noisePercent;
        this.upkeepPercent = upkeepPercent;
        this.ruinLootPercent = ruinLootPercent;
    }

    /** Carga tolerante desde NBT: ausente o desconocida deja la partida antigua en Normal. */
    public static Dificultad saved(String name) {
        if (name == null || name.isBlank()) return NORMAL;
        try {
            return valueOf(name);
        } catch (IllegalArgumentException e) {
            return NORMAL;
        }
    }

    /** Nombre en español para el comando (/rtscolony dificultad), sin distinguir tildes ni mayúsculas. */
    public static Dificultad of(String text) {
        if (text == null) return null;
        String plain = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").trim();
        for (Dificultad d : values()) {
            String name = d.name().toLowerCase(Locale.ROOT);
            String label = Normalizer.normalize(d.label.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "");
            if (name.equals(plain) || label.equals(plain)) return d;
        }
        return null;
    }

    /** Redondeo al entero más cercano; un valor positivo nunca queda en 0. */
    private static int scale(int base, int percent) {
        if (base <= 0) return Math.max(0, base);
        if (percent == 100) return base;
        return Math.max(1, (base * percent + 50) / 100);
    }

    /** Tamaño de horda resultante: Fácil -15 %, Normal igual, Despiadado +25 %. */
    public int hordeSize(int base) {
        return scale(base, hordeSizePercent);
    }

    /** Ruido acumulado por un disparo o explosión: solo Despiadado lo aumenta un 25 %. */
    public int noise(int loudness) {
        return scale(loudness, noisePercent);
    }

    /** Mantenimiento diario: Fácil lo abarata un 15 %, redondeado y nunca gratuito si era positivo. */
    public int upkeep(int baseGold) {
        return scale(baseGold, upkeepPercent);
    }

    /** Intervalo en ticks entre hordas: Fácil espera más (frecuencia -15 %), Despiadado menos (+25 %). */
    public int hordeInterval(int baseTicks) {
        if (baseTicks <= 0) return 0;
        if (hordeFrequencyPercent == 100) return baseTicks;
        return Math.max(1, (baseTicks * 100 + hordeFrequencyPercent / 2) / hordeFrequencyPercent);
    }

    /** Recompensa de una ruina: Despiadado la reduce un 15 %, Normal no cambia nada. */
    public int ruinLoot(int base) {
        return scale(base, ruinLootPercent);
    }

    /** Aplica el multiplicador de botín a cada recurso de una recompensa de ruina. */
    public int[] ruinLoot(int[] base) {
        if (base == null) return null;
        int[] out = new int[base.length];
        for (int i = 0; i < base.length; i++) out[i] = ruinLoot(base[i]);
        return out;
    }
}
