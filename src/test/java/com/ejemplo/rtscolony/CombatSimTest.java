package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CombatSimTest {
    @Test
    void unitCostUsesReferenceResourcePrices() {
        assertEquals(20, CombatSim.unitCost(UnitKind.MILITIA)); // 10 madera + 10 comida
        assertEquals(35, CombatSim.unitCost(UnitKind.ARCHER)); // 25 madera + 10 comida
        assertEquals(60, CombatSim.unitCost(UnitKind.RIFLE)); // 30 + 20 + 10
        assertEquals(580, CombatSim.unitCost(UnitKind.COLOSSUS)); // 200 + 300 + 80
        // T13: el Alguacil pasó de 45 a 80 de coste (20 madera + 15 piedra + 45 comida).
        assertEquals(3 * 35 + 80, CombatSim.composition("Guardia inicial TACZ").costValue());
        assertEquals(8, CombatSim.composition("Guardia inicial TACZ").upkeep());
    }

    @Test
    void gunProfilesUseTaczData() {
        CombatSim.GunProfile rifle = CombatSim.gunProfile(UnitKind.RIFLE);
        assertNotNull(rifle);
        assertEquals("tacz:ak47", rifle.id());
        assertEquals(9, rifle.damage());
        assertEquals(600, rifle.rpm());
        assertEquals(0.25, rifle.armorIgnore(), 1e-9);
        assertEquals(30, rifle.magazine());
        assertEquals(52, rifle.reloadTicks()); // 2,6 s
        assertEquals(2.0, rifle.intervalTicks(), 1e-9); // automático: 1200 / 600

        CombatSim.GunProfile assault = CombatSim.gunProfile(UnitKind.ASSAULT);
        assertEquals(1.5, assault.intervalTicks(), 1e-9); // 800 rpm
        assertEquals(7, assault.damage());

        CombatSim.GunProfile gunner = CombatSim.gunProfile(UnitKind.GUNNER);
        assertEquals(75, gunner.magazine());
        assertEquals("tacz:m249", gunner.id());
        assertTrue(gunner.reloadTicks() > 100); // 7,57 s

        CombatSim.GunProfile sniper = CombatSim.gunProfile(UnitKind.SNIPER);
        assertEquals(50, sniper.damage());
        assertEquals(0.60, sniper.armorIgnore(), 1e-9);
        assertEquals(30, (int) sniper.intervalTicks()); // manda el cooldown de la unidad (30 ticks)
        assertEquals(65, sniper.reloadTicks());

        CombatSim.GunProfile shotgun = CombatSim.gunProfile(UnitKind.SHOTGUN);
        assertEquals(36, shotgun.damage());
        assertEquals(5, shotgun.magazine());
        assertEquals(8, (int) shotgun.intervalTicks()); // cooldown 8 ticks > 6,67 de 180 rpm
        assertEquals(110, shotgun.reloadTicks()); // 2,13 + 5 x 0,67 s

        CombatSim.GunProfile grenadier = CombatSim.gunProfile(UnitKind.GRENADIER);
        assertTrue(grenadier.explosive());
        assertEquals(6, grenadier.explosionRadius());
        assertEquals(50, grenadier.explosionDamage());
        assertEquals(1, grenadier.magazine());

        CombatSim.GunProfile marshal = CombatSim.gunProfile(UnitKind.MARSHAL);
        assertEquals(17, marshal.magazine());
        assertEquals(8, (int) marshal.intervalTicks()); // cooldown de unidad
        assertNull(CombatSim.gunProfile(UnitKind.MILITIA));
        assertNull(CombatSim.gunProfile(UnitKind.TESLA));
    }

    @Test
    void armorFormulaMatchesMinecraft21() {
        // Armadura 10, daño 4: reducción = (10 - 4/(2+2,5)) / 25.
        double expected = 4 * (1 - (10 - 4 / 4.5) / 25.0);
        assertEquals(expected, CombatSim.afterArmor(4, 10, 0), 1e-9);
        // 100 de armadura con daño alto se queda en 20 puntos (80 %).
        assertEquals(20, CombatSim.afterArmor(100, 100, 0), 1e-9);
        // Perforación total: sin reducción.
        assertEquals(10, CombatSim.afterArmor(10, 20, 1.0), 1e-9);
        assertEquals(0, CombatSim.afterArmor(0, 10, 0), 1e-9);
        // El Fusilero perfora el 25 % de la armadura.
        assertTrue(CombatSim.afterArmor(9, 10, 0.25) > CombatSim.afterArmor(9, 10, 0));
    }

    @Test
    void unitCardsReflectUnitKindAndReloads() {
        CombatSim.UnitCard militia = CombatSim.card(UnitKind.MILITIA);
        assertEquals(4.0, militia.dpsSingle(), 1e-9); // 4 de daño cada 20 ticks (1 s)
        assertEquals(20, militia.cost());
        assertEquals(0.2, militia.dpsPerCost(), 1e-9);
        assertEquals("cuerpo a cuerpo", militia.roleName());

        CombatSim.UnitCard archer = CombatSim.card(UnitKind.ARCHER);
        assertEquals(5 * 20.0 / 30.0, archer.dpsSingle(), 1e-9);

        CombatSim.UnitCard medic = CombatSim.card(UnitKind.MEDIC);
        assertEquals(0, medic.dpsSingle(), 1e-9);
        assertFalse(CombatSim.combatUnit(UnitKind.MEDIC));

        CombatSim.UnitCard rifle = CombatSim.card(UnitKind.RIFLE);
        // 30 balas x 9 / (29 x 0,1 s + 2,6 s) = 270 / 5,5.
        assertEquals(270.0 / 5.5, rifle.dpsSingle(), 1e-6);
        assertEquals(0.25, rifle.armorIgnore(), 1e-9);
        assertTrue(rifle.dpsPerCost() > 0.8);
    }

    @Test
    void battleIsDeterministicAndInitialGuardBeatsEarlyWave() {
        CombatSim.Composition guard = CombatSim.composition("Guardia inicial TACZ");
        CombatSim.Wave early = CombatSim.wave("Temprana (12)");
        CombatSim.BattleResult first = CombatSim.battle(guard, early);
        CombatSim.BattleResult second = CombatSim.battle(guard, early);
        assertEquals(first, second);
        assertTrue(first.victory());
        assertEquals(early.total(), first.enemiesKilled());
        assertEquals(4, first.survivors());
        assertEquals(185, first.costValue()); // 3 arqueros (35) + Alguacil (80) tras T13
        assertEquals(8, first.upkeep());
        assertEquals(4, first.initialDefenders());
        assertEquals(2, first.units().size()); // 3 arqueros + 1 alguacil agrupados por tipo
        assertTrue(first.damageDealt() > 0);
    }

    @Test
    void rifleDamagesCappedAtEnemyHealthAndNoOverkill() {
        CombatSim.Composition rifle = new CombatSim.Composition("1x Fusilero", List.of(UnitKind.RIFLE));
        CombatSim.Wave one = new CombatSim.Wave("Uno", List.of(new CombatSim.Stack(CombatSim.CARNE_FRESCA, 1)), 10);
        CombatSim.BattleResult r = CombatSim.battle(rifle, one);
        assertTrue(r.victory());
        assertEquals(1, r.enemiesKilled());
        assertEquals(14, r.damageDealt(), 1e-9); // vida de la carne fresca, sin contar el sobrante
        assertEquals(0, r.damageTaken(), 1e-9);
        assertEquals(1, r.survivors());
    }

    @Test
    void bombDogSacrificesItselfButClearsTheWave() {
        CombatSim.Composition dog = new CombatSim.Composition("1x Perro bomba", List.of(UnitKind.BOMB_DOG));
        CombatSim.Wave close = new CombatSim.Wave("Cerca", List.of(new CombatSim.Stack(CombatSim.CARNE_FRESCA, 6)), 1);
        CombatSim.BattleResult r = CombatSim.battle(dog, close);
        assertTrue(r.victory()); // todos los enemigos muertos aunque el perro se inmole
        assertEquals(0, r.survivors());
        assertEquals(6, r.enemiesKilled());
        assertEquals(84, r.damageDealt(), 1e-9); // 6 x 14 de vida
    }

    @Test
    void medicHealsAndEngineerRepairsWoundedAllies() {
        CombatSim.Composition withMedic = new CombatSim.Composition("Milicias + médico",
                List.of(UnitKind.MILITIA, UnitKind.MILITIA, UnitKind.MILITIA, UnitKind.MILITIA, UnitKind.MEDIC));
        CombatSim.Wave close = new CombatSim.Wave("Infectados", List.of(new CombatSim.Stack(CombatSim.INFECTADO, 10)), 6);
        CombatSim.BattleResult r = CombatSim.battle(withMedic, close);
        assertTrue(r.healingDone() > 0);
        CombatSim.UnitStat medic = r.units().stream().filter(u -> u.kind() == UnitKind.MEDIC).findFirst().orElseThrow();
        assertTrue(medic.healingDone() > 0);

        CombatSim.Composition withEngineer = new CombatSim.Composition("Coloso + ingeniero",
                List.of(UnitKind.COLOSSUS, UnitKind.ENGINEER));
        CombatSim.BattleResult e = CombatSim.battle(withEngineer, close);
        CombatSim.UnitStat engineer = e.units().stream().filter(u -> u.kind() == UnitKind.ENGINEER).findFirst().orElseThrow();
        assertTrue(engineer.healingDone() > 0);
    }

    @Test
    void drummerAppliesBuffInCombat() {
        CombatSim.Composition comp = new CombatSim.Composition("Milicias + tambor",
                List.of(UnitKind.MILITIA, UnitKind.MILITIA, UnitKind.MILITIA, UnitKind.MILITIA, UnitKind.DRUMMER));
        CombatSim.Wave close = new CombatSim.Wave("Infectados", List.of(new CombatSim.Stack(CombatSim.INFECTADO, 8)), 4);
        CombatSim.BattleResult r = CombatSim.battle(comp, close);
        CombatSim.UnitStat drum = r.units().stream().filter(u -> u.kind() == UnitKind.DRUMMER).findFirst().orElseThrow();
        assertTrue(drum.buffsApplied() > 0);
    }

    @Test
    void equalBudgetStacksRoundDownWithAtLeastOne() {
        assertEquals(5, CombatSim.pureStack(UnitKind.RIFLE, 300).units().size());
        assertEquals(15, CombatSim.pureStack(UnitKind.MILITIA, 300).units().size());
        assertEquals(1, CombatSim.pureStack(UnitKind.COLOSSUS, 300).units().size());
        assertEquals(580, CombatSim.pureStack(UnitKind.COLOSSUS, 300).costValue());
    }

    @Test
    void dominanceReportFlagsOutliersAndIsDeterministic() {
        List<CombatSim.Finding> first = CombatSim.dominanceReport();
        List<CombatSim.Finding> second = CombatSim.dominanceReport();
        assertEquals(first, second);
        assertFalse(first.isEmpty());
        assertTrue(first.stream().noneMatch(f -> f.kind().retired()));
        CombatSim.Finding rifle = first.stream().filter(f -> f.kind() == UnitKind.RIFLE).findFirst().orElseThrow();
        assertEquals("dominante", rifle.verdict());
        assertEquals(3, rifle.equalBudgetWins());
        CombatSim.Finding shield = first.stream().filter(f -> f.kind() == UnitKind.SHIELD).findFirst().orElseThrow();
        assertEquals("normal", shield.verdict()); // T13: antes era inútil/dudosa (0/3 a igual presupuesto)
        CombatSim.Finding medic = first.stream().filter(f -> f.kind() == UnitKind.MEDIC).findFirst().orElseThrow();
        assertEquals("apoyo", medic.verdict());
        assertEquals(0, medic.equalBudgetWins());
    }

    @Test
    void t13MarshalCostRemovesCheapPistolDominance() {
        // Antes (T8): coste 45, DPS/coste 0,273, ganaba 3/3 a igual presupuesto y era "dominante".
        assertEquals(80, CombatSim.unitCost(UnitKind.MARSHAL));
        assertEquals(2, UnitKind.MARSHAL.upkeep()); // el cambio en comida no altera el mantenimiento
        CombatSim.UnitCard marshal = CombatSim.card(UnitKind.MARSHAL);
        assertEquals(102.0 / 8.3, marshal.dpsSingle(), 1e-6); // 17 balas x 6 / (16 x 0,4 s + 1,9 s)
        assertEquals(102.0 / 8.3 / 80.0, marshal.dpsPerCost(), 1e-9); // antes 0,273
        assertTrue(marshal.dpsPerCost() > 0.14 && marshal.dpsPerCost() < 0.17);
        CombatSim.Composition stack = CombatSim.pureStack(UnitKind.MARSHAL, CombatSim.EQUAL_BUDGET);
        assertEquals(3, stack.units().size()); // antes cabían 6
        assertTrue(CombatSim.battle(stack, CombatSim.wave("Temprana (12)")).victory());
        assertTrue(CombatSim.battle(stack, CombatSim.wave("Ruido (32)")).victory());
        assertFalse(CombatSim.battle(stack, CombatSim.wave("Nido (60)")).victory());
        CombatSim.Finding finding = CombatSim.dominanceReport().stream()
                .filter(f -> f.kind() == UnitKind.MARSHAL).findFirst().orElseThrow();
        assertEquals("normal", finding.verdict());
        assertEquals(2, finding.equalBudgetWins());
    }

    @Test
    void t13ShieldAndAcidLeaveTheUselessBucket() {
        // Antidisturbios: vida 40 -> 60. Antes perdía 0/3 (0/5 en la oleada temprana); ahora gana 1/3.
        assertEquals(60, UnitKind.SHIELD.health);
        CombatSim.Composition shields = CombatSim.pureStack(UnitKind.SHIELD, CombatSim.EQUAL_BUDGET);
        assertEquals(5, shields.units().size());
        CombatSim.BattleResult shieldEarly = CombatSim.battle(shields, CombatSim.wave("Temprana (12)"));
        assertTrue(shieldEarly.victory());
        assertTrue(shieldEarly.survivors() >= 3); // antes 0/5
        assertFalse(CombatSim.battle(shields, CombatSim.wave("Ruido (32)")).victory());
        assertEquals(0.053, CombatSim.card(UnitKind.SHIELD).dpsPerCost(), 0.001);
        CombatSim.Finding shieldFinding = CombatSim.dominanceReport().stream()
                .filter(f -> f.kind() == UnitKind.SHIELD).findFirst().orElseThrow();
        assertEquals("normal", shieldFinding.verdict());

        // Químico: daño 4 -> 12. Antes DPS/coste 0,011 y 0/3; ahora 0,033 y gana 1/3 (duelo 6/6).
        assertEquals(12.0F, UnitKind.ACID.damage, 0.001F);
        CombatSim.UnitCard acid = CombatSim.card(UnitKind.ACID);
        assertEquals(12 * 20.0 / 45.0, acid.dpsSingle(), 1e-9);
        assertTrue(acid.dpsPerCost() >= 0.03);
        CombatSim.BattleResult acidDuel = CombatSim.duel(UnitKind.ACID);
        assertTrue(acidDuel.victory());
        assertEquals(6, acidDuel.enemiesKilled());
        CombatSim.Finding acidFinding = CombatSim.dominanceReport().stream()
                .filter(f -> f.kind() == UnitKind.ACID).findFirst().orElseThrow();
        assertEquals("normal", acidFinding.verdict());
        assertEquals(1, acidFinding.equalBudgetWins());

        assertTrue(CombatSim.dominanceReport().stream()
                .noneMatch(f -> f.verdict().equals("inútil/dudosa")));
    }

    @Test
    void wavesCompositionsAndEmplacementsAreWellFormed() {
        assertTrue(CombatSim.waves().size() >= 4);
        for (CombatSim.Wave w : CombatSim.waves()) {
            assertTrue(w.total() > 0);
            assertTrue(w.startDistance() > 2.5);
            for (CombatSim.Stack s : w.stacks()) {
                assertTrue(s.count() > 0);
                assertTrue(s.enemy().health() > 0);
                assertTrue(s.enemy().damage() > 0);
                assertTrue(s.enemy().speed() > 0);
                assertTrue(s.enemy().armor() >= 0);
            }
        }
        assertTrue(CombatSim.compositions().size() >= 8);
        for (CombatSim.Composition c : CombatSim.compositions()) {
            assertFalse(c.units().isEmpty());
            assertTrue(c.costValue() > 0);
            assertTrue(c.upkeep() >= 2);
        }
        List<CombatSim.Emplacement> emplacements = CombatSim.emplacements();
        assertTrue(emplacements.size() >= 5);
        CombatSim.Emplacement mg = emplacements.stream().filter(e -> e.name().contains("Nido")).findFirst().orElseThrow();
        assertEquals(12.0, mg.dps(), 1e-9);
        assertEquals(240, mg.cost());
        CombatSim.Emplacement spire = emplacements.stream().filter(e -> e.name().contains("Aguja")).findFirst().orElseThrow();
        assertEquals(8.0, spire.dps(), 1e-9); // un objetivo; en cadena puede llegar a 40/s
        assertEquals(900, spire.cost());
    }
}
