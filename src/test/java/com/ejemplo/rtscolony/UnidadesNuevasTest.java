package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T25: Carabinero y Cazador, sus nichos, costos, disponibilidad y recursos. */
class UnidadesNuevasTest {
    @Test
    void nuevasTropasAlFinalSinRomperOrdinalesGuardados() {
        // Los ordinales de las tropas anteriores no deben cambiar (SoldierEntity guarda el ordinal).
        assertEquals(0, UnitKind.MILITIA.ordinal());
        assertEquals(29, UnitKind.MARSHAL.ordinal());
        assertEquals(31, UnitKind.GUNNER.ordinal());
        assertEquals(UnitKind.GUNNER.ordinal() + 1, UnitKind.CARABINERO.ordinal());
        assertEquals(UnitKind.CARABINERO.ordinal() + 1, UnitKind.CAZADOR.ordinal());
        assertEquals(UnitKind.CAZADOR.ordinal() + 1, UnitKind.DRIVER.ordinal());
        assertEquals(UnitKind.values().length - 1, UnitKind.DRIVER.ordinal());
        assertFalse(UnitKind.CARABINERO.retired());
        assertFalse(UnitKind.CAZADOR.retired());
        assertFalse(UnitKind.CARABINERO.isMachine());
        assertFalse(UnitKind.CAZADOR.isMachine());
    }

    @Test
    void carabineroEsLineaDeFuegoBarataYResistenteConMenosDps() {
        assertEquals(UnitKind.Attack.GUN, UnitKind.CARABINERO.attack);
        assertEquals("tacz:m4a1", UnitKind.CARABINERO.gun);
        assertEquals(BuildingType.RIFLE_RANGE, UnitKind.CARABINERO.building);
        assertEquals(Research.RIFLES, UnitKind.CARABINERO.research);
        assertEquals(UnitKind.FIRE_LINE, UnitKind.CARABINERO.role());

        assertEquals(80, CombatSim.unitCost(UnitKind.CARABINERO)); // 30 madera + 35 piedra + 15 comida
        assertEquals(3, UnitKind.CARABINERO.upkeep());
        assertEquals(10, UnitKind.CARABINERO.trainSeconds());
        assertEquals(1, UnitKind.CARABINERO.supply());
        assertTrue(CombatSim.unitCost(UnitKind.CARABINERO) < CombatSim.unitCost(UnitKind.ASSAULT));
        assertTrue(UnitKind.CARABINERO.health > UnitKind.ASSAULT.health);
        assertTrue(UnitKind.CARABINERO.upkeep() <= UnitKind.ASSAULT.upkeep());
        assertTrue(UnitKind.CARABINERO.cooldown > UnitKind.ASSAULT.cooldown);

        CombatSim.GunProfile profile = CombatSim.gunProfile(UnitKind.CARABINERO);
        assertNotNull(profile);
        assertEquals("tacz:m4a1", profile.id());
        assertEquals(30, profile.magazine());
        assertEquals(20, (int) profile.intervalTicks()); // dispara a pulso cada 20 ticks
        assertTrue(CombatSim.card(UnitKind.CARABINERO).dpsSingle()
                < CombatSim.card(UnitKind.ASSAULT).dpsSingle());
    }

    @Test
    void cazadorEsDistanciaAntielitesConMasCadenciaYMenorAlcance() {
        assertEquals(UnitKind.Attack.GUN, UnitKind.CAZADOR.attack);
        assertEquals("tacz:ai_awp", UnitKind.CAZADOR.gun);
        assertEquals(BuildingType.SNIPER_POST, UnitKind.CAZADOR.building);
        assertEquals(Research.PRECISION, UnitKind.CAZADOR.research);
        assertEquals(UnitKind.RANGED, UnitKind.CAZADOR.role());

        assertEquals(103, CombatSim.unitCost(UnitKind.CAZADOR)); // 30 madera + 58 piedra + 15 comida
        assertEquals(4, UnitKind.CAZADOR.upkeep());
        assertEquals(12, UnitKind.CAZADOR.trainSeconds());
        assertTrue(CombatSim.unitCost(UnitKind.CAZADOR) < CombatSim.unitCost(UnitKind.SNIPER));
        assertTrue(UnitKind.CAZADOR.health > UnitKind.SNIPER.health);
        assertTrue(UnitKind.CAZADOR.range < UnitKind.SNIPER.range);
        assertTrue(UnitKind.CAZADOR.cooldown < UnitKind.SNIPER.cooldown);

        CombatSim.GunProfile profile = CombatSim.gunProfile(UnitKind.CAZADOR);
        assertNotNull(profile);
        assertEquals("tacz:ai_awp", profile.id());
        assertEquals(50, profile.damage());
        assertEquals(0.60, profile.armorIgnore(), 1e-9); // perfora élites blindados
        assertEquals(5, profile.magazine());
        assertEquals(26, (int) profile.intervalTicks());
        assertEquals(65, profile.reloadTicks());
        assertTrue(CombatSim.card(UnitKind.CAZADOR).dpsSingle()
                > CombatSim.card(UnitKind.SNIPER).dpsSingle());
    }

    @Test
    void disponibilidadCoherenteConInvestigacionYEdificio() {
        for (UnitKind kind : List.of(UnitKind.CARABINERO, UnitKind.CAZADOR)) {
            assertNotNull(kind.research, kind.name());
            assertFalse(kind.research.reserved(), kind.name());
            assertEquals(kind.research, kind.building.requires(), kind.name());
            assertNotNull(kind.label);
            assertFalse(kind.label.isBlank());
            assertTrue(kind.health > 0 && kind.range > 0 && kind.cooldown > 0 && kind.ammo > 0, kind.name());
            assertTrue(kind.wood > 0 && kind.stone > 0 && kind.food > 0, kind.name());
        }
    }

    @Test
    void texturasDeLasNuevasTropasExisten() {
        for (String name : new String[] {"carabinero", "cazador"}) {
            assertNotNull(UnidadesNuevasTest.class.getResourceAsStream(
                    "/assets/rtscolony/textures/entity/tropas/" + name + ".png"), "falta textura " + name);
        }
    }
}
