package com.ejemplo.rtscolony;

/**
 * Reglas puras de los edificios cívicos (T37): Banco, Hospital y los servicios de Escuela/Ayuntamiento.
 * Sin clases de Minecraft para poder probar intereses, préstamos, triaje y recuperación de heridos.
 * Las partidas antiguas no tienen deuda ni hospital activo: los valores por defecto son 0 y no alteran nada.
 */
public final class Civicos {
    private Civicos() {}

    /** Ingreso base del Banco por nivel y día (comportamiento anterior a T37). */
    public static final int BANK_BASE_DAILY_GOLD = 150;
    /** Interés diario sobre el oro guardado: 1 % del oro por nivel del Banco. */
    public static final int BANK_INTEREST_PERCENT_PER_LEVEL = 1;
    /** Tope del interés diario por nivel para que un almacén enorme no rompa la economía. */
    public static final int BANK_INTEREST_CAP_PER_LEVEL = 100;
    /** Préstamo máximo por nivel de Banco. */
    public static final int LOAN_LIMIT_PER_LEVEL = 250;
    /** Recargo total del préstamo al devolverlo: 20 %. */
    public static final int LOAN_INTEREST_PERCENT = 20;
    /** La cuota diaria es un quinto de la deuda restante (se liquida en pocas semanas como mucho). */
    public static final int LOAN_REPAY_DIVISOR = 5;

    /** El Hospital reduce las bajas de tropas un 10 % por nivel, hasta un 30 %. */
    public static final int HOSPITAL_CASUALTY_SAVE_PER_LEVEL = 10;
    public static final int HOSPITAL_CASUALTY_SAVE_MAX = 30;
    /** Tras un triaje salvado, la misma tropa no vuelve a salvarse hasta pasados 2 minutos. */
    public static final int HOSPITAL_TRIAGE_COOLDOWN_TICKS = 2400;
    /** Radio en bloques donde el Hospital acelera la recuperación de civiles heridos. */
    public static final int HOSPITAL_CIVIL_RADIUS = 24;

    /** Interés diario que produce un Banco con obreros según el oro guardado en la colonia. */
    public static int bankInterest(int goldReserve, int level) {
        if (goldReserve <= 0 || level <= 0) return 0;
        int lvl = Math.min(BuildingType.MAX_LEVEL, level);
        int cap = BANK_INTEREST_CAP_PER_LEVEL * lvl;
        int interest = goldReserve * BANK_INTEREST_PERCENT_PER_LEVEL * lvl / 100;
        return Math.min(cap, interest);
    }

    /** Ingreso diario total del Banco: 150 oro/nivel más el interés sobre las reservas. */
    public static int bankDailyIncome(int level, int goldReserve) {
        if (level <= 0) return 0;
        return BANK_BASE_DAILY_GOLD * Math.min(BuildingType.MAX_LEVEL, level) + bankInterest(goldReserve, level);
    }

    /** Préstamo máximo que concede un Banco de ese nivel; 0 si no hay Banco activo. */
    public static int loanLimit(int bankLevel) {
        if (bankLevel <= 0) return 0;
        return LOAN_LIMIT_PER_LEVEL * Math.min(BuildingType.MAX_LEVEL, bankLevel);
    }

    /** Deuda total (capital + 20 % de recargo) que genera pedir prestado {@code principal} oro. */
    public static int loanDebt(int principal) {
        if (principal <= 0) return 0;
        return (principal * (100 + LOAN_INTEREST_PERCENT) + 99) / 100;
    }

    /** Cuota diaria = un quinto de la deuda restante, redondeada al alza; nunca es 0 si hay deuda. */
    public static int loanDailyDue(int debt) {
        if (debt <= 0) return 0;
        return Math.max(1, (debt + LOAN_REPAY_DIVISOR - 1) / LOAN_REPAY_DIVISOR);
    }

    public record Payment(int paid, int debtLeft, int goldLeft) {}

    /** Paga la cuota diaria de la deuda con el oro disponible; si no alcanza, paga lo que puede. */
    public static Payment repayLoan(int debt, int gold) {
        int d = Math.max(0, debt), g = Math.max(0, gold);
        int due = Math.min(d, loanDailyDue(d));
        int paid = Math.min(g, due);
        return new Payment(paid, d - paid, g - paid);
    }

    /** Porcentaje de bajas de tropas evitadas por un Hospital con obreros y energía. */
    public static int hospitalCasualtySavePercent(int level, boolean staffed, boolean powered) {
        if (!staffed || !powered || level <= 0) return 0;
        return Math.min(HOSPITAL_CASUALTY_SAVE_MAX,
                HOSPITAL_CASUALTY_SAVE_PER_LEVEL * Math.min(BuildingType.MAX_LEVEL, level));
    }

    /** Tirada de triaje: {@code roll} debe estar entre 0 y 99; true si el Hospital salva la baja. */
    public static boolean hospitalSavesCasualty(int level, boolean staffed, boolean powered, int roll) {
        int percent = hospitalCasualtySavePercent(level, staffed, powered);
        return percent > 0 && roll >= 0 && roll < percent;
    }

    /** Ticks de incubación que descuenta un Hospital por segundo a un civil herido (base 20). */
    public static int civilCureTicksPerSecond(int baseTicks, int level, boolean staffed, boolean powered) {
        int base = Math.max(0, baseTicks);
        if (base <= 0 || !staffed || !powered || level <= 0) return base;
        return base * (1 + Math.min(BuildingType.MAX_LEVEL, level));
    }
}
