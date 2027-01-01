package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** T40: reglas puras de diplomacia, facciones rivales, tributos, pactos y comercio. */
class DiplomaciaTest {
    private static final int N = Economy.Resource.values().length;

    private static int[] stock(int wood, int stone, int food, int gold, int iron, int coal, int copper, int diamond) {
        return new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
    }

    private static int idx(Economy.Resource r) {
        return r.ordinal();
    }

    @Test
    void hayTresFaccionesConClavesYRelacionesInicialesValidas() {
        assertEquals(3, Diplomacia.Faccion.values().length);
        assertNotNull(Diplomacia.Faccion.porClave("chatarreros"));
        assertNotNull(Diplomacia.Faccion.porClave("Hermandad del Grano"));
        assertNotNull(Diplomacia.Faccion.porClave("VIGÍAS"));
        assertNull(Diplomacia.Faccion.porClave("desconocida"));
        for (Diplomacia.Faccion f : Diplomacia.Faccion.values()) {
            assertFalse(f.label.isBlank());
            assertFalse(f.description.isBlank());
            assertTrue(f.relacionInicial >= Diplomacia.MIN && f.relacionInicial <= Diplomacia.MAX);
            assertEquals(N, f.tributoCoste().length);
            assertEquals(N, f.pactoCoste().length);
            assertEquals(N, f.comercioEntrega().length);
            assertEquals(N, f.comercioRecibeBase().length);
            assertEquals(N, f.asalto().length);
        }
        assertTrue(Diplomacia.Faccion.VIGIAS.relacionInicial < Diplomacia.Faccion.HERMANDAD.relacionInicial);
    }

    @Test
    void estadosYBonusDeComercioSonMonotonicos() {
        assertEquals(Diplomacia.EstadoRelacion.HOSTIL, Diplomacia.estado(0));
        assertEquals(Diplomacia.EstadoRelacion.HOSTIL, Diplomacia.estado(19));
        assertEquals(Diplomacia.EstadoRelacion.RECELOSA, Diplomacia.estado(20));
        assertEquals(Diplomacia.EstadoRelacion.NEUTRAL, Diplomacia.estado(40));
        assertEquals(Diplomacia.EstadoRelacion.CORDIAL, Diplomacia.estado(60));
        assertEquals(Diplomacia.EstadoRelacion.ALIADA, Diplomacia.estado(80));
        assertEquals(Diplomacia.EstadoRelacion.ALIADA, Diplomacia.estado(999));
        assertEquals(0, Diplomacia.comercioBonus(50));
        assertTrue(Diplomacia.comercioBonus(60) > 0);
        assertTrue(Diplomacia.comercioBonus(80) > Diplomacia.comercioBonus(60));

        int[] base = Diplomacia.Faccion.HERMANDAD.comercioRecibeBase();
        int[] cordial = Diplomacia.comercioRecibe(Diplomacia.Faccion.HERMANDAD, 60);
        int[] aliada = Diplomacia.comercioRecibe(Diplomacia.Faccion.HERMANDAD, 80);
        assertEquals(base[idx(Economy.Resource.FOOD)], Diplomacia.comercioRecibe(Diplomacia.Faccion.HERMANDAD, 55)[idx(Economy.Resource.FOOD)]);
        assertTrue(cordial[idx(Economy.Resource.FOOD)] > base[idx(Economy.Resource.FOOD)]);
        assertTrue(aliada[idx(Economy.Resource.FOOD)] > cordial[idx(Economy.Resource.FOOD)]);
    }

    @Test
    void tributoSubeRelacionUnaVezAlDiaYCobraRecursos() {
        Diplomacia.Registro reg = new Diplomacia.Registro();
        Diplomacia.Faccion f = Diplomacia.Faccion.HERMANDAD;
        int rel0 = reg.relacion(f);
        int[] s = stock(0, 0, 100, 0, 0, 0, 0, 0);
        Diplomacia.Resultado ok = reg.tributo(f, 5, s);
        assertTrue(ok.ok(), ok.mensaje());
        assertEquals(70, s[idx(Economy.Resource.FOOD)]);
        assertEquals(rel0 + Diplomacia.TRIBUTO_RELACION, reg.relacion(f));

        int[] again = stock(0, 0, 100, 0, 0, 0, 0, 0);
        Diplomacia.Resultado second = reg.tributo(f, 5, again);
        assertFalse(second.ok());
        assertEquals(100, again[idx(Economy.Resource.FOOD)]); // no cobra dos veces
        assertTrue(reg.tributo(f, 6, again).ok()); // al día siguiente sí
    }

    @Test
    void tributoSinRecursosNoCambiaNadaYNuncaSuperaCien() {
        Diplomacia.Registro reg = new Diplomacia.Registro();
        Diplomacia.Faccion f = Diplomacia.Faccion.VIGIAS;
        int[] pobre = new int[N];
        int rel = reg.relacion(f);
        assertFalse(reg.tributo(f, 1, pobre).ok());
        assertEquals(rel, reg.relacion(f));
        // Los valores se acotan entre 0 y 100 al cargar y al operar.
        int[] rico = stock(999, 999, 999, 999, 999, 999, 999, 999);
        for (int day = 0; day < 6; day++) {
            assertTrue(reg.tributo(f, day, rico).ok());
        }
        assertEquals(Diplomacia.MAX, reg.relacion(f));
        assertFalse(reg.tributo(f, 6, rico).ok()); // ya está al máximo
    }

    @Test
    void pactoExigeRelacionMinimaYEvitaAsaltosMientrasEstaActivo() {
        Diplomacia.Registro reg = new Diplomacia.Registro();
        Diplomacia.Faccion f = Diplomacia.Faccion.VIGIAS;
        int[] s = stock(0, 0, 0, 500, 0, 0, 0, 0);
        assertFalse(reg.pacto(f, 0, s).ok()); // relación 28 < 50
        // Mejora la relación hasta poder firmar.
        int[] trib = stock(0, 0, 0, 500, 0, 0, 0, 0);
        assertTrue(reg.tributo(f, 0, trib).ok());
        assertTrue(reg.tributo(f, 1, trib).ok());
        assertEquals(52, reg.relacion(f));
        int[] pago = stock(0, 0, 0, 500, 0, 0, 0, 0);
        Diplomacia.Resultado pacto = reg.pacto(f, 2, pago);
        assertTrue(pacto.ok(), pacto.mensaje());
        assertTrue(reg.pactoActivo(f, 2));
        assertTrue(reg.pactoActivo(f, 2 + Diplomacia.PACTO_DIAS - 1));
        assertFalse(reg.pactoActivo(f, 2 + Diplomacia.PACTO_DIAS));
        assertEquals(500 - 90, pago[idx(Economy.Resource.GOLD)]);

        // Con pacto activo no hay asalto aunque la relación sea hostil.
        Diplomacia.Registro hostil = new Diplomacia.Registro();
        hostil.load(List.of("F|VIGIAS|5|20|-1|-1"));
        int[] conPacto = stock(0, 0, 0, 100, 0, 30, 0, 0);
        List<Diplomacia.Evento> eventos = hostil.dia(19, conPacto);
        assertTrue(eventos.isEmpty());
        assertEquals(100, conPacto[idx(Economy.Resource.GOLD)]);
        assertEquals(30, conPacto[idx(Economy.Resource.COAL)]);
    }

    @Test
    void comercioDiarioEntregaYRecibeConTopeYNoHostil() {
        Diplomacia.Registro reg = new Diplomacia.Registro();
        Diplomacia.Faccion f = Diplomacia.Faccion.CHATARREROS;
        int[] s = stock(100, 100, 0, 0, 0, 0, 0, 0);
        Diplomacia.Resultado r = reg.comercio(f, 10, s, 1000);
        assertTrue(r.ok(), r.mensaje());
        assertEquals(75, s[idx(Economy.Resource.WOOD)]);
        assertEquals(85, s[idx(Economy.Resource.STONE)]);
        assertEquals(10, s[idx(Economy.Resource.IRON)]);
        assertEquals(5, s[idx(Economy.Resource.COPPER)]);
        assertFalse(reg.comercio(f, 10, s, 1000).ok()); // una vez al día
        assertTrue(reg.comercio(f, 11, s, 1000).ok());

        // Tope de almacén: lo que no cabe no se entrega y el coste se cobra igualmente una vez.
        Diplomacia.Registro cap = new Diplomacia.Registro();
        int[] lleno = stock(100, 100, 0, 0, 0, 0, 0, 0);
        lleno[idx(Economy.Resource.IRON)] = 995;
        lleno[idx(Economy.Resource.COPPER)] = 1000;
        Diplomacia.Resultado tope = cap.comercio(Diplomacia.Faccion.CHATARREROS, 1, lleno, 1000);
        assertTrue(tope.ok(), tope.mensaje());
        assertEquals(1000, lleno[idx(Economy.Resource.IRON)]); // solo caben 5
        assertEquals(1000, lleno[idx(Economy.Resource.COPPER)]);

        // Una facción hostil no comercia.
        Diplomacia.Registro hostil = new Diplomacia.Registro();
        hostil.load(List.of("F|CHATARREROS|-10|0|-1|-1"));
        assertFalse(hostil.comercio(Diplomacia.Faccion.CHATARREROS, 1, stock(999, 999, 999, 999, 0, 0, 0, 0), 1000).ok());
        assertTrue(Diplomacia.Registro.class.isAssignableFrom(hostil.getClass()));
    }

    @Test
    void diaCaducaPactoEnfriaRelacionYAsaltaSiEsHostil() {
        Diplomacia.Registro reg = new Diplomacia.Registro();
        // Relación tensa (25) sin pacto: baja un punto al día.
        reg.load(List.of("F|VIGIAS|25|0|-1|-1"));
        List<Diplomacia.Evento> e1 = reg.dia(3, new int[N]); // día de aviso de tensión
        assertEquals(24, reg.relacion(Diplomacia.Faccion.VIGIAS));
        assertTrue(e1.stream().anyMatch(e -> e.faccion() == Diplomacia.Faccion.VIGIAS
                && e.tipo() == Diplomacia.TipoEvento.AVISO_TENSION));

        // Relación hostil: asalta recursos y nunca deja reservas negativas.
        Diplomacia.Registro hostil = new Diplomacia.Registro();
        hostil.load(List.of("F|VIGIAS|10|0|-1|-1"));
        int[] s = stock(0, 0, 0, 100, 0, 30, 0, 0);
        List<Diplomacia.Evento> eventos = hostil.dia(5, s);
        assertTrue(eventos.stream().anyMatch(e -> e.tipo() == Diplomacia.TipoEvento.ASALTO));
        assertEquals(100 - 12, s[idx(Economy.Resource.GOLD)]);
        assertEquals(30 - 8, s[idx(Economy.Resource.COAL)]);

        int[] vacio = stock(0, 0, 0, 3, 0, 2, 0, 0);
        hostil.dia(6, vacio);
        assertEquals(0, vacio[idx(Economy.Resource.GOLD)]);
        assertEquals(0, vacio[idx(Economy.Resource.COAL)]);

        // Con pacto activo no hay asalto y la relación sube un punto al día.
        Diplomacia.Registro conPacto = new Diplomacia.Registro();
        conPacto.load(List.of("F|VIGIAS|10|10|-1|-1"));
        int[] conPactoStock = stock(0, 0, 0, 100, 0, 30, 0, 0);
        assertTrue(conPacto.dia(4, conPactoStock).isEmpty());
        assertEquals(100, conPactoStock[idx(Economy.Resource.GOLD)]);
        assertEquals(11, conPacto.relacion(Diplomacia.Faccion.VIGIAS));
        // Al llegar al vencimiento se avisa y vuelve a poder asaltar.
        List<Diplomacia.Evento> expira = conPacto.dia(10, conPactoStock);
        assertTrue(expira.stream().anyMatch(e -> e.tipo() == Diplomacia.TipoEvento.PACTO_VENCIDO));
        assertFalse(conPacto.pactoActivo(Diplomacia.Faccion.VIGIAS, 10));
    }

    @Test
    void guardadoYCargaTolerantesConservanRelacionesYPactos() {
        Diplomacia.Registro original = new Diplomacia.Registro();
        int[] s = stock(0, 0, 30, 200, 0, 0, 0, 0);
        assertTrue(original.tributo(Diplomacia.Faccion.HERMANDAD, 3, s).ok());
        assertTrue(original.pacto(Diplomacia.Faccion.HERMANDAD, 4, stock(0, 0, 30, 200, 0, 0, 0, 0)).ok());
        List<String> saved = original.save();
        assertEquals(Diplomacia.Faccion.values().length, saved.size());

        Diplomacia.Registro loaded = new Diplomacia.Registro();
        loaded.load(saved);
        assertEquals(original.relacion(Diplomacia.Faccion.HERMANDAD), loaded.relacion(Diplomacia.Faccion.HERMANDAD));
        assertEquals(original.pactoHasta(Diplomacia.Faccion.HERMANDAD), loaded.pactoHasta(Diplomacia.Faccion.HERMANDAD));
        assertTrue(loaded.pactoActivo(Diplomacia.Faccion.HERMANDAD, 5));

        // Líneas corruptas o desconocidas se ignoran y las partidas viejas cargan valores por defecto.
        Diplomacia.Registro viejo = new Diplomacia.Registro();
        viejo.load(List.of("basura", "F|NOEXISTE|99|0|-1|-1", "F|VIGIAS|abc|0|-1|-1"));
        for (Diplomacia.Faccion f : Diplomacia.Faccion.values()) {
            assertEquals(f.relacionInicial, viejo.relacion(f));
        }
        assertTrue(viejo.save().stream().noneMatch(line -> line.isBlank()));
    }
}
