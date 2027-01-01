package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ParteGuerraTest {
    private static int[] netos(int... values) {
        int[] out = new int[Economy.Resource.values().length];
        for (int i = 0; i < Math.min(out.length, values.length); i++) out[i] = values[i];
        return out;
    }

    @Test
    void sinDatosGeneraUnParteLegible() {
        ParteGuerra.Dia vacio = new ParteGuerra.Dia(0, null, -10, -5, -3, 0, 0, 0, 0, false);
        String text = ParteGuerra.formato(vacio);
        assertTrue(text.startsWith("Parte de guerra — Día 1\n"), text);
        assertTrue(text.contains("Recursos netos: sin cambios"), text);
        assertTrue(text.contains("Oro diario: impuestos +0, mantenimiento -0 (neto +0)"), text);
        assertTrue(text.contains("Población: 0 · Tropas: 0"), text);
        assertTrue(text.contains("Bajas: sin bajas"), text);
        assertTrue(text.contains("Avisos de horda/nidos: ninguno"), text);
        assertFalse(text.contains("sin pagar"), text);
        assertEquals("Sin parte de guerra.", ParteGuerra.formato(null));
    }

    @Test
    void datosNormalesConAcentosYPlurales() {
        ParteGuerra.Dia dia = new ParteGuerra.Dia(3,
                netos(120, 0, -15, 5, 0, 40, 0, 1),
                250, 180, 17, 8, 2, 1, 2, true);
        String text = ParteGuerra.formato(dia);
        assertTrue(text.contains("Día 3"), text);
        assertTrue(text.contains("Recursos netos: +120 madera, -15 comida, +5 oro, +40 carbón, +1 diamante"), text);
        assertTrue(text.contains("Oro diario: impuestos +250, mantenimiento -180 (neto +70)"), text);
        assertTrue(text.contains("sin pagar: producción a la mitad"), text);
        assertTrue(text.contains("Población: 17 · Tropas: 8"), text);
        assertTrue(text.contains("Bajas: 2"), text);
        assertTrue(text.contains("Avisos de horda/nidos: 1 horda, 2 nidos destruidos"), text);
        assertTrue(text.contains("Día") && text.contains("Población") && text.contains("carbón")
                && text.contains("producción"), "los acentos deben conservarse: " + text);
        assertFalse(text.contains("\uFFFD"), "no debe haber caracteres corruptos");

        String singular = ParteGuerra.formato(new ParteGuerra.Dia(4, netos(1), 10, 0, 1, 1, 0, 2, 1, false));
        assertTrue(singular.contains("2 hordas, 1 nido destruido"), singular);
        assertTrue(singular.contains("neto +10"), singular);
    }

    @Test
    void acumuladorSumaEventosDelDiaYCierraSolo() {
        ParteGuerra.Acumulador a = new ParteGuerra.Acumulador();
        a.sumarNeto(netos(3, 0, -1, 0, 0, 2));
        a.sumarNeto(netos(4, 1, -2, 0, 0, 0));
        a.horda();
        a.horda();
        a.nido();
        a.baja();
        ParteGuerra.Dia d = a.cerrar(5, 100, 60, 12, 4, false);
        assertEquals(5, d.dia());
        assertTrue(java.util.Arrays.equals(netos(7, 1, -3, 0, 0, 2), d.netos()));
        assertEquals(100, d.impuestos());
        assertEquals(60, d.gastos());
        assertEquals(12, d.poblacion());
        assertEquals(4, d.tropas());
        assertEquals(1, d.bajas());
        assertEquals(2, d.hordas());
        assertEquals(1, d.nidos());
        assertFalse(d.sinPagar());

        // El registro guardado reconstruye el acumulado parcial a mitad de día.
        ParteGuerra.Acumulador cargado = new ParteGuerra.Acumulador(d.netos(), d.hordas(), d.nidos(), d.bajas());
        assertTrue(java.util.Arrays.equals(d.netos(), cargado.netos()));
        assertEquals(d.hordas(), cargado.hordas());
        assertEquals(d.nidos(), cargado.nidos());
        assertEquals(d.bajas(), cargado.bajas());

        a.reiniciar();
        assertTrue(java.util.Arrays.equals(netos(), a.netos()));
        assertEquals(0, a.hordas());
        assertEquals(0, a.nidos());
        assertEquals(0, a.bajas());
    }

    @Test
    void registroConservaSoloLosUltimosSieteYReemplazaElMismoDia() {
        ParteGuerra.Registro r = new ParteGuerra.Registro();
        r.add(null);
        assertTrue(r.isEmpty());
        for (int i = 1; i <= 10; i++) {
            r.add(new ParteGuerra.Dia(i, netos(i), i * 10, i * 5, i, i % 4, i % 2, 0, 0, false));
        }
        assertEquals(ParteGuerra.MAX_PARTES, r.size());
        List<ParteGuerra.Dia> list = r.partes();
        assertEquals(4, list.get(0).dia());
        assertEquals(10, list.get(6).dia());
        assertThrows(UnsupportedOperationException.class,
                () -> list.add(new ParteGuerra.Dia(11, null, 0, 0, 0, 0, 0, 0, 0, false)));

        // Volver a cerrar el mismo día reemplaza el parte en su sitio, no lo duplica.
        r.add(new ParteGuerra.Dia(8, netos(999), 999, 1, 7, 3, 1, 1, 1, false));
        assertEquals(ParteGuerra.MAX_PARTES, r.size());
        assertEquals(999, r.partes().get(4).impuestos());
        assertEquals(8, r.partes().get(4).dia());
    }

    @Test
    void guardadoCargaYLineasCorruptas() {
        ParteGuerra.Registro original = new ParteGuerra.Registro();
        original.add(new ParteGuerra.Dia(1, netos(10, 20, -30), 120, 80, 9, 3, 1, 1, 0, false));
        original.add(new ParteGuerra.Dia(2, netos(), 0, 15, 10, 4, 0, 2, 1, true));
        List<String> saved = original.save();
        assertEquals(2, saved.size());

        ParteGuerra.Registro loaded = new ParteGuerra.Registro();
        loaded.load(saved);
        assertEquals(2, loaded.size());
        assertEquals(saved, loaded.save());
        assertEquals(1, loaded.partes().get(0).bajas());
        assertTrue(java.util.Arrays.equals(netos(10, 20, -30), loaded.partes().get(0).netos()));
        assertTrue(loaded.partes().get(1).sinPagar());

        ParteGuerra.Registro corrupt = new ParteGuerra.Registro();
        List<String> mixed = new ArrayList<>(List.of("basura", "1|2|3", "x|1,2,3|0|0|0|0|0|0|0|0",
                "2|1,2,3|10|5|4|2|1|0|1|0"));
        mixed.add(null);
        mixed.add("2|1,2|abc|5|4|2|1|0|1|0");
        corrupt.load(mixed);
        assertEquals(1, corrupt.size());
        assertEquals(2, corrupt.partes().get(0).dia());
        assertEquals(10, corrupt.partes().get(0).impuestos());
        corrupt.load(null);
        assertTrue(corrupt.isEmpty());
    }

    @Test
    void cargarMasDeSietePartesLosTrunca() {
        List<String> lines = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            lines.add(i + "|1,0,0,0,0,0,0,0|" + i + "|0|0|0|0|0|0|0");
        }
        lines.add("12|2,0,0,0,0,0,0,0|77|0|0|0|0|0|0|0");
        ParteGuerra.Registro r = new ParteGuerra.Registro();
        r.load(lines);
        assertEquals(ParteGuerra.MAX_PARTES, r.size());
        assertEquals(6, r.partes().get(0).dia());
        assertEquals(12, r.partes().get(6).dia());
        assertEquals(77, r.partes().get(6).impuestos());
    }
}
