package com.ejemplo.rtscolony;

/**
 * Efectos de las investigaciones de mejora (T28). Java puro, sin Minecraft, para poder probarlos.
 * Logística de campaña abarata el mantenimiento diario; Pólvora mejorada sube un poco el daño
 * de los ataques y defensas que usan pólvora.
 */
public final class ResearchEffects {
    private ResearchEffects() {}

    public static final int CAMPAIGN_UPKEEP_DISCOUNT_PERCENT = 10;
    public static final int IMPROVED_POWDER_BONUS_PERCENT = 10;

    /** Mantenimiento diario con Logística de campaña: -10 %, redondeado al oro más cercano. */
    public static int campaignUpkeep(int baseGold) {
        if (baseGold <= 0) return 0;
        return (baseGold * (100 - CAMPAIGN_UPKEEP_DISCOUNT_PERCENT) + 50) / 100;
    }

    /** Mantenimiento de las tropas; sin la investigación devuelve el valor base intacto. */
    public static int armyUpkeep(int baseGold, boolean campaignLogistics) {
        if (baseGold <= 0) return 0;
        return campaignLogistics ? campaignUpkeep(baseGold) : baseGold;
    }

    /** Ataques que usan pólvora: armas de fuego, granadas/explosivos y perros bomba. */
    public static boolean powderAttack(UnitKind kind) {
        return kind != null && (kind.attack == UnitKind.Attack.GUN
                || kind.attack == UnitKind.Attack.GRENADE
                || kind.attack == UnitKind.Attack.BOMB);
    }

    /** Daño con Pólvora mejorada: +10 % solo a ataques de pólvora; el resto no cambia. */
    public static float powderDamage(float base, UnitKind kind, boolean improvedPowder) {
        if (base <= 0) return 0;
        if (!improvedPowder || !powderAttack(kind)) return base;
        return base * (100 + IMPROVED_POWDER_BONUS_PERCENT) / 100F;
    }

    /** Defensas automáticas de pólvora (nido, torreta, silo, misiles y dirigibles). */
    public static float powderDefenseDamage(float base, boolean improvedPowder) {
        if (base <= 0) return 0;
        if (!improvedPowder) return base;
        return base * (100 + IMPROVED_POWDER_BONUS_PERCENT) / 100F;
    }

    /** Texto corto en español del efecto de una investigación de mejora, o null si no es de este grupo. */
    public static String description(Research r) {
        if (r == Research.CAMPAIGN_LOGISTICS) {
            return "Efecto: -" + CAMPAIGN_UPKEEP_DISCOUNT_PERCENT
                    + " % mantenimiento diario de edificios y tropas";
        }
        if (r == Research.IMPROVED_POWDER) {
            return "Efecto: +" + IMPROVED_POWDER_BONUS_PERCENT
                    + " % daño de ataques con pólvora y defensas de fuego";
        }
        return null;
    }
}
