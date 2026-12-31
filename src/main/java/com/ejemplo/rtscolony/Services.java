package com.ejemplo.rtscolony;

/**
 * Efectos de los servicios cívicos (Escuela y Hospital). Java puro, sin Minecraft, para poder probarlo.
 * La Escuela acelera la investigación de la colonia según su nivel si tiene obreros; el Hospital cura
 * a las tropas vivas que están cerca de él según su nivel si tiene obreros.
 */
public final class Services {
    private Services() {}

    /** Puntos de investigación por segundo base (100 = 1 s de investigación sin bonos). */
    public static final int STUDY_POINTS_PER_SECOND = 100;
    public static final int SCHOOL_JOBS = 4;
    public static final int HOSPITAL_JOBS = 6;
    public static final int SCHOOL_BONUS_PER_LEVEL = 20;
    public static final int SCHOOL_BONUS_MAX = 60;
    public static final int HOSPITAL_PERIOD_SECONDS = 5;
    public static final int HOSPITAL_HEAL_PER_LEVEL = 1;
    public static final int HOSPITAL_RADIUS = 24;

    /** Bono porcentual de velocidad de investigación; 0 si la Escuela no tiene obreros. */
    public static int schoolBonus(int level, boolean staffed) {
        if (!staffed || level <= 0) return 0;
        return Math.min(SCHOOL_BONUS_MAX, SCHOOL_BONUS_PER_LEVEL * Math.min(BuildingType.MAX_LEVEL, level));
    }

    /** Avance de un segundo de investigación, en puntos; nunca pasa de la duración base. */
    public static int advanceStudy(int points, int baseSeconds, int bonusPercent) {
        int bonus = Math.max(0, Math.min(100, bonusPercent));
        int total = baseSeconds * STUDY_POINTS_PER_SECOND;
        int next = Math.max(0, points) + STUDY_POINTS_PER_SECOND * (100 + bonus) / 100;
        return Math.min(total, next);
    }

    public static boolean studyDone(int points, int baseSeconds) {
        return points >= baseSeconds * STUDY_POINTS_PER_SECOND;
    }

    /** Segundos equivalentes que se muestran en la interfaz. */
    public static int studiedSeconds(int points) {
        return Math.max(0, points / STUDY_POINTS_PER_SECOND);
    }

    /** Convierte el "studied" en segundos de una partida antigua a puntos (100 por segundo). */
    public static int migrateStudyPoints(int oldSeconds) {
        return Math.max(0, oldSeconds) * STUDY_POINTS_PER_SECOND;
    }

    /** Duración efectiva en segundos de una investigación con el bono de la Escuela (redondea arriba). */
    public static int effectiveSeconds(int baseSeconds, int bonusPercent) {
        int bonus = Math.max(0, Math.min(100, bonusPercent));
        return Math.max(1, (baseSeconds * 100 + 100 + bonus - 1) / (100 + bonus));
    }

    /** Vida que cura el Hospital por latido de 5 s a cada tropa viva dentro de su radio; 0 sin obreros. */
    public static int hospitalHeal(int level, boolean staffed) {
        if (!staffed || level <= 0) return 0;
        return Math.min(BuildingType.MAX_LEVEL, level) * HOSPITAL_HEAL_PER_LEVEL;
    }
}
