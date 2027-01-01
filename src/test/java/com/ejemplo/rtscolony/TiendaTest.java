package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T40: tienda física de la colonia, stock rotatorio, catálogo de Create y persistencia. */
class TiendaTest {
    private static final int N = Economy.Resource.values().length;

    private static int[] stock(int wood, int stone, int food, int gold, int iron, int coal, int copper, int diamond) {
        return new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
    }

    private static int idx(Economy.Resource r) {
        return r.ordinal();
    }

    @Test
    void catalogoFijoDeCreateTienePiezasIndustrialesConPreciosValidos() {
        List<Tienda.Objeto> catalogo = Tienda.catalogo();
        assertTrue(catalogo.size() >= 8, "catálogo de Create demasiado corto");
        Set<String> ids = new HashSet<>();
        String[] expected = {"create:cogwheel", "create:precision_mechanism", "create:iron_sheet",
                "create:brass_sheet", "create:electron_tube"};
        for (String id : expected) assertNotNull(Tienda.objeto(id), "falta " + id);
        for (Tienda.Objeto o : catalogo) {
            assertTrue(ids.add(o.id()), "id repetido: " + o.id());
            assertTrue(o.id().startsWith("create:"), "no es de Create: " + o.id());
            assertFalse(o.label().isBlank());
            assertEquals(N, o.cost().length);
            int total = 0;
            for (int c : o.cost()) {
                assertTrue(c >= 0);
                total += c;
            }
            assertTrue(total > 0, "objeto gratis: " + o.id());
        }
        assertNotNull(Tienda.objeto("cogwheel")); // acepta id sin el prefijo
        assertNotNull(Tienda.objeto("CREATE:COGWHEEL"));
        assertNull(Tienda.objeto("create:no_existe"));
    }

    @Test
    void ofertasRotanPorDiaDeFormaDeterministaYConStockValido() {
        List<Tienda.Oferta> a = Tienda.generarOfertas(10);
        List<Tienda.Oferta> b = Tienda.generarOfertas(10);
        assertEquals(Tienda.OFERTAS_POR_ROTACION, a.size());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).resource(), b.get(i).resource());
            assertEquals(a.get(i).lote(), b.get(i).lote());
            assertEquals(a.get(i).stock(), b.get(i).stock());
            assertTrue(a.get(i).stock() >= 1);
            assertTrue(a.get(i).lote() > 0);
            assertEquals(N, a.get(i).cost().length);
        }
        Set<String> combinaciones = new HashSet<>();
        for (long dia = 0; dia < 20; dia++) {
            List<Tienda.Oferta> of = Tienda.generarOfertas(dia);
            StringBuilder key = new StringBuilder();
            Set<Integer> recursos = new HashSet<>();
            for (Tienda.Oferta o : of) {
                assertTrue(o.resource() >= 0 && o.resource() < N);
                assertTrue(recursos.add(o.resource()), "recurso repetido en la misma rotación");
                key.append(o.resource()).append(',');
            }
            combinaciones.add(key.toString());
        }
        assertTrue(combinaciones.size() > 1, "el stock no rota entre días");
    }

    @Test
    void estadoRotaSoloAlCambiarDeDiaYConservaStock() {
        Tienda.Estado estado = new Tienda.Estado();
        assertTrue(estado.asegurar(3));
        long dia = estado.rotacionDia();
        List<Tienda.Oferta> ofertas = estado.ofertas();
        assertFalse(estado.asegurar(3)); // mismo día no rota
        assertEquals(dia, estado.rotacionDia());
        assertEquals(ofertas.get(0).stock(), estado.ofertas().get(0).stock());

        // Comprar baja el stock y el estado sigue en el mismo día.
        int[] s = stock(999, 999, 999, 999, 999, 999, 999, 999);
        Tienda.Oferta primera = estado.ofertas().get(0);
        int coste = suma(primera.cost());
        int antes = s[primera.resource()];
        Tienda.Resultado res = estado.comprarOferta(0, s, 5000);
        assertTrue(res.ok(), res.mensaje());
        assertEquals(primera.stock() - 1, estado.ofertas().get(0).stock());
        assertEquals(antes + primera.lote(), s[primera.resource()], "compra suma el lote");
        assertNotNull(res.mensaje());
        assertTrue(coste > 0);
        assertTrue(estado.asegurar(4));
        assertEquals(Tienda.generarOfertas(4).size(), estado.ofertas().size());
    }

    private static int suma(int[] a) {
        int t = 0;
        for (int v : a) t += v;
        return t;
    }

    @Test
    void compraDeOfertaCobraSumaRespetaTopeYAgotado() {
        Tienda.Estado estado = new Tienda.Estado();
        estado.asegurar(1);
        // Buscar una oferta de recurso no vendible por tope (no oro).
        int index = -1;
        for (int i = 0; i < estado.ofertas().size(); i++) {
            if (estado.ofertas().get(i).resource() != Economy.Resource.GOLD.ordinal()) {
                index = i;
                break;
            }
        }
        assertTrue(index >= 0);
        Tienda.Oferta oferta = estado.ofertas().get(index);
        int[] stock = stock(1000, 1000, 1000, 1000, 1000, 1000, 1000, 1000);
        int antes = stock[oferta.resource()];
        Tienda.Resultado res = estado.comprarOferta(index, stock, 2000);
        assertTrue(res.ok(), res.mensaje());
        assertEquals(antes + oferta.lote(), stock[oferta.resource()]);
        assertEquals(oferta.stock() - 1, estado.ofertas().get(index).stock());

        // Sin recursos no compra ni toca el stock.
        int[] pobre = new int[N];
        Tienda.Resultado fail = estado.comprarOferta(index, pobre, 2000);
        assertFalse(fail.ok());
        assertEquals(0, suma(pobre));

        // Tope de almacén: si no cabe nada, falla sin cobrar.
        int[] lleno = new int[N];
        lleno[oferta.resource()] = 2000;
        int costeAntes = suma(lleno);
        Tienda.Resultado cap = estado.comprarOferta(index, lleno, 2000);
        assertFalse(cap.ok());
        assertEquals(costeAntes, suma(lleno));

        // Agotar los packs restantes.
        int[] rico = stock(9999, 9999, 9999, 9999, 9999, 9999, 9999, 9999);
        int restantes = estado.ofertas().get(index).stock();
        for (int i = 0; i < restantes; i++) {
            assertTrue(estado.comprarOferta(index, rico, 99999).ok());
        }
        assertFalse(estado.comprarOferta(index, rico, 99999).ok());
        assertFalse(estado.comprarOferta(-1, rico, 99999).ok());
        assertFalse(estado.comprarOferta(99, rico, 99999).ok());
    }

    @Test
    void compraDeObjetoCreateCobraRecursosYRechazaDesconocidosOSinFondos() {
        Tienda.Estado estado = new Tienda.Estado();
        Tienda.Objeto obj = Tienda.objeto("create:cogwheel");
        assertNotNull(obj);
        int[] s = stock(0, 0, 0, 100, 100, 0, 0, 0);
        int gold = idx(Economy.Resource.GOLD), iron = idx(Economy.Resource.IRON);
        Tienda.Resultado ok = estado.comprarObjeto("cogwheel", s);
        assertTrue(ok.ok(), ok.mensaje());
        assertEquals(100 - obj.cost()[gold], s[gold]);
        assertEquals(100 - obj.cost()[iron], s[iron]);
        assertEquals(1, ok.cantidad());

        int[] pobre = new int[N];
        Tienda.Resultado sinFondos = estado.comprarObjeto("create:cogwheel", pobre);
        assertFalse(sinFondos.ok());
        assertEquals(0, suma(pobre));
        assertFalse(estado.comprarObjeto("create:no_existe", s).ok());
    }

    @Test
    void guardadoYCargaConservanRotacionYStockYResistenDatosViejos() {
        Tienda.Estado original = new Tienda.Estado();
        original.asegurar(7);
        int[] s = stock(9999, 9999, 9999, 9999, 9999, 9999, 9999, 9999);
        assertTrue(original.comprarOferta(0, s, 99999).ok());
        List<String> saved = original.save();

        Tienda.Estado loaded = new Tienda.Estado();
        loaded.load(saved);
        assertEquals(7, loaded.rotacionDia());
        assertEquals(original.ofertas().size(), loaded.ofertas().size());
        assertEquals(original.ofertas().get(0).stock(), loaded.ofertas().get(0).stock());
        assertEquals(original.ofertas().get(0).resource(), loaded.ofertas().get(0).resource());
        assertFalse(loaded.asegurar(7)); // no se resetea el stock al recargar el mismo día

        // Partidas antiguas: sin datos, el estado queda vacío y se regenera al abrir la tienda.
        Tienda.Estado viejo = new Tienda.Estado();
        viejo.load(List.of());
        assertEquals(-1, viejo.rotacionDia());
        assertTrue(viejo.ofertas().isEmpty());
        assertTrue(viejo.asegurar(2));
        assertEquals(Tienda.OFERTAS_POR_ROTACION, viejo.ofertas().size());

        // Datos corruptos: se ignora la línea mala.
        Tienda.Estado corrupto = new Tienda.Estado();
        corrupto.load(List.of("R|xyz", "O|99|1|1|1,2,3", "basura"));
        assertEquals(-1, corrupto.rotacionDia());
        assertTrue(corrupto.ofertas().isEmpty());
    }

    @Test
    void edificioBazarTieneCosteMantenimientoObrerosYPlantillaExistente() {
        BuildingType bazar = BuildingType.SHOP;
        assertEquals("Bazar", bazar.label);
        assertEquals("mercado", bazar.template);
        assertEquals("mercado_1", bazar.templateName(0, 1));
        assertNull(bazar.requires());
        assertTrue(bazar.wood > 0 && bazar.stone > 0);
        assertTrue(Economy.jobs(bazar) > 0);
        assertTrue(Economy.upkeep(bazar) > 0);
        assertTrue(Tienda.RADIO_ATENCION >= 16);
        assertEquals(Tienda.OFERTAS_POR_ROTACION, Tienda.generarOfertas(0).size());
        assertNotEquals(0, BuildingType.SHOP.ordinal());
    }
}
