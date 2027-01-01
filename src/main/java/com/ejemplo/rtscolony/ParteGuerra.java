package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Parte de guerra diario de la colonia. Java puro, sin Minecraft, para poder probar el formateo en
 * español, el acumulado del día, el truncado a los últimos 7 partes y el guardado tolerante. La
 * persistencia en el mundo la hace {@link Colony} en su SavedData, compatible con partidas anteriores.
 */
public final class ParteGuerra {
    public static final int MAX_PARTES = 7;
    private static final int RESOURCES = Economy.Resource.values().length;

    private ParteGuerra() {}

    /**
     * Resumen de un día cerrado. netos va en el orden de Economy.Resource; impuestos y gastos son
     * oro diario; hordas cuenta los avisos de horda y nidos los nidos destruidos.
     */
    public record Dia(int dia, int[] netos, int impuestos, int gastos, int poblacion, int tropas,
                      int bajas, int hordas, int nidos, boolean sinPagar) {
        public Dia {
            int[] copia = new int[RESOURCES];
            if (netos != null) System.arraycopy(netos, 0, copia, 0, Math.min(RESOURCES, netos.length));
            netos = copia;
            dia = Math.max(1, dia);
            impuestos = Math.max(0, impuestos);
            gastos = Math.max(0, gastos);
            poblacion = Math.max(0, poblacion);
            tropas = Math.max(0, tropas);
            bajas = Math.max(0, bajas);
            hordas = Math.max(0, hordas);
            nidos = Math.max(0, nidos);
        }

        @Override
        public int[] netos() {
            return netos.clone();
        }
    }

    /** Acumula lo ocurrido durante el día en curso y lo cierra en un {@link Dia}. */
    public static final class Acumulador {
        private final int[] netos = new int[RESOURCES];
        private int hordas, nidos, bajas;

        public Acumulador() {}

        /** Reconstruye un acumulador guardado (usado al cargar una partida a mitad de día). */
        public Acumulador(int[] netos, int hordas, int nidos, int bajas) {
            if (netos != null) System.arraycopy(netos, 0, this.netos, 0, Math.min(RESOURCES, netos.length));
            this.hordas = Math.max(0, hordas);
            this.nidos = Math.max(0, nidos);
            this.bajas = Math.max(0, bajas);
        }

        public void sumarNeto(int[] net) {
            if (net == null) return;
            for (int i = 0; i < RESOURCES && i < net.length; i++) netos[i] += net[i];
        }

        public void horda() {
            hordas++;
        }

        public void nido() {
            nidos++;
        }

        public void baja() {
            bajas++;
        }

        public Dia cerrar(int dia, int impuestos, int gastos, int poblacion, int tropas, boolean sinPagar) {
            return new Dia(dia, netos, impuestos, gastos, poblacion, tropas, bajas, hordas, nidos, sinPagar);
        }

        public void reiniciar() {
            java.util.Arrays.fill(netos, 0);
            hordas = nidos = bajas = 0;
        }

        public int[] netos() {
            return netos.clone();
        }

        public int hordas() {
            return hordas;
        }

        public int nidos() {
            return nidos;
        }

        public int bajas() {
            return bajas;
        }
    }

    /** Texto completo en español, una línea por bloque, con acentos correctos. */
    public static String formato(Dia d) {
        if (d == null) return "Sin parte de guerra.";
        List<String> lines = new ArrayList<>();
        lines.add("Parte de guerra — Día " + d.dia());
        lines.add("Recursos netos: " + recursos(d.netos));
        int balance = d.impuestos() - d.gastos();
        lines.add("Oro diario: impuestos +" + d.impuestos() + ", mantenimiento -" + d.gastos()
                + " (neto " + conSigno(balance) + ")"
                + (d.sinPagar() ? " · sin pagar: producción a la mitad" : ""));
        lines.add("Población: " + d.poblacion() + " · Tropas: " + d.tropas());
        lines.add(d.bajas() == 0 ? "Bajas: sin bajas" : "Bajas: " + d.bajas());
        lines.add("Avisos de horda/nidos: " + avisos(d.hordas(), d.nidos()));
        return String.join("\n", lines);
    }

    private static String recursos(int[] netos) {
        List<String> parts = new ArrayList<>();
        Economy.Resource[] resources = Economy.Resource.values();
        for (int i = 0; i < RESOURCES && i < netos.length && i < resources.length; i++) {
            if (netos[i] == 0) continue;
            parts.add(conSigno(netos[i]) + " " + resources[i].label.toLowerCase(Locale.ROOT));
        }
        return parts.isEmpty() ? "sin cambios" : String.join(", ", parts);
    }

    private static String conSigno(int n) {
        return (n >= 0 ? "+" : "") + n;
    }

    private static String avisos(int hordas, int nidos) {
        if (hordas == 0 && nidos == 0) return "ninguno";
        List<String> parts = new ArrayList<>();
        if (hordas > 0) parts.add(hordas + (hordas == 1 ? " horda" : " hordas"));
        if (nidos > 0) parts.add(nidos + (nidos == 1 ? " nido destruido" : " nidos destruidos"));
        return String.join(", ", parts);
    }

    /**
     * Últimos partes guardados, del más antiguo al más reciente, con tope de {@link #MAX_PARTES}.
     * Reemplaza un parte del mismo día para no duplicarlo.
     */
    public static final class Registro {
        private final List<Dia> partes = new ArrayList<>();

        public Registro() {}

        public void add(Dia d) {
            if (d == null) return;
            for (int i = 0; i < partes.size(); i++) {
                if (partes.get(i).dia() == d.dia()) {
                    partes.set(i, d);
                    return;
                }
            }
            partes.add(d);
            while (partes.size() > MAX_PARTES) partes.remove(0);
        }

        public int size() {
            return partes.size();
        }

        public boolean isEmpty() {
            return partes.isEmpty();
        }

        /** Copia en orden (antiguo primero) para consultar sin poder modificar el registro. */
        public List<Dia> partes() {
            return Collections.unmodifiableList(new ArrayList<>(partes));
        }

        /** Formato de guardado: una línea por parte con campos separados por |. */
        public List<String> save() {
            List<String> out = new ArrayList<>();
            for (Dia d : partes) {
                StringBuilder net = new StringBuilder();
                int[] n = d.netos;
                for (int i = 0; i < n.length; i++) {
                    if (i > 0) net.append(',');
                    net.append(n[i]);
                }
                out.add(d.dia() + "|" + net + "|" + d.impuestos() + "|" + d.gastos() + "|" + d.poblacion()
                        + "|" + d.tropas() + "|" + d.bajas() + "|" + d.hordas() + "|" + d.nidos() + "|"
                        + (d.sinPagar() ? "1" : "0"));
            }
            return out;
        }

        /** Carga tolerante: ignora líneas corruptas, aplica el tope y reemplaza días repetidos. */
        public void load(List<String> lines) {
            partes.clear();
            if (lines == null) return;
            for (String line : lines) {
                if (line == null) continue;
                String[] f = line.split("\\|", -1);
                if (f.length < 10) continue;
                try {
                    int dia = Integer.parseInt(f[0].trim());
                    int[] netos = new int[RESOURCES];
                    String[] values = f[1].trim().isEmpty() ? new String[0] : f[1].trim().split(",");
                    for (int i = 0; i < Math.min(RESOURCES, values.length); i++) {
                        netos[i] = Integer.parseInt(values[i].trim());
                    }
                    Dia d = new Dia(dia, netos,
                            Integer.parseInt(f[2].trim()), Integer.parseInt(f[3].trim()),
                            Integer.parseInt(f[4].trim()), Integer.parseInt(f[5].trim()),
                            Integer.parseInt(f[6].trim()), Integer.parseInt(f[7].trim()),
                            Integer.parseInt(f[8].trim()), "1".equals(f[9].trim()));
                    add(d);
                } catch (NumberFormatException ignored) {
                    // Línea corrupta o de otra versión: se descarta sin romper la carga.
                }
            }
        }
    }
}
