package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Tienda física de la colonia (T40): stock rotatorio diario de comida y recursos, y catálogo fijo
 * de piezas industriales de Create comprables con los recursos de la colonia. Java puro, sin
 * Minecraft, para poder probar ofertas, precios, stock y persistencia con JUnit. La parte de mundo
 * (proximidad al Bazar, entrega de objetos y comandos) vive en {@link Colony} y {@link RtsColony}.
 */
public final class Tienda {
    private Tienda() {}

    /** Radio en bloques desde el centro del Bazar para atender al jugador en persona. */
    public static final int RADIO_ATENCION = 24;
    /** Ofertas de recursos que rotan cada día de juego. */
    public static final int OFERTAS_POR_ROTACION = 4;

    /** Pieza del catálogo fijo de Create; coste en el orden de {@link Economy.Resource}. */
    public record Objeto(String id, String label, int[] cost, int lote) {
        public Objeto {
            cost = cost.clone();
        }

        public Objeto(String id, String label, int[] cost) {
            this(id, label, cost, 1);
        }

        @Override
        public int[] cost() {
            return cost.clone();
        }
    }

    /** Oferta rotatoria: recurso, lote que entrega cada compra, coste y packs disponibles. */
    public record Oferta(int resource, int lote, int[] cost, int stock) {
        public Oferta {
            cost = cost.clone();
        }

        @Override
        public int[] cost() {
            return cost.clone();
        }
    }

    public record Resultado(boolean ok, String mensaje, int resource, int cantidad) {
        public static Resultado fallo(String mensaje) {
            return new Resultado(false, mensaje, -1, 0);
        }
    }

    private static int[] cost(int wood, int stone, int food, int gold, int iron, int coal, int copper, int diamond) {
        return new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
    }

    private static final List<Objeto> CATALOGO = List.of(
            new Objeto("create:cogwheel", "Engranaje", cost(0, 0, 0, 20, 10, 0, 0, 0)),
            new Objeto("create:large_cogwheel", "Engranaje grande", cost(0, 0, 0, 35, 18, 0, 0, 0)),
            new Objeto("create:shaft", "Eje", cost(0, 0, 0, 12, 6, 0, 0, 0)),
            new Objeto("create:andesite_alloy", "Aleación de andesita", cost(0, 0, 0, 20, 8, 0, 6, 0)),
            new Objeto("create:iron_sheet", "Placa de hierro", cost(0, 0, 0, 25, 12, 0, 0, 0)),
            new Objeto("create:copper_sheet", "Placa de cobre", cost(0, 0, 0, 22, 0, 0, 10, 0)),
            new Objeto("create:brass_sheet", "Placa de latón", cost(0, 0, 0, 35, 6, 0, 12, 0)),
            new Objeto("create:precision_mechanism", "Mecanismo de precisión", cost(0, 0, 0, 80, 25, 0, 20, 0)),
            new Objeto("create:electron_tube", "Válvula electrónica", cost(0, 0, 0, 30, 0, 8, 12, 0)),
            new Objeto("create:propeller", "Hélice", cost(0, 0, 0, 45, 15, 0, 12, 0)),
            new Objeto("create:brass_casing", "Carcasa de latón", cost(0, 0, 0, 50, 10, 0, 15, 0)),
            new Objeto("create:water_wheel", "Rueda hidráulica", cost(40,0,0,15,0,0,0,0), 2),
            new Objeto("create:andesite_casing", "Carcasa de andesita", cost(10,0,0,5,2,0,0,0), 4),
            new Objeto("create:belt_connector", "Cinta transportadora", cost(10,0,0,10,0,0,0,0), 4),
            new Objeto("create:andesite_funnel", "Embudo de andesita", cost(0,0,0,10,4,0,0,0), 2),
            new Objeto("create:depot", "Depósito de Create", cost(0,10,0,5,2,0,0,0), 1),
            new Objeto("create:basin", "Cuenco", cost(0,10,0,10,8,0,0,0), 1),
            new Objeto("create:mechanical_mixer", "Mezclador mecánico", cost(10,0,0,30,12,0,4,0), 1),
            new Objeto("create:mechanical_press", "Prensa mecánica", cost(10,0,0,30,20,0,0,0), 1),
            new Objeto("create:crushing_wheel", "Rueda trituradora", cost(0,40,0,40,15,0,0,0), 2),
            new Objeto("create:blaze_burner", "Quemador (para recetas con calor)", cost(0,20,0,60,15,20,0,0), 1),
            new Objeto("create:wrench", "Llave de Create", cost(10,0,0,10,6,0,0,0), 1));

    /** Semilla del catálogo rotatorio; stock mínimo y máximo de packs. */
    private record Semilla(int resource, int lote, int[] cost, int stockMin, int stockMax) {}

    private static Semilla of(Economy.Resource resource, int lote, int[] coste, int stockMin, int stockMax) {
        return new Semilla(resource.ordinal(), lote, coste, stockMin, stockMax);
    }

    private static final List<Semilla> POOL = List.of(
            of(Economy.Resource.FOOD, 30, cost(0, 0, 0, 15, 0, 0, 0, 0), 1, 3),
            of(Economy.Resource.FOOD, 20, cost(40, 0, 0, 0, 0, 0, 0, 0), 1, 2),   // trueque por madera
            of(Economy.Resource.WOOD, 40, cost(0, 0, 0, 15, 0, 0, 0, 0), 1, 3),
            of(Economy.Resource.WOOD, 30, cost(0, 25, 0, 0, 0, 0, 0, 0), 1, 2),   // trueque por piedra
            of(Economy.Resource.STONE, 40, cost(0, 0, 0, 15, 0, 0, 0, 0), 1, 3),
            of(Economy.Resource.STONE, 30, cost(25, 0, 0, 0, 0, 0, 0, 0), 1, 2),  // trueque por madera
            of(Economy.Resource.IRON, 15, cost(0, 0, 0, 35, 0, 0, 0, 0), 1, 2),
            of(Economy.Resource.COAL, 30, cost(0, 0, 0, 20, 0, 0, 0, 0), 1, 3),
            of(Economy.Resource.COPPER, 12, cost(0, 0, 0, 35, 0, 0, 0, 0), 1, 2),
            of(Economy.Resource.DIAMOND, 2, cost(0, 0, 0, 120, 0, 0, 0, 0), 1, 1));

    public static List<Objeto> catalogo() {
        return CATALOGO;
    }

    /** Busca una pieza de Create por id completo o por su nombre sin "create:". */
    public static Objeto objeto(String id) {
        if (id == null) return null;
        String wanted = normalizarId(id);
        for (Objeto o : CATALOGO) {
            if (o.id().equals(wanted)) return o;
        }
        return null;
    }

    private static String normalizarId(String id) {
        String s = id.trim().toLowerCase(Locale.ROOT);
        return s.contains(":") ? s : "create:" + s;
    }

    public static String textoRecursos(int[] recursos) {
        if (recursos == null) return "nada";
        List<String> parts = new ArrayList<>();
        Economy.Resource[] all = Economy.Resource.values();
        for (int i = 0; i < recursos.length && i < all.length; i++) {
            if (recursos[i] > 0) parts.add(recursos[i] + " " + all[i].label.toLowerCase(Locale.ROOT));
        }
        return parts.isEmpty() ? "nada" : String.join(", ", parts);
    }

    private static boolean puedePagar(int[] stock, int[] coste) {
        if (stock == null || coste == null) return false;
        for (int i = 0; i < coste.length && i < stock.length; i++) {
            if (stock[i] < coste[i]) return false;
        }
        return true;
    }

    private static void pagar(int[] stock, int[] coste) {
        for (int i = 0; i < coste.length && i < stock.length; i++) stock[i] -= coste[i];
    }

    private static String falta(int[] stock, int[] coste) {
        List<String> parts = new ArrayList<>();
        Economy.Resource[] all = Economy.Resource.values();
        for (int i = 0; i < coste.length && i < all.length; i++) {
            int tiene = stock == null || i >= stock.length ? 0 : stock[i];
            if (tiene < coste[i]) parts.add((coste[i] - tiene) + " " + all[i].label.toLowerCase(Locale.ROOT));
        }
        return String.join(", ", parts);
    }

    /** Ofertas deterministas para un día de juego: 4 del fondo rotatorio con stock variable. */
    public static List<Oferta> generarOfertas(long dia) {
        Random random = new Random(dia * 0x9E3779B97F4A7C15L + 0x5A17C0DEL);
        List<Semilla> pool = new ArrayList<>(POOL);
        List<Oferta> out = new ArrayList<>();
        int count = Math.min(OFERTAS_POR_ROTACION, pool.size());
        for (int i = 0; i < count; i++) {
            Semilla s = pool.remove(random.nextInt(pool.size()));
            pool.removeIf(other -> other.resource() == s.resource()); // un recurso distinto por oferta
            int stock = s.stockMin() + random.nextInt(s.stockMax() - s.stockMin() + 1);
            out.add(new Oferta(s.resource(), s.lote(), s.cost(), stock));
        }
        return out;
    }

    /** Estado persistente de la tienda: día de rotación, ofertas y su stock restante. */
    public static final class Estado {
        private long rotacionDia = -1;
        private List<Oferta> ofertas = new ArrayList<>();

        public long rotacionDia() {
            return rotacionDia;
        }

        public List<Oferta> ofertas() {
            return List.copyOf(ofertas);
        }

        /** Si cambió el día (o faltan ofertas), rota el stock y devuelve true. */
        public boolean asegurar(long dia) {
            if (rotacionDia == dia && !ofertas.isEmpty()) return false;
            rotacionDia = dia;
            ofertas = generarOfertas(dia);
            return true;
        }

        /** Compra un pack de la oferta indicada (índice 0-based) y lo suma a las reservas. */
        public Resultado comprarOferta(int index, int[] stock, int cap) {
            if (index < 0 || index >= ofertas.size()) {
                return Resultado.fallo("Oferta no encontrada. Usa /rtscolony tienda para ver el stock del día.");
            }
            Oferta o = ofertas.get(index);
            if (o.stock() <= 0) {
                return Resultado.fallo("Esa oferta está agotada hasta la próxima rotación.");
            }
            int[] coste = o.cost();
            if (!puedePagar(stock, coste)) {
                return Resultado.fallo("Faltan recursos para comprar " + o.lote() + " "
                        + Economy.Resource.values()[o.resource()].label.toLowerCase(Locale.ROOT)
                        + ": falta " + falta(stock, coste) + ".");
            }
            boolean gold = o.resource() == Economy.Resource.GOLD.ordinal();
            int added = o.lote();
            if (!gold && stock != null) added = Math.min(added, Math.max(0, cap - stock[o.resource()]));
            if (added <= 0) {
                return Resultado.fallo("El almacén está lleno: no cabe más "
                        + Economy.Resource.values()[o.resource()].label.toLowerCase(Locale.ROOT) + ".");
            }
            pagar(stock, coste);
            stock[o.resource()] += added;
            ofertas.set(index, new Oferta(o.resource(), o.lote(), o.cost(), o.stock() - 1));
            Economy.Resource r = Economy.Resource.values()[o.resource()];
            return new Resultado(true, "Comprado en la tienda: +" + added + " "
                    + r.label.toLowerCase(Locale.ROOT) + " por " + textoRecursos(coste)
                    + " (quedan " + (o.stock() - 1) + " packs).", o.resource(), added);
        }

        /** Compra una pieza del catálogo fijo de Create y cobra su coste en recursos. */
        public Resultado comprarObjeto(String id, int[] stock) {
            Objeto o = objeto(id);
            if (o == null) {
                return Resultado.fallo("Objeto desconocido. Usa /rtscolony tienda para ver el catálogo de Create.");
            }
            int[] coste = o.cost();
            if (!puedePagar(stock, coste)) {
                return Resultado.fallo("Faltan recursos para " + o.label() + " (" + o.id() + "): falta "
                        + falta(stock, coste) + ". Precio: " + textoRecursos(coste) + ".");
            }
            pagar(stock, coste);
            return new Resultado(true, "Comprado: " + o.label() + " (" + o.id() + ") por "
                    + textoRecursos(coste) + ".", -1, 1);
        }

        /** Formato de guardado: una línea R con el día y una O por oferta con su stock restante. */
        public List<String> save() {
            List<String> out = new ArrayList<>();
            out.add("R|" + rotacionDia);
            for (Oferta o : ofertas) {
                StringBuilder c = new StringBuilder();
                int[] coste = o.cost();
                for (int i = 0; i < coste.length; i++) {
                    if (i > 0) c.append(',');
                    c.append(coste[i]);
                }
                out.add("O|" + o.resource() + "|" + o.lote() + "|" + o.stock() + "|" + c);
            }
            return out;
        }

        /** Carga tolerante: si no hay datos válidos queda vacío y se regenera en {@link #asegurar}. */
        public void load(List<String> lines) {
            rotacionDia = -1;
            ofertas = new ArrayList<>();
            if (lines == null) return;
            List<Oferta> parsed = new ArrayList<>();
            long dia = -1;
            int n = Economy.Resource.values().length;
            for (String line : lines) {
                if (line == null) continue;
                String[] f = line.split("\\|", -1);
                try {
                    if (f[0].equals("R") && f.length >= 2) {
                        dia = Long.parseLong(f[1].trim());
                    } else if (f[0].equals("O") && f.length >= 5) {
                        int resource = Integer.parseInt(f[1].trim());
                        int lote = Integer.parseInt(f[2].trim());
                        int stock = Integer.parseInt(f[3].trim());
                        String[] parts = f[4].trim().split(",", -1);
                        if (resource < 0 || resource >= n || lote <= 0 || stock < 0 || parts.length != n) continue;
                        int[] coste = new int[n];
                        boolean ok = true;
                        for (int i = 0; i < n; i++) {
                            coste[i] = Integer.parseInt(parts[i].trim());
                            if (coste[i] < 0) ok = false;
                        }
                        if (!ok) continue;
                        parsed.add(new Oferta(resource, lote, coste, stock));
                    }
                } catch (NumberFormatException ignored) {
                    // Línea corrupta: se ignora; si no queda nada se regenera la rotación.
                }
            }
            if (dia >= 0 && !parsed.isEmpty()) {
                rotacionDia = dia;
                ofertas = parsed;
            }
        }
    }
}
