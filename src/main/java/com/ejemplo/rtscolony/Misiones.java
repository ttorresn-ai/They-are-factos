package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;

/**
 * Interfaz de Misiones y Modo Historia (T34): lógica pura en español para la vista que comparten
 * el aviso del cliente ({@code Network.MisionesSync}) y el panel ligero {@code MisionesScreen}.
 * No toca Minecraft ni llama a ninguna API: transforma el registro de {@link Historia} y la
 * instantánea de la colonia en un resumen estable y comparable, de modo que el servidor solo
 * reenvía el estado cuando de verdad cambia.
 */
public final class Misiones {
    private Misiones() {}

    public static final String TITULO = "Misiones y Modo Historia";
    public static final String RECOMPENSA_NINGUNA = "ninguna";

    /** Misión ya formateada para la vista, con progreso acotado y legible. */
    public record MisionVista(int id, String titulo, String descripcion, String origen, String perfil,
                              String recompensa, String progreso, int actual, int total,
                              int diaLimite, boolean reactiva, boolean caducada) {
        public MisionVista {
            titulo = seguro(titulo);
            descripcion = seguro(descripcion);
            origen = seguro(origen);
            perfil = seguro(perfil);
            recompensa = seguro(recompensa);
            if (recompensa.isEmpty()) recompensa = RECOMPENSA_NINGUNA;
            progreso = seguro(progreso);
            total = Math.max(1, total);
            actual = Math.max(0, Math.min(actual, total));
            diaLimite = Math.max(0, diaLimite);
        }

        public float fraccion() {
            return Misiones.fraccion(actual, total);
        }

        public boolean tieneRecompensa() {
            return !RECOMPENSA_NINGUNA.equalsIgnoreCase(recompensa);
        }

        public boolean tienePlazo() {
            return diaLimite > 0;
        }

        public String origenTexto() {
            return reactiva || origen.isEmpty() ? "Reactiva" : origen;
        }
    }

    /**
     * Instantánea de la interfaz: historia actual, misiones activas, contadores y recompensas
     * pendientes. Es inmutable y con igualdad por valor para no reenviar paquetes redundantes.
     */
    public record Vista(boolean fundada, String arco, String premisa, String consejero,
                        int capitulo, int capitulos, int activasMax,
                        List<MisionVista> misiones, int completadas, int fallidas,
                        int arcosCompletados, List<String> historial) {
        public Vista {
            arco = seguro(arco);
            premisa = seguro(premisa);
            consejero = seguro(consejero);
            capitulo = Math.max(0, capitulo);
            capitulos = Math.max(0, capitulos);
            activasMax = Math.max(1, activasMax);
            misiones = misiones == null ? List.of() : List.copyOf(misiones);
            completadas = Math.max(0, completadas);
            fallidas = Math.max(0, fallidas);
            arcosCompletados = Math.max(0, arcosCompletados);
            historial = historial == null ? List.of() : List.copyOf(historial);
        }

        public static Vista vacia() {
            return new Vista(false, "", "", "", 0, 0, Historia.MAX_ACTIVAS,
                    List.of(), 0, 0, 0, List.of());
        }

        public int activas() {
            return misiones.size();
        }

        public int capituloMostrado() {
            return capitulos <= 0 ? 0 : Math.min(capitulos, capitulo + 1);
        }

        public float progresoArco() {
            return capitulos <= 0 ? 0f : Misiones.fraccion(capitulo, capitulos);
        }

        public boolean tieneArco() {
            return !arco.isEmpty();
        }

        public String resumenArco() {
            if (!tieneArco()) return "Sin hilo argumental activo";
            String cap = capitulos <= 0 ? "" : " — capítulo " + capituloMostrado() + "/" + capitulos;
            String quien = consejero.isEmpty() ? "" : " (" + consejero + ")";
            return arco + cap + quien;
        }

        public String resumenActivas() {
            return misiones.size() + "/" + activasMax + " misiones activas";
        }

        public int recompensasPendientes() {
            int n = 0;
            for (MisionVista m : misiones) {
                if (m.tieneRecompensa()) n++;
            }
            return n;
        }

        public List<String> recompensasPendientesTexto() {
            List<String> out = new ArrayList<>();
            for (MisionVista m : misiones) {
                if (m.tieneRecompensa()) out.add(m.titulo() + " — " + m.recompensa());
            }
            return out;
        }

        public List<String> historialReciente(int max) {
            if (max <= 0 || historial.isEmpty()) return List.of();
            int from = Math.max(0, historial.size() - max);
            return List.copyOf(historial.subList(from, historial.size()));
        }
    }

    private static String seguro(String text) {
        return text == null ? "" : text;
    }

    /** Total de una misión con la misma regla que {@link Historia#progresoTexto}. */
    static int totalObjetivo(Historia.Mision m) {
        if (m == null || m.objetivo() == null) return 1;
        return switch (m.objetivo()) {
            case AYUNTAMIENTO, SIN_INFECCION, SOLVENTE, SIN_APAGON -> 1;
            default -> Math.max(1, m.cantidad());
        };
    }

    public static MisionVista misionVista(Historia.Mision m, Historia.Estado estado) {
        if (m == null) return null;
        int total = totalObjetivo(m);
        int actual = estado == null ? 0 : Math.max(0, Math.min(Historia.progreso(m, estado), total));
        String progreso = Historia.progresoTexto(m, estado);
        String origen = m.deArco() && m.arco() != null ? m.arco().label : "Reactiva";
        return new MisionVista(m.id(), m.titulo(), m.descripcion(), origen, m.perfil().label,
                Historia.recompensaTexto(m.recompensa()), progreso, actual, total,
                m.diaLimite(), !m.deArco(), m.caducada(estado == null ? m.diaInicio() : estado.dia()));
    }

    /** Construye la vista de la interfaz a partir del registro y la instantánea de la colonia. */
    public static Vista vista(Historia.Registro registro, Historia.Estado estado) {
        if (registro == null) return Vista.vacia();
        Historia.Arco arco = registro.arcoActual();
        List<MisionVista> misiones = new ArrayList<>();
        for (Historia.Mision m : registro.activas()) {
            MisionVista v = misionVista(m, estado);
            if (v != null) misiones.add(v);
        }
        return new Vista(estado != null && estado.fundada(),
                arco == null ? "" : arco.label,
                arco == null ? "" : arco.premisa,
                arco == null ? "" : arco.perfil.label,
                registro.capitulo(),
                arco == null ? 0 : arco.capitulos().size(),
                Historia.MAX_ACTIVAS,
                misiones,
                registro.completadas(),
                registro.fallidas(),
                registro.arcosCompletados(),
                registro.historial());
    }

    public static float fraccion(int actual, int total) {
        int t = Math.max(1, total);
        return Math.max(0f, Math.min(1f, (float) actual / (float) t));
    }

    /** Texto compacto del botón/atajo de la vista RTS; el número es el de misiones activas. */
    public static String etiquetaBoton(Vista vista) {
        int n = vista == null ? 0 : vista.activas();
        return n > 0 ? "M" + Math.min(99, n) : "M";
    }

    /** Líneas de la ficha del botón de misiones, sin componentes de Minecraft. */
    public static List<String> resumenLineas(Vista vista) {
        Vista v = vista == null ? Vista.vacia() : vista;
        List<String> out = new ArrayList<>();
        out.add(v.tieneArco() ? v.resumenArco() : "Sin hilo argumental activo: funda la colonia.");
        out.add(v.resumenActivas() + " · Completadas " + v.completadas() + " · Fallidas " + v.fallidas());
        out.add("Recompensas pendientes: " + v.recompensasPendientes());
        return out;
    }

    /** Desplazamiento con rueda acotado al contenido visible; nunca deja huecos ni saltos. */
    public static int limitarScroll(int actual, int delta, int max) {
        return Math.max(0, Math.min(Math.max(0, max), actual + delta));
    }

    public static int maxScroll(int contenido, int visible) {
        return Math.max(0, contenido - visible);
    }
}
