package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RuinKindTest {
    @Test
    void tiposNuevosSeAnadenAlFinalParaNoRomperOrdinalesGuardados() {
        assertEquals(0, RuinKind.HOSPITAL.ordinal());
        assertEquals(9, RuinKind.OTHER.ordinal());
        assertEquals(10, RuinKind.EMERGENCY.ordinal());
        assertEquals(11, RuinKind.POLICE.ordinal());
        assertEquals("Parque de bomberos", RuinKind.EMERGENCY.label);
        assertEquals("Comisaría", RuinKind.POLICE.label);
    }

    @Test
    void ofReconoceLotesDeBomberosYComisaria() {
        assertEquals(RuinKind.EMERGENCY, RuinKind.of("FireStationLot"));
        assertEquals(RuinKind.EMERGENCY, RuinKind.of("FireDepartment"));
        assertEquals(RuinKind.POLICE, RuinKind.of("PoliceStationLot"));
        assertEquals(RuinKind.POLICE, RuinKind.of("ComisariaDistrito"));
    }

    @Test
    void ofMantieneLosTiposExistentesYDescartaLotesSinEdificio() {
        assertEquals(RuinKind.HOSPITAL, RuinKind.of("HospitalLot"));
        assertEquals(RuinKind.STORE, RuinKind.of("StoreLot"));
        assertEquals(RuinKind.FACTORY, RuinKind.of("FactoryLot"));
        assertEquals(RuinKind.WAREHOUSE, RuinKind.of("WarehouseLot"));
        assertEquals(RuinKind.OFFICE, RuinKind.of("OfficeLot"));
        assertEquals(RuinKind.HOUSE, RuinKind.of("HouseLot"));
        assertEquals(RuinKind.FARM, RuinKind.of("FarmLot"));
        assertEquals(RuinKind.CIVIC, RuinKind.of("LibraryLot"));
        assertEquals(RuinKind.MILITARY, RuinKind.of("BunkerLot"));
        assertEquals(RuinKind.OTHER, RuinKind.of("EdificioDesconocido"));
        assertEquals(RuinKind.OTHER, RuinKind.of("CarParkLot"));
        for (String skip : new String[] {"ParkLot", "SquareLot", "Plaza", "RoadLot", "NatureLot", "RailLot", "ConcreteLot"}) {
            assertNull(RuinKind.of(skip), skip);
        }
    }

    @Test
    void lootBaseYEscaladoPorAlturaYPeligro() {
        assertArrayEquals(new int[] {70, 180, 40, 180, 120, 60, 80, 2}, RuinKind.EMERGENCY.loot(0, 0));
        assertArrayEquals(new int[] {50, 200, 20, 260, 150, 20, 30, 4}, RuinKind.POLICE.loot(0, 0));
        assertArrayEquals(new int[] {140, 360, 80, 360, 240, 120, 160, 4}, RuinKind.EMERGENCY.loot(12, 0));
        assertArrayEquals(new int[] {210, 540, 120, 540, 360, 180, 240, 6}, RuinKind.EMERGENCY.loot(24, 0));
        assertArrayEquals(new int[] {210, 540, 120, 540, 360, 180, 240, 6}, RuinKind.EMERGENCY.loot(0, 1));
        assertArrayEquals(new int[] {630, 1620, 360, 1620, 1080, 540, 720, 18}, RuinKind.EMERGENCY.loot(24, 1));
        assertArrayEquals(new int[] {150, 600, 60, 780, 450, 60, 90, 12}, RuinKind.POLICE.loot(0, 1));
    }

    @Test
    void lootCreceConAlturaYPeligroSinInventarRecursosEnCeros() {
        for (RuinKind kind : new RuinKind[] {RuinKind.EMERGENCY, RuinKind.POLICE}) {
            int[] base = kind.loot(0, 0);
            int[] cero = kind.loot(0, 0);
            int[] alto = kind.loot(36, 0);
            int[] lejos = kind.loot(0, 1);
            int[] ambos = kind.loot(36, 1);
            for (int i = 0; i < base.length; i++) {
                assertTrue(base[i] > 0, kind.name() + " recurso " + i);
                assertTrue(cero[i] <= base[i], kind.name() + " altura 0");
                assertTrue(alto[i] >= base[i], kind.name() + " altura 36");
                assertTrue(lejos[i] >= base[i], kind.name() + " peligro 1");
                assertTrue(ambos[i] >= lejos[i] && ambos[i] >= alto[i], kind.name() + " altura y peligro");
            }
        }
        // Los recursos que valen cero en el botín base siguen a cero en cualquier altura/peligro.
        int[] hospital = RuinKind.HOSPITAL.loot(48, 1);
        assertEquals(0, hospital[5], "el hospital no tiene carbón base");
        for (RuinKind kind : RuinKind.values()) {
            int[] base = kind.loot(0, 0);
            int[] max = kind.loot(48, 1);
            for (int i = 0; i < base.length; i++) {
                if (base[i] == 0) assertEquals(0, max[i], kind.name() + " recurso " + i);
                else assertTrue(max[i] > 0, kind.name() + " recurso " + i);
            }
        }
        assertFalse(RuinKind.EMERGENCY.loot(12, 0)[0] == RuinKind.POLICE.loot(12, 0)[0], "botines distinguibles");
    }
}
