package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;

/**
 * Ayuda en español y primeros pasos (T32): controles básicos, bucle de juego y seis objetivos
 * iniciales. Java puro, sin Minecraft, para poder probarlo con JUnit. El estado de los objetivos se
 * evalúa a partir de una instantánea de la colonia y se marca automáticamente al cumplirse.
 */
public final class Ayuda {
    private Ayuda() {}

    public static final String TITULO = "Ayuda y primeros pasos";

    public record Control(String tecla, String accion) {}

    public record Paso(String titulo, String texto) {}

    public enum Objetivo {
        AYUNTAMIENTO("Fundar el Ayuntamiento", "Coloca el Ayuntamiento: fija el origen de la colonia."),
        PRIMERA_CALLE("Abrir la primera calle", "Elige Calle y arrastra para conectar los lotes."),
        PRIMERA_CASA("Construir la primera casa", "La Casa da población, obreros e impuestos."),
        PRIMER_PRODUCTOR("Poner un productor", "Leñador, Cantera, Granja, Cazador, Pescador o Mina."),
        LABORATORIO("Levantar el Laboratorio", "El Laboratorio abre Pólvora y las primeras armas."),
        PRIMERA_INVESTIGACION("Completar una investigación", "Investiga Pólvora u otra tecnología en el Laboratorio.");

        public final String label;
        public final String hint;

        Objetivo(String label, String hint) {
            this.label = label;
            this.hint = hint;
        }
    }

    /**
     * Instantánea mínima de la colonia para marcar los objetivos iniciales. Los contadores cuentan
     * edificios terminados y sanos (el Ayuntamiento cuenta desde que se coloca para fundar).
     */
    public record Snapshot(boolean townHall, int roads, int houses, int producers, int laboratories,
                           boolean researchDone) {
        public static Snapshot vacio() {
            return new Snapshot(false, 0, 0, 0, 0, false);
        }
    }

    private static final List<Control> CONTROLES = List.of(
            new Control("K", "Abrir la vista RTS; WASD mueve, Q/E gira, rueda zoom y Esc sale."),
            new Control("F2", "Abrir o cerrar esta ayuda y primeros pasos."),
            new Control("M", "Abrir o cerrar Misiones y Modo Historia: arco, misiones activas y recompensas."),
            new Control("Clic izq. / arrastrar", "Construir, seleccionar o limpiar el terreno."),
            new Control("Clic der.", "Mover, atacar o atrincherar tropas."),
            new Control("Arrastrar", "Seleccionar tropas; Ctrl+1…9 guarda grupos y 1…9 los elige."),
            new Control("X / Z", "Detener / mantener la posición."),
            new Control("P / C", "Patrullar (Mayús añade puntos de control) / atacar avanzando."),
            new Control("R", "Mantén y suelta sobre la rueda de órdenes."),
            new Control("F / V", "Cambiar formación / postura."),
            new Control("G", "Retaguardia: mantiene el puesto atrincherado y marcha detrás."),
            new Control("U", "Controlar directamente una unidad (Esc o U para salir)."),
            new Control("B / N", "Subir o bajar tripulación / recargar munición."),
            new Control("J / H", "Hablar con la IA / hablar por voz con un NPC."),
            new Control("+ / -", "Ajustar el tamaño de la interfaz en la vista RTS."),
            new Control("Espacio", "Ir al edificio atacado cuando hay una alerta."));

    private static final List<Paso> BUCLE = List.of(
            new Paso("1. Fundar", "Coloca el Ayuntamiento en terreno llano: fija la cuadrícula y la zona segura. La guardia inicial es gratis."),
            new Paso("2. Construir", "Traza calles y arma lotes que toquen una calle. Empieza por una Casa para ganar población y obreros."),
            new Paso("3. Producir", "Construye Leñador, Cantera, Granja, Cazador, Pescador o Mina cerca de su recurso. Los ciclos duran 30 s y necesitan obreros."),
            new Paso("4. Investigar", "Levanta el Laboratorio y estudia Pólvora → Fusilería → Armas de apoyo. Solo se investiga una cosa a la vez."),
            new Paso("5. Defenderse", "Levanta murallas, puertas y torres, recluta tropas en el Cuartel y atrincheralas con clic derecho. Las hordas llegan con el ruido o la noche."));

    public static List<Control> controles() {
        return CONTROLES;
    }

    public static List<Paso> bucle() {
        return BUCLE;
    }

    public static boolean cumple(Objetivo o, Snapshot s) {
        if (o == null || s == null) return false;
        return switch (o) {
            case AYUNTAMIENTO -> s.townHall();
            case PRIMERA_CALLE -> s.roads() >= 1;
            case PRIMERA_CASA -> s.houses() >= 1;
            case PRIMER_PRODUCTOR -> s.producers() >= 1;
            case LABORATORIO -> s.laboratories() >= 1;
            case PRIMERA_INVESTIGACION -> s.researchDone();
        };
    }

    /** Objetivos ya cumplidos en la instantánea, en el orden del catálogo. */
    public static List<Objetivo> cumplidos(Snapshot s) {
        List<Objetivo> out = new ArrayList<>();
        if (s == null) return out;
        for (Objetivo o : Objetivo.values()) {
            if (cumple(o, s)) out.add(o);
        }
        return out;
    }

    public static int completados(Snapshot s) {
        return cumplidos(s).size();
    }

    public static String progreso(Snapshot s) {
        return completados(s) + "/" + Objetivo.values().length;
    }

    /** Marca legible de un objetivo: [x] cumplido, [ ] pendiente. */
    public static String marca(Objetivo o, Snapshot s) {
        return cumple(o, s) ? "[x]" : "[ ]";
    }

    /** Texto completo en español para el comando /rtscolony ayuda. */
    public static List<String> lineasChat(Snapshot s) {
        Snapshot snapshot = s == null ? Snapshot.vacio() : s;
        List<String> lines = new ArrayList<>();
        lines.add(TITULO + " (pulsa F2 en el juego para abrir el panel):");
        lines.add("Controles:");
        for (Control c : CONTROLES) {
            lines.add("  " + c.tecla() + " — " + c.accion());
        }
        lines.add("Bucle de juego:");
        for (Paso p : BUCLE) {
            lines.add("  " + p.titulo() + ": " + p.texto());
        }
        lines.add("Objetivos iniciales (" + progreso(snapshot) + "):");
        for (Objetivo o : Objetivo.values()) {
            boolean done = cumple(o, snapshot);
            lines.add("  " + marca(o, snapshot) + " " + o.label + (done ? "" : " — " + o.hint));
        }
        return lines;
    }
}
