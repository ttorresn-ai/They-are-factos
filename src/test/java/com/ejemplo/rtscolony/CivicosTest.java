package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T37: Banco (interés y préstamos), Hospital (triaje y civiles heridos) y sus reglas puras. */
class CivicosTest {
    @Test
    void bankPaysBaseIncomePlusInterestOnReserves() {
        assertEquals(0, Civicos.bankInterest(0, 1));
        assertEquals(0, Civicos.bankInterest(1000, 0));
        assertEquals(0, Civicos.bankInterest(-500, 2));
        assertEquals(0, Civicos.bankInterest(50, 1)); // 0,5 % redondeado abajo: aún no llega a 1 oro
        assertEquals(10, Civicos.bankInterest(1000, 1));
        assertEquals(20, Civicos.bankInterest(1000, 2));
        assertEquals(30, Civicos.bankInterest(1000, 3));
        assertTrue(Civicos.bankInterest(500, 3) > Civicos.bankInterest(500, 1));
        // El tope por nivel evita que un almacén enorme pague intereses desmedidos.
        assertEquals(100, Civicos.bankInterest(1_000_000, 1));
        assertEquals(300, Civicos.bankInterest(1_000_000, 3));

        assertEquals(150, Civicos.bankDailyIncome(1, 0));
        assertEquals(160, Civicos.bankDailyIncome(1, 1000));
        assertEquals(0, Civicos.bankDailyIncome(0, 1000));

        List<Economy.Unit> units = List.of(new Economy.Unit(BuildingType.BANK, 1, new int[9]));
        int[] stock = new int[8];
        stock[Economy.Resource.GOLD.ordinal()] = 1000;
        Economy.Report withGold = Economy.cycle(units, 4, stock, false);
        assertTrue(withGold.staffed()[0]);
        assertEquals(160, withGold.income());
        Economy.Report poor = Economy.cycle(units, 4, new int[8], false);
        assertEquals(150, poor.income());
        Economy.Report noWorkers = Economy.cycle(units, 3, stock, false);
        assertEquals(0, noWorkers.income());
    }

    @Test
    void loansAreCappedAndRepaidInDailyInstallments() {
        assertEquals(0, Civicos.loanLimit(0));
        assertEquals(250, Civicos.loanLimit(1));
        assertEquals(500, Civicos.loanLimit(2));
        assertEquals(750, Civicos.loanLimit(9)); // máximo nivel 3

        assertEquals(0, Civicos.loanDebt(0));
        assertEquals(120, Civicos.loanDebt(100));
        assertEquals(240, Civicos.loanDebt(200));
        assertEquals(122, Civicos.loanDebt(101)); // 121,2 redondeado hacia arriba
        assertEquals(0, Civicos.loanDailyDue(0));
        assertEquals(24, Civicos.loanDailyDue(120));
        assertEquals(1, Civicos.loanDailyDue(1));
        assertTrue(Civicos.loanDailyDue(240) > Civicos.loanDailyDue(120));

        Civicos.Payment full = Civicos.repayLoan(120, 1000);
        assertEquals(24, full.paid());
        assertEquals(96, full.debtLeft());
        assertEquals(976, full.goldLeft());

        Civicos.Payment partial = Civicos.repayLoan(120, 10);
        assertEquals(10, partial.paid());
        assertEquals(110, partial.debtLeft());
        assertEquals(0, partial.goldLeft());

        Civicos.Payment nothing = Civicos.repayLoan(120, 0);
        assertEquals(0, nothing.paid());
        assertEquals(120, nothing.debtLeft());
        assertEquals(0, nothing.goldLeft());

        int debt = 120, gold = 200;
        int days = 0, previous = debt;
        while (debt > 0 && days < 50) {
            Civicos.Payment p = Civicos.repayLoan(debt, gold);
            debt = p.debtLeft();
            gold = p.goldLeft();
            days++;
            assertTrue(debt < previous, "cada día baja la deuda");
            previous = debt;
        }
        assertEquals(0, debt, "el préstamo se liquida con el oro disponible");
        assertTrue(days > 1, "se paga en varias cuotas diarias");
        assertEquals(80, gold, "se devuelve el capital más el 20 % de recargo");
    }

    @Test
    void hospitalReducesTroopCasualtiesOnlyWhenStaffedAndPowered() {
        assertEquals(0, Civicos.hospitalCasualtySavePercent(1, false, true));
        assertEquals(0, Civicos.hospitalCasualtySavePercent(3, true, false));
        assertEquals(0, Civicos.hospitalCasualtySavePercent(0, true, true));
        assertEquals(10, Civicos.hospitalCasualtySavePercent(1, true, true));
        assertEquals(20, Civicos.hospitalCasualtySavePercent(2, true, true));
        assertEquals(30, Civicos.hospitalCasualtySavePercent(3, true, true));
        assertEquals(30, Civicos.hospitalCasualtySavePercent(9, true, true));

        assertFalse(Civicos.hospitalSavesCasualty(1, true, true, 10));
        assertTrue(Civicos.hospitalSavesCasualty(1, true, true, 9));
        assertTrue(Civicos.hospitalSavesCasualty(3, true, true, 29));
        assertFalse(Civicos.hospitalSavesCasualty(3, true, true, 30));
        assertFalse(Civicos.hospitalSavesCasualty(3, false, true, 0));
        assertFalse(Civicos.hospitalSavesCasualty(3, true, false, 0));
        assertFalse(Civicos.hospitalSavesCasualty(1, true, true, -1));
    }

    @Test
    void hospitalAcceleratesWoundedCivilRecovery() {
        assertEquals(20, Civicos.civilCureTicksPerSecond(20, 0, true, true));
        assertEquals(20, Civicos.civilCureTicksPerSecond(20, 2, false, true));
        assertEquals(20, Civicos.civilCureTicksPerSecond(20, 2, true, false));
        assertEquals(40, Civicos.civilCureTicksPerSecond(20, 1, true, true));
        assertEquals(60, Civicos.civilCureTicksPerSecond(20, 2, true, true));
        assertEquals(80, Civicos.civilCureTicksPerSecond(20, 3, true, true));
        assertTrue(Civicos.civilCureTicksPerSecond(20, 2, true, true)
                > Civicos.civilCureTicksPerSecond(20, 1, true, true));
    }
}
