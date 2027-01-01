package com.ejemplo.rtscolony;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Diplomacia con facciones rivales de la Frontera (T40): relaciones, tributos, pactos de no agresión,
 * comercio diario y asaltos cuando la relación cae a hostil. Java puro, sin Minecraft, para poder
 * probarlo con JUnit. La persistencia se guarda como líneas de texto en {@link Colony} (NBT
 * {@code diplomacia}); las partidas antiguas cargan con las relaciones iniciales y sin pactos.
 */
public final class Diplomacia {
    private Diplomacia() {}

    public static final int MIN = 0;
    public static final int MAX = 100;
    /** Por debajo o igual a este valor la facción es hostil y asalta convoyes. */
    public static final int HOSTIL_MAX = 19;
    public static final int RECELOSA_MAX = 39;
    public static final int NEUTRAL_MAX = 59;
    public static final int CORDIAL_MAX = 79;
    /** Relación mínima para firmar un pacto de no agresión. */
    public static final int PACTO_RELACION_MIN = 50;
    /** Días de juego que dura un pacto de no agresión. */
    public static final int PACTO_DIAS = 7;
    /** Subida de relación por tributo diario. */
    public static final int TRIBUTO_RELACION = 12;
    /** Subida de relación por comercio diario. */
    public static final int COMERCIO_RELACION = 3;
    /** Subida de relación al firmar un pacto. */
    public static final int PACTO_RELACION = 5;
    /** Bonificación de lo que se recibe al comerciar según la relación. */
    public static final int COMERCIO_BONUS_CORDIAL = 25;
    public static final int COMERCIO_BONUS_ALIADA = 50;
    /** Desde aquí (por debajo) la relación se enfría un punto al día y avisa cada 3 días. */
    public static final int TENSION_DESDE = 30;
    /** Cada cuántos días se recuerda la tensión si no hay pacto. */
    public static final int AVISO_TENSION_DIAS = 3;

    public enum EstadoRelacion {
        HOSTIL("Hostil"), RECELOSA("Recelosa"), NEUTRAL("Neutral"),
        CORDIAL("Cordial"), ALIADA("Aliada");

        public final String label;

        EstadoRelacion(String label) {
            this.label = label;
        }
    }

    /**
     * Facciones o enclaves rivales. Los costes y botines usan el orden de {@link Economy.Resource}:
     * madera, piedra, comida, oro, hierro, carbón, cobre, diamante.
     */
    public enum Faccion {
        CHATARREROS("Chatarreros", "chatarreros",
                "Desguazan los restos de la ciudad y comercian con hierro y cobre.",
                45,
                cost(0, 20, 0, 20, 0, 0, 0, 0),      // tributo: 20 piedra + 20 oro
                cost(0, 0, 0, 60, 20, 0, 0, 0),      // pacto: 60 oro + 20 hierro
                cost(25, 15, 0, 0, 0, 0, 0, 0),      // comercio entrega: 25 madera + 15 piedra
                cost(0, 0, 0, 0, 10, 0, 5, 0),       // comercio recibe: 10 hierro + 5 cobre
                cost(10, 0, 0, 0, 4, 0, 2, 0)),      // asalto hostil: madera, hierro y cobre
        HERMANDAD("Hermandad del Grano", "hermandad",
                "Granjeros de la comarca que abastecen de comida a cambio de oro.",
                55,
                cost(0, 0, 30, 0, 0, 0, 0, 0),       // tributo: 30 comida
                cost(0, 0, 30, 70, 0, 0, 0, 0),      // pacto: 70 oro + 30 comida
                cost(0, 0, 0, 20, 0, 0, 0, 0),       // comercio entrega: 20 oro
                cost(0, 0, 50, 0, 0, 0, 0, 0),       // comercio recibe: 50 comida
                cost(8, 0, 15, 0, 0, 0, 0, 0)),      // asalto hostil: madera y comida
        VIGIAS("Vigías del Asfalto", "vigias",
                "Patrullas armadas que cobran por proteger los caminos y venden combustible.",
                28,
                cost(0, 0, 0, 25, 0, 0, 0, 0),       // tributo: 25 oro
                cost(0, 0, 0, 90, 0, 0, 0, 0),       // pacto: 90 oro
                cost(0, 0, 30, 0, 0, 0, 0, 0),       // comercio entrega: 30 comida
                cost(0, 0, 0, 0, 6, 15, 0, 0),       // comercio recibe: 6 hierro + 15 carbón
                cost(0, 0, 0, 12, 0, 8, 0, 0));      // asalto hostil: oro y carbón

        public final String label;
        public final String key;
        public final String description;
        public final int relacionInicial;
        private final int[] tributo, pacto, comercioEntrega, comercioRecibe, asalto;

        Faccion(String label, String key, String description, int relacionInicial,
                int[] tributo, int[] pacto, int[] comercioEntrega, int[] comercioRecibe, int[] asalto) {
            this.label = label;
            this.key = key;
            this.description = description;
            this.relacionInicial = relacionInicial;
            this.tributo = tributo;
            this.pacto = pacto;
            this.comercioEntrega = comercioEntrega;
            this.comercioRecibe = comercioRecibe;
            this.asalto = asalto;
        }

        public int[] tributoCoste() {
            return tributo.clone();
        }

        public int[] pactoCoste() {
            return pacto.clone();
        }

        public int[] comercioEntrega() {
            return comercioEntrega.clone();
        }

        public int[] comercioRecibeBase() {
            return comercioRecibe.clone();
        }

        public int[] asalto() {
            return asalto.clone();
        }

        /** Busca una facción por clave, nombre del enum o etiqueta, sin distinguir tildes ni mayúsculas. */
        public static Faccion porClave(String texto) {
            if (texto == null) return null;
            String wanted = plano(texto);
            for (Faccion f : values()) {
                if (plano(f.key).equals(wanted) || plano(f.name()).equals(wanted)
                        || plano(f.label).equals(wanted)) return f;
            }
            return null;
        }
    }

    public enum TipoEvento { PACTO_VENCIDO, AVISO_TENSION, ASALTO }

    public record Evento(Faccion faccion, TipoEvento tipo, String texto) {}

    public record Resultado(boolean ok, String mensaje) {
        public static Resultado fallo(String mensaje) {
            return new Resultado(false, mensaje);
        }
    }

    private static int[] cost(int wood, int stone, int food, int gold, int iron, int coal, int copper, int diamond) {
        return new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
    }

    private static String plano(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
    }

    public static EstadoRelacion estado(int relacion) {
        int r = Math.max(MIN, Math.min(MAX, relacion));
        if (r <= HOSTIL_MAX) return EstadoRelacion.HOSTIL;
        if (r <= RECELOSA_MAX) return EstadoRelacion.RECELOSA;
        if (r <= NEUTRAL_MAX) return EstadoRelacion.NEUTRAL;
        if (r <= CORDIAL_MAX) return EstadoRelacion.CORDIAL;
        return EstadoRelacion.ALIADA;
    }

    /** Porcentaje extra de lo que entrega la facción al comerciar según la relación. */
    public static int comercioBonus(int relacion) {
        int r = Math.max(MIN, Math.min(MAX, relacion));
        if (r > CORDIAL_MAX) return COMERCIO_BONUS_ALIADA;
        if (r > NEUTRAL_MAX) return COMERCIO_BONUS_CORDIAL;
        return 0;
    }

    /** Lo que da la facción al comerciar con la relación actual (con bonificación redondeada al alza). */
    public static int[] comercioRecibe(Faccion faccion, int relacion) {
        if (faccion == null) return new int[Economy.Resource.values().length];
        int[] base = faccion.comercioRecibeBase();
        int bonus = comercioBonus(relacion);
        if (bonus <= 0) return base;
        for (int i = 0; i < base.length; i++) {
            if (base[i] > 0) base[i] = (base[i] * (100 + bonus) + 99) / 100;
        }
        return base;
    }

    /** Texto legible de un coste o botín en recursos, por ejemplo "20 oro, 20 piedra". */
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

    private static String falta(int[] stock, int[] coste) {
        List<String> parts = new ArrayList<>();
        Economy.Resource[] all = Economy.Resource.values();
        for (int i = 0; i < coste.length && i < all.length; i++) {
            int tiene = stock == null || i >= stock.length ? 0 : stock[i];
            if (tiene < coste[i]) parts.add((coste[i] - tiene) + " " + all[i].label.toLowerCase(Locale.ROOT));
        }
        return String.join(", ", parts);
    }

    private static void pagar(int[] stock, int[] coste) {
        for (int i = 0; i < coste.length && i < stock.length; i++) stock[i] -= coste[i];
    }

    /** Estado persistente y operaciones puras de diplomacia para todas las facciones. */
    public static final class Registro {
        private final int[] relacion = new int[Faccion.values().length];
        private final long[] pactoHasta = new long[Faccion.values().length];
        private final long[] ultimoTributo = new long[Faccion.values().length];
        private final long[] ultimoComercio = new long[Faccion.values().length];

        public Registro() {
            reiniciar();
        }

        private void reiniciar() {
            for (Faccion f : Faccion.values()) {
                int i = f.ordinal();
                relacion[i] = f.relacionInicial;
                pactoHasta[i] = 0;
                ultimoTributo[i] = -1;
                ultimoComercio[i] = -1;
            }
        }

        public int relacion(Faccion f) {
            return f == null ? 0 : relacion[f.ordinal()];
        }

        public long pactoHasta(Faccion f) {
            return f == null ? 0 : pactoHasta[f.ordinal()];
        }

        /** Un pacto firmado el día D dura los días D..D+PACTO_DIAS-1. */
        public boolean pactoActivo(Faccion f, long hoy) {
            return f != null && pactoHasta[f.ordinal()] > hoy;
        }

        public boolean tributoDisponible(Faccion f, long hoy) {
            return f != null && ultimoTributo[f.ordinal()] != hoy;
        }

        public boolean comercioDisponible(Faccion f, long hoy) {
            return f != null && ultimoComercio[f.ordinal()] != hoy && relacion[f.ordinal()] > HOSTIL_MAX;
        }

        /** Resumen en español de una facción para el chat o el panel. */
        public String resumen(Faccion f, long hoy) {
            if (f == null) return "";
            int i = f.ordinal();
            int r = relacion[i];
            String pacto = pactoActivo(f, hoy)
                    ? "pacto de no agresión hasta el día " + (pactoHasta[i] + 1)
                    : "sin pacto";
            return f.label + ": relación " + r + "/100 (" + estado(r).label + "), " + pacto
                    + ", tributo " + (tributoDisponible(f, hoy) ? "disponible" : "usado hoy")
                    + ", comercio " + (comercioDisponible(f, hoy) ? "disponible" : "no disponible");
        }

        /** Paga el tributo diario a una facción para mejorar la relación. */
        public Resultado tributo(Faccion f, long hoy, int[] stock) {
            if (f == null) return Resultado.fallo("Facción desconocida");
            int i = f.ordinal();
            if (ultimoTributo[i] == hoy) {
                return Resultado.fallo("Ya entregaste el tributo de hoy a " + f.label + "; vuelve mañana.");
            }
            if (relacion[i] >= MAX) {
                return Resultado.fallo("La relación con " + f.label + " ya es máxima (" + MAX + "/100).");
            }
            int[] coste = f.tributoCoste();
            if (!puedePagar(stock, coste)) {
                return Resultado.fallo("Faltan recursos para el tributo a " + f.label + ": falta "
                        + falta(stock, coste) + ". Pide " + textoRecursos(coste) + ".");
            }
            pagar(stock, coste);
            relacion[i] = Math.min(MAX, relacion[i] + TRIBUTO_RELACION);
            ultimoTributo[i] = hoy;
            return new Resultado(true, "Tributo entregado a " + f.label + " (" + textoRecursos(coste)
                    + "): relación " + relacion[i] + "/100 (" + estado(relacion[i]).label + ").");
        }

        /** Firma un pacto de no agresión si la relación alcanza el mínimo. */
        public Resultado pacto(Faccion f, long hoy, int[] stock) {
            if (f == null) return Resultado.fallo("Facción desconocida");
            int i = f.ordinal();
            if (pactoActivo(f, hoy)) {
                return Resultado.fallo("Ya tienes un pacto de no agresión con " + f.label
                        + " hasta el día " + (pactoHasta[i] + 1) + ".");
            }
            if (relacion[i] < PACTO_RELACION_MIN) {
                return Resultado.fallo(f.label + " no firmará un pacto con relación " + relacion[i] + "/100"
                        + " (mínimo " + PACTO_RELACION_MIN + "). Mejora la relación con tributos o comercio.");
            }
            int[] coste = f.pactoCoste();
            if (!puedePagar(stock, coste)) {
                return Resultado.fallo("Faltan recursos para el pacto con " + f.label + ": falta "
                        + falta(stock, coste) + ". Pide " + textoRecursos(coste) + ".");
            }
            pagar(stock, coste);
            pactoHasta[i] = hoy + PACTO_DIAS;
            relacion[i] = Math.min(MAX, relacion[i] + PACTO_RELACION);
            return new Resultado(true, "Pacto de no agresión firmado con " + f.label + " por " + PACTO_DIAS
                    + " días (" + textoRecursos(coste) + "). Relación " + relacion[i] + "/100.");
        }

        /** Realiza el intercambio comercial diario con una facción no hostil. */
        public Resultado comercio(Faccion f, long hoy, int[] stock, int cap) {
            if (f == null) return Resultado.fallo("Facción desconocida");
            int i = f.ordinal();
            if (relacion[i] <= HOSTIL_MAX) {
                return Resultado.fallo(f.label + " no comercia con una colonia hostil (relación "
                        + relacion[i] + "/100). Paga un tributo para calmar las cosas.");
            }
            if (ultimoComercio[i] == hoy) {
                return Resultado.fallo("Ya comerciaste hoy con " + f.label + "; el comercio se renueva mañana.");
            }
            int[] entrega = f.comercioEntrega();
            if (!puedePagar(stock, entrega)) {
                return Resultado.fallo("Faltan recursos para comerciar con " + f.label + ": falta "
                        + falta(stock, entrega) + ". Entrega " + textoRecursos(entrega) + ".");
            }
            int[] recibe = comercioRecibe(f, relacion[i]);
            int[] recibido = new int[recibe.length];
            int total = 0;
            for (int r = 0; r < recibe.length; r++) {
                if (recibe[r] <= 0) continue;
                if (r == Economy.Resource.GOLD.ordinal()) {
                    recibido[r] = recibe[r];
                } else {
                    int espacio = Math.max(0, cap - stock[r]);
                    recibido[r] = Math.min(recibe[r], espacio);
                }
                total += recibido[r];
            }
            if (total <= 0) {
                return Resultado.fallo("El almacén está lleno: no cabe lo que ofrece " + f.label + ".");
            }
            pagar(stock, entrega);
            for (int r = 0; r < recibido.length; r++) stock[r] += recibido[r];
            relacion[i] = Math.min(MAX, relacion[i] + COMERCIO_RELACION);
            ultimoComercio[i] = hoy;
            return new Resultado(true, "Comercio con " + f.label + ": entregas " + textoRecursos(entrega)
                    + " y recibes " + textoRecursos(recibido) + ". Relación " + relacion[i] + "/100 ("
                    + estado(relacion[i]).label + ").");
        }

        /**
         * Avance al cambiar el día: caduca pactos, acerca posturas con pacto activo, enfría relaciones
         * tensas y ejecuta asaltos si la facción es hostil y no hay pacto. Modifica {@code stock} y el
         * estado; devuelve los avisos en español para chat/crónica.
         */
        public List<Evento> dia(long hoy, int[] stock) {
            List<Evento> eventos = new ArrayList<>();
            for (Faccion f : Faccion.values()) {
                int i = f.ordinal();
                boolean activo = pactoActivo(f, hoy);
                if (!activo && pactoHasta[i] > 0 && hoy >= pactoHasta[i]) {
                    pactoHasta[i] = 0;
                    eventos.add(new Evento(f, TipoEvento.PACTO_VENCIDO,
                            "El pacto de no agresión con " + f.label + " ha vencido."));
                }
                if (activo) {
                    relacion[i] = Math.min(MAX, relacion[i] + 1);
                    continue;
                }
                if (relacion[i] <= HOSTIL_MAX) {
                    int[] asalto = f.asalto();
                    int[] robado = new int[asalto.length];
                    int total = 0;
                    for (int r = 0; r < asalto.length && r < robado.length; r++) {
                        int tengo = stock == null || r >= stock.length ? 0 : Math.max(0, stock[r]);
                        robado[r] = Math.min(asalto[r], tengo);
                        if (robado[r] > 0 && stock != null && r < stock.length) stock[r] -= robado[r];
                        total += robado[r];
                    }
                    if (total > 0) {
                        eventos.add(new Evento(f, TipoEvento.ASALTO,
                                f.label + " asaltó un convoy de la colonia: -" + textoRecursos(robado)
                                        + ". Un pacto de no agresión o pagar tributo lo evitaría."));
                    }
                } else if (relacion[i] < TENSION_DESDE) {
                    relacion[i] = Math.max(MIN, relacion[i] - 1);
                    if (Math.floorMod(hoy, AVISO_TENSION_DIAS) == 0) {
                        eventos.add(new Evento(f, TipoEvento.AVISO_TENSION,
                                f.label + " desconfía de la colonia (relación " + relacion[i] + "/100)."
                                        + " Un tributo o un pacto mejorarían las cosas."));
                    }
                }
            }
            return eventos;
        }

        /** Guarda una línea por facción con relación, pacto y últimos usos diarios. */
        public List<String> save() {
            List<String> out = new ArrayList<>();
            for (Faccion f : Faccion.values()) {
                int i = f.ordinal();
                out.add("F|" + f.name() + "|" + relacion[i] + "|" + pactoHasta[i] + "|"
                        + ultimoTributo[i] + "|" + ultimoComercio[i]);
            }
            return out;
        }

        /** Carga tolerante: ignora líneas corruptas y deja los valores iniciales si faltan datos. */
        public void load(List<String> lines) {
            reiniciar();
            if (lines == null) return;
            for (String line : lines) {
                if (line == null) continue;
                String[] f = line.split("\\|", -1);
                if (f.length < 6 || !f[0].equals("F")) continue;
                Faccion faction;
                try {
                    faction = Faccion.valueOf(f[1].trim());
                } catch (IllegalArgumentException e) {
                    continue;
                }
                try {
                    int i = faction.ordinal();
                    relacion[i] = Math.max(MIN, Math.min(MAX, Integer.parseInt(f[2].trim())));
                    pactoHasta[i] = Math.max(0, Long.parseLong(f[3].trim()));
                    ultimoTributo[i] = Long.parseLong(f[4].trim());
                    ultimoComercio[i] = Long.parseLong(f[5].trim());
                } catch (NumberFormatException ignored) {
                    // Línea corrupta: se conserva el valor por defecto de esa facción.
                }
            }
        }
    }
}
