package com.ejemplo.rtscolony;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lo que el comandante pide hacer, escrito por la IA como [orden:accion:destino:grupo] o
 * [recordar:texto]. Solo se aceptan valores de estas listas. Sin clases de Minecraft.
 */
public final class Command {
    public enum Action { MOVER, ATACAR }

    public enum Target { AQUI, AYUNTAMIENTO, CUARTEL, NORTE, SUR, ESTE, OESTE, ENEMIGO }

    /** group: UnitKind o null para todas. */
    public record Order(Action action, Target target, UnitKind group) {}

    public record Parsed(List<Order> orders, List<String> notes, String text) {}

    private static final Pattern TAG = Pattern.compile("\\[\\s*(orden|recordar)\\s*:([^\\[\\]]{1,200})]",
            Pattern.CASE_INSENSITIVE);

    private Command() {}

    public static String instructions() {
        return "Puedes mover las tropas. SOLO si el jugador te lo ordena claramente, añade al final una etiqueta "
                + "[orden:accion:destino:grupo] por cada orden. accion: mover o atacar (avanzar peleando). destino: "
                + "aqui (donde está el jugador), ayuntamiento, cuartel, norte, sur, este, oeste o enemigo (el "
                + "infectado más cercano a la ciudad). grupo: todas, " + java.util.Arrays.stream(UnitKind.values())
                        .map(k -> k.label.toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.joining(", "))
                + ". Si te pide que recuerdes algo, añade "
                + "[recordar:texto corto]. No inventes órdenes. El juego dirá después cuántas tropas obedecieron, "
                + "así que no des cifras de cuántas van.";
    }

    public static Parsed parse(String answer) {
        List<Order> orders = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        Matcher m = TAG.matcher(answer);
        while (m.find()) {
            String body = m.group(2).trim();
            if (m.group(1).equalsIgnoreCase("recordar")) {
                if (!body.isEmpty() && notes.size() < 2) notes.add(body.substring(0, Math.min(120, body.length())));
                continue;
            }
            String[] f = body.split(":");
            if (f.length < 2 || orders.size() >= 4) continue;
            Action action = find(Action.values(), f[0]);
            Target target = find(Target.values(), f[1]);
            if (action == null || target == null) continue;
            UnitKind group = null;
            if (f.length > 2 && !plain(f[2]).startsWith("toda")) {
                String wanted = plain(f[2]);
                for (UnitKind k : UnitKind.values()) {
                    String label = plain(k.label);
                    if (wanted.equals(label) || wanted.equals(label + "s") || wanted.equals(label + "es")) group = k;
                }
                if (group == null) continue; // grupo desconocido: mejor no mover a nadie
            }
            orders.add(new Order(action, target, group));
        }
        return new Parsed(orders, notes, TAG.matcher(answer).replaceAll("").replaceAll(" {2,}", " ").trim());
    }

    /** Punto cardinal de un desplazamiento (en Minecraft el norte es -z). */
    public static Target direction(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? Target.ESTE : Target.OESTE;
        return dz > 0 ? Target.SUR : Target.NORTE;
    }

    private static <E extends Enum<E>> E find(E[] values, String s) {
        String wanted = plain(s);
        for (E e : values) {
            if (e.name().toLowerCase(Locale.ROOT).equals(wanted)) return e;
        }
        return null;
    }

    private static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
    }
}
