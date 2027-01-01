package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Crónica de la colonia: hasta 100 entradas con día, hora y texto en español. Es Java puro, sin
 * Minecraft, para poder probar el truncado, el orden, los duplicados y el guardado. La persistencia
 * en el mundo la hace {@link Colony} en su SavedData, de forma compatible con partidas anteriores.
 */
public final class Cronica {
    public static final int MAX_ENTRADAS = 100;

    private Cronica() {}

    /** Una entrada de la crónica. day es el día humano (empieza en 1) y hora va de 0 a 23. */
    public record Entrada(int dia, int hora, String texto) {}

    /** Día humano de la colonia a partir del día de Minecraft (0 -> Día 1). */
    public static int dia(long day) {
        return (int) Math.max(0L, day) + 1;
    }

    /** Hora del reloj de Minecraft: el tick 0 son las 06:00 y cada 1000 ticks suma una hora. */
    public static int hora(long dayTime) {
        long ticks = Math.floorMod(dayTime, 24000L);
        return (int) ((6L + ticks * 24L / 24000L) % 24L);
    }

    /** Texto legible en español: "Día 3 · 14:00 — ...". */
    public static String formato(Entrada e) {
        return "Día " + e.dia() + " · " + String.format(Locale.ROOT, "%02d:00", e.hora()) + " — " + e.texto();
    }

    /** Quita saltos de línea, tabuladores y espacios repetidos para que cada entrada ocupe una línea. */
    static String limpiar(String texto) {
        if (texto == null) return "";
        return texto.replaceAll("[\\r\\n\\t]+", " ").replaceAll(" {2,}", " ").trim();
    }

    /**
     * Registro persistente en memoria. Mantiene el orden de llegada (de la más antigua a la más
     * reciente), descarta las más viejas al superar {@link #MAX_ENTRADAS} y no repite una entrada
     * idéntica (mismo día, hora y texto).
     */
    public static final class Registro {
        private final List<Entrada> entradas = new ArrayList<>();

        public Registro() {}

        public boolean add(int dia, int hora, String texto) {
            String limpio = limpiar(texto);
            if (limpio.isEmpty()) return false;
            int d = Math.max(1, dia);
            int h = Math.floorMod(hora, 24);
            Entrada nueva = new Entrada(d, h, limpio);
            if (entradas.contains(nueva)) return false;
            entradas.add(nueva);
            while (entradas.size() > MAX_ENTRADAS) entradas.remove(0);
            return true;
        }

        public int size() {
            return entradas.size();
        }

        public boolean isEmpty() {
            return entradas.isEmpty();
        }

        /** Copia en orden (antigua primero) para consultar sin poder modificar el registro. */
        public List<Entrada> entradas() {
            return Collections.unmodifiableList(new ArrayList<>(entradas));
        }

        /** Formato de guardado: una línea "dia|hora|texto" por entrada. */
        public List<String> save() {
            List<String> out = new ArrayList<>();
            for (Entrada e : entradas) out.add(e.dia() + "|" + e.hora() + "|" + e.texto());
            return out;
        }

        /** Carga tolerante: ignora líneas corruptas, aplica el límite y evita duplicados. */
        public void load(List<String> lines) {
            entradas.clear();
            if (lines == null) return;
            for (String line : lines) {
                if (line == null) continue;
                String[] fields = line.split("\\|", 3);
                if (fields.length < 3) continue;
                int d, h;
                try {
                    d = Integer.parseInt(fields[0].trim());
                    h = Integer.parseInt(fields[1].trim());
                } catch (NumberFormatException e) {
                    continue;
                }
                add(d, h, fields[2]);
            }
        }
    }
}
