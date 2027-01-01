package com.ejemplo.rtscolony;

/**
 * Reglas puras de lategame para los edificios avanzados (T39): Torre de Radar, Planta de Energía y Búnker.
 * Sin clases de Minecraft para poder probar alcance, avisos, combustible, prioridad eléctrica y blindaje.
 * Las partidas anteriores no tienen estado nuevo (combustible ausente = planta normal, sin objetivo = ninguno).
 */
public final class Lategame {
    private Lategame() {}

    // ---------- Torre de Radar ----------

    /** Distancia mínima del objetivo marcado al radar para no bombardear la propia colonia. */
    public static final int RADAR_MIN_TARGET_DISTANCE = 96;
    /** Segundos de antelación del segundo aviso de horda según nivel 1, 2 y 3. */
    private static final int[] RADAR_WARNING_LEAD_SECONDS = {60, 120, 180};
    /** Exploradores virtuales que aporta la propia torre analizando contactos; máximo 2. */
    public static final int RADAR_PASSIVE_SCOUTS_PER_LEVEL = 1;
    public static final int RADAR_PASSIVE_SCOUTS_MAX = 2;

    public static int radarLevel(int level) {
        return Math.max(1, Math.min(BuildingType.MAX_LEVEL, level));
    }

    /** Alcance de detección en metros por nivel (coincide con el Radar existente). */
    public static int radarRange(int level) {
        return switch (radarLevel(level)) {
            case 1 -> 400;
            case 2 -> 650;
            default -> 900;
        };
    }

    /** Antelación del aviso cercano de horda: 60 s, 120 s o 180 s según el nivel de la torre. */
    public static int radarWarningLeadSeconds(int level) {
        return RADAR_WARNING_LEAD_SECONDS[radarLevel(level) - 1];
    }

    /** Contactos que la torre identifica por sí misma sin gastar exploradores contratados. */
    public static int radarPassiveScouts(int level) {
        if (level <= 1) return 0;
        return Math.min(RADAR_PASSIVE_SCOUTS_MAX, (level - 1) * RADAR_PASSIVE_SCOUTS_PER_LEVEL);
    }

    /** Un objetivo de bombardeo debe estar fuera del casco urbano y dentro del alcance del radar. */
    public static boolean validRadarTarget(int radarLevel, double distance) {
        return distance >= RADAR_MIN_TARGET_DISTANCE && distance <= radarRange(radarLevel);
    }

    /** Alcance máximo del silo de misiles para disparar a un objetivo marcado (igual que su alcance normal). */
    public static double radarStrikeRange(int siloLevel) {
        int lv = Math.max(1, Math.min(BuildingType.MAX_LEVEL, siloLevel));
        return 250 + 75.0 * lv;
    }

    /** El radar guía el misil si el objetivo sigue en su alcance y queda al alcance del silo. */
    public static boolean radarCanGuideStrike(int radarLevel, double radarToTarget, double siloToTarget,
                                               int siloLevel) {
        return validRadarTarget(radarLevel, radarToTarget) && siloToTarget <= radarStrikeRange(siloLevel);
    }

    // ---------- Planta de Energía ----------

    /** Salida base por nivel (comportamiento anterior a T39). */
    public static final int PLANT_BASE_OUTPUT = 120;
    /** Extra de salida por nivel al quemar carbón en el ciclo de 30 s. */
    public static final int PLANT_FUEL_BONUS_OUTPUT = 60;
    /** Carbón por nivel y ciclo para sobrealimentar la planta. */
    public static final int PLANT_FUEL_COAL_PER_LEVEL = 2;

    private static int plantLevel(int level) {
        return Math.max(0, Math.min(BuildingType.MAX_LEVEL, level));
    }

    public static int plantBaseOutput(int level) {
        return PLANT_BASE_OUTPUT * plantLevel(level);
    }

    public static int plantFuelBonus(int level) {
        return PLANT_FUEL_BONUS_OUTPUT * plantLevel(level);
    }

    public static int plantOutput(int level, boolean fueled) {
        return plantBaseOutput(level) + (fueled ? plantFuelBonus(level) : 0);
    }

    /** Carbón que consume una planta por ciclo para mantenerse sobrealimentada. */
    public static int plantFuelCost(int level) {
        int lv = plantLevel(level);
        return lv == 0 ? 0 : PLANT_FUEL_COAL_PER_LEVEL * lv;
    }

    /**
     * Circuitos esenciales (radar, torretas automáticas y ballestas): siguen con luz durante un apagón
     * si al menos una planta está sobrealimentada con carbón. Sin combustible todo funciona como antes.
     */
    public static boolean essentialPowered(boolean blackout, boolean fueledPlant) {
        return !blackout || fueledPlant;
    }

    // ---------- Búnker ----------

    public static final int BUNKER_DAMAGE_REDUCTION_BASE = 40;
    public static final int BUNKER_DAMAGE_REDUCTION_PER_LEVEL = 10;
    public static final int BUNKER_DAMAGE_REDUCTION_MAX = 60;
    public static final int BUNKER_BASE_SLOTS = 8;
    public static final int BUNKER_RANGE_BONUS = 8;

    private static int bunkerLevel(int level) {
        return Math.max(0, Math.min(BuildingType.MAX_LEVEL, level));
    }

    /** Porcentaje de daño que absorbe el hormigón armado: 40 %, 50 % o 60 % según nivel. */
    public static int bunkerDamageReductionPercent(int level) {
        if (level <= 0) return 0;
        int lv = bunkerLevel(level);
        return Math.min(BUNKER_DAMAGE_REDUCTION_MAX,
                BUNKER_DAMAGE_REDUCTION_BASE + BUNKER_DAMAGE_REDUCTION_PER_LEVEL * (lv - 1));
    }

    /** Daño efectivo recibido por un Búnker; un ataque positivo nunca se queda en 0. */
    public static int bunkerDamageTaken(int amount, int level) {
        if (amount <= 0 || level <= 0) return Math.max(0, amount);
        int reduction = bunkerDamageReductionPercent(level);
        return Math.max(1, (amount * (100 - reduction) + 99) / 100);
    }

    /** Plazas de guarnición del Búnker por nivel (8, 10 y 12). */
    public static int bunkerSlots(int level) {
        int lv = bunkerLevel(level);
        return lv == 0 ? 0 : BUNKER_BASE_SLOTS + 2 * (lv - 1);
    }

    /** Alcance extra para las tropas atrincheradas en el puesto elevado del Búnker. */
    public static int bunkerRangeBonus(int level) {
        return level <= 0 ? 0 : BUNKER_RANGE_BONUS + 2 * (bunkerLevel(level) - 1);
    }
}
