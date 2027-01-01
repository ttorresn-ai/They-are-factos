package com.ejemplo.rtscolony;

import java.util.Locale;

/**
 * Moral de la ciudad (T36). Java puro, sin Minecraft, para poder probar la fórmula, los efectos
 * y la compatibilidad de guardado. La moral va de 0 a 100; {@link #NEUTRAL} es el valor de las
 * partidas anteriores y no altera la producción ni la defensa.
 */
public final class Moral {
    private Moral() {}

    public static final int MIN = 0;
    public static final int MAX = 100;
    /** Valor neutro de partida: sin bonificaciones ni penalizaciones. */
    public static final int NEUTRAL = 60;

    /** A partir de aquí la moral es baja y reduce el rendimiento de los trabajadores. */
    public static final int UMBRAL_BAJO = 30;
    /** En crisis: además de rendir menos, puede haber deserciones al cambiar el día. */
    public static final int UMBRAL_CRITICO = 20;
    /** Moral alta: bonificación moderada de producción y defensa. */
    public static final int UMBRAL_ALTO = 70;
    /** Moral eufórica: bonificación máxima. */
    public static final int UMBRAL_EUFORIA = 85;
    /** Umbrales para los avisos épicos de subida y caída. */
    public static final int UMBRAL_AVISO_BAJO = 25;
    public static final int UMBRAL_AVISO_ALTO = 80;

    public static final int BAJAS_SOLDADOS_MAX = 50;
    public static final int BAJAS_CIVILES_MAX = 50;
    public static final int HORDAS_MAX = 20;

    /**
     * Datos que empujan la moral hacia un objetivo. {@code bocas} es la población civil más las
     * tropas; {@code luces} cuenta los postes de la red eléctrica; los edificios públicos sanos
     * suman y los dañados o infectados restan.
     */
    public record Factores(int comida, int bocas, int bajasSoldados, int bajasCiviles,
                           int hordasRecientes, boolean apagon, int luces,
                           int publicosSanos, int publicosDanados) {}

    public static int normalizar(int valor) {
        return Math.max(MIN, Math.min(MAX, valor));
    }

    /** Edificios que cuentan como servicios públicos para la moral. */
    public static boolean esPublico(BuildingType type) {
        if (type == null) return false;
        return switch (type) {
            case TOWN_HALL, SCHOOL, HOSPITAL, POLICE, FIRE, PARK, MARKET, BANK -> true;
            default -> false;
        };
    }

    /**
     * Objetivo de moral a partir del hambre, las bajas recientes, las hordas recientes, la luz y
     * los edificios públicos. El resultado siempre queda entre 0 y 100.
     */
    public static int objetivo(Factores f) {
        if (f == null) return NEUTRAL;
        int v = NEUTRAL;
        int bocas = Math.max(0, f.bocas());
        int comida = Math.max(0, f.comida());
        if (bocas > 0) {
            if (comida <= 0) v -= 25;               // hambre abierta
            else if (comida < bocas) v -= 12;       // despensa escasa
            else if (comida >= bocas * 2) v += 6;   // despensa holgada
        }
        v -= Math.min(20, Math.max(0, f.bajasSoldados()) * 2);
        v -= Math.min(24, Math.max(0, f.bajasCiviles()) * 3);
        v -= Math.min(18, Math.max(0, f.hordasRecientes()) * 6);
        if (f.apagon()) {
            v -= 12;
        } else if (f.luces() > 0) {
            v += Math.min(6, 2 + f.luces());
        }
        v += Math.min(15, Math.max(0, f.publicosSanos()) * 3);
        v -= Math.min(15, Math.max(0, f.publicosDanados()) * 3);
        return normalizar(v);
    }

    /** Acerca la moral actual al objetivo un punto por llamada (se llama una vez por segundo). */
    public static int actualizar(int actual, int objetivo) {
        return actualizar(actual, objetivo, 1);
    }

    /** Acerca la moral actual al objetivo como máximo {@code paso} puntos, sin pasarse. */
    public static int actualizar(int actual, int objetivo, int paso) {
        int a = normalizar(actual), o = normalizar(objetivo), p = Math.max(0, paso);
        if (a < o) return Math.min(o, a + p);
        if (a > o) return Math.max(o, a - p);
        return a;
    }

    /** Porcentaje de producción de los trabajadores según la moral (100 = sin cambios). */
    public static int produccionPercent(int moral) {
        int m = normalizar(moral);
        if (m <= 10) return 60;
        if (m <= UMBRAL_CRITICO) return 70;
        if (m < UMBRAL_BAJO) return 85;
        if (m >= UMBRAL_EUFORIA) return 115;
        if (m >= UMBRAL_ALTO) return 105;
        return 100;
    }

    /** Porcentaje de daño de las defensas y tropas según la moral (100 = sin cambios). */
    public static int defensaPercent(int moral) {
        int m = normalizar(moral);
        if (m <= 10) return 80;
        if (m <= UMBRAL_CRITICO) return 90;
        if (m >= UMBRAL_EUFORIA) return 115;
        if (m >= UMBRAL_ALTO) return 105;
        return 100;
    }

    /** Aplica la eficiencia de los trabajadores a una producción base. */
    public static int rendimiento(int base, int moral) {
        if (base <= 0) return Math.max(0, base);
        int pct = produccionPercent(moral);
        if (pct == 100) return base;
        return Math.max(1, (base * pct + 50) / 100);
    }

    /** Aplica la bonificación o penalización de defensa a un daño base. */
    public static float defensa(float base, int moral) {
        if (base <= 0F) return 0F;
        int pct = defensaPercent(moral);
        if (pct == 100) return base;
        return base * pct / 100F;
    }

    /** Colonos que abandonan la ciudad al cambiar el día por la moral baja. */
    public static int desertores(int moral, int poblacion) {
        if (poblacion <= 0) return 0;
        int m = normalizar(moral);
        if (m > UMBRAL_CRITICO) return 0;
        int cuantos = m <= 10 ? 2 : 1;
        return Math.min(poblacion, cuantos);
    }

    /** Nombre corto del tramo de moral, en español. */
    public static String estado(int moral) {
        int m = normalizar(moral);
        if (m <= UMBRAL_CRITICO) return "En crisis";
        if (m < UMBRAL_BAJO) return "Baja";
        if (m >= UMBRAL_EUFORIA) return "Euforia";
        if (m >= UMBRAL_ALTO) return "Alta";
        return "Estable";
    }

    /** Descripción breve del efecto activo, para el panel del Ayuntamiento y los informes. */
    public static String efectos(int moral) {
        int prod = produccionPercent(moral);
        int def = defensaPercent(moral);
        if (prod == 100 && def == 100) return "sin cambios";
        StringBuilder sb = new StringBuilder();
        if (prod != 100) {
            sb.append(prod > 100 ? "+" : "").append(prod - 100).append(" % producción");
        }
        if (def != 100) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(def > 100 ? "+" : "").append(def - 100).append(" % defensa");
        }
        return sb.toString();
    }

    /** Estado completo en una línea para chat y paneles. */
    public static String estadoCompleto(int moral) {
        int m = normalizar(moral);
        return String.format(Locale.ROOT, "%d/%d (%s): %s", m, MAX, estado(m), efectos(m));
    }
}
