package com.ejemplo.rtscolony;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gestos de los civiles al hablar. La IA elige uno escribiendo su etiqueta al principio de la
 * respuesta; aquí se interpreta y se calculan las poses. Sin clases de Minecraft.
 */
public enum Gesture {
    EXPLICAR("explicar", "explicas o cuentas algo"),
    SALUDAR("saludar", "saludas o te despides"),
    ASENTIR("asentir", "dices que sí o estás de acuerdo"),
    NEGAR("negar", "dices que no o desconfías"),
    SENALAR("senalar", "indicas un lugar o una dirección"),
    ENCOGERSE("encogerse", "no sabes o te da igual"),
    PENSAR("pensar", "dudas o recuerdas"),
    CELEBRAR("celebrar", "das una buena noticia o te alegras"),
    ALARMA("alarma", "avisas de un peligro o te asustas"),
    LAMENTAR("lamentar", "das una mala noticia o te apenas");

    public final String tag, when;

    Gesture(String tag, String when) {
        this.tag = tag;
        this.when = when;
    }

    /** Respuesta ya sin etiquetas, con el gesto que le corresponde. */
    public record Reply(Gesture gesture, String text) {}

    /** Ángulos en radianes (cabeza: se suman; brazos: destino). weight: 0 = postura normal, 1 = gesto. */
    public record Pose(float weight, float headX, float headY, float headZ,
                       float rightX, float rightY, float rightZ, float leftX, float leftY, float leftZ) {}

    /** Instrucciones para el modelo de lenguaje. */
    public static String instructions() {
        StringBuilder s = new StringBuilder("Empieza SIEMPRE la respuesta con un solo gesto entre corchetes, "
                + "el que mejor encaje con lo que dices:");
        for (Gesture g : values()) s.append(" [").append(g.tag).append("] si ").append(g.when).append(';');
        return s.append(" no uses otros corchetes.").toString();
    }

    private static final Pattern TAG = Pattern.compile("\\[([^\\[\\]]{1,30})]");

    public static Reply parse(String answer) {
        Gesture chosen = null;
        Matcher m = TAG.matcher(answer);
        while (chosen == null && m.find()) chosen = byTag(m.group(1));
        String text = TAG.matcher(answer).replaceAll("").replaceAll(" {2,}", " ").trim();
        return new Reply(chosen != null ? chosen : guess(text), text);
    }

    private static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
    }

    private static Gesture byTag(String tag) {
        String t = plain(tag);
        for (Gesture g : values()) {
            if (g.tag.equals(t)) return g;
        }
        return null;
    }

    /** Por si el modelo olvida la etiqueta. */
    private static Gesture guess(String text) {
        String t = plain(text).replaceAll("^[^a-z]+", "");
        if (t.matches("(?s)(hola|buenos|buenas|adios|hasta)\\b.*")) return SALUDAR;
        if (t.matches("(?s)(si|claro|por supuesto|exacto)\\b.*")) return ASENTIR;
        if (t.matches("(?s)(no|nunca|jamas)\\b.*")) return NEGAR;
        return EXPLICAR;
    }

    /** Duración en ticks de un texto sin voz. */
    public static int readingTicks(String text) {
        return Math.max(40, Math.min(240, text.trim().split("\\s+").length * 8));
    }

    private static final float MAIN = 60, CHANGE = 10; // ticks del gesto y del paso a "explicar"

    /** Pose a los t ticks de empezar, para una frase que dura duration ticks. */
    public Pose pose(float t, float duration) {
        float weight = smooth(Math.min(t / 6, (duration - t) / 8));
        Pose p = raw(t, weight);
        // En frases largas el gesto se hace una vez y después sigue hablando con las manos.
        if (this == EXPLICAR || duration <= MAIN + 2 * CHANGE || t <= MAIN) return p;
        return mix(p, EXPLICAR.raw(t, weight), smooth((t - MAIN) / CHANGE));
    }

    private static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    private static Pose mix(Pose a, Pose b, float k) {
        return new Pose(a.weight, lerp(a.headX, b.headX, k), lerp(a.headY, b.headY, k), lerp(a.headZ, b.headZ, k),
                lerp(a.rightX, b.rightX, k), lerp(a.rightY, b.rightY, k), lerp(a.rightZ, b.rightZ, k),
                lerp(a.leftX, b.leftX, k), lerp(a.leftY, b.leftY, k), lerp(a.leftZ, b.leftZ, k));
    }

    private static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private static float wave(float t, float period) {
        return (float) Math.sin(t * 2 * Math.PI / period);
    }

    private Pose raw(float t, float w) {
        float talk = 0.05F * wave(t, 7); // la cabeza acompaña las sílabas
        float hx = talk, hy = 0, hz = 0, rx = 0, ry = 0, rz = 0.05F, lx = 0, ly = 0, lz = -0.05F;
        switch (this) {
            case EXPLICAR -> {
                rx = -0.75F + 0.3F * wave(t, 22);
                ry = -0.2F + 0.2F * wave(t, 31);
                lx = -0.55F + 0.3F * wave(t + 9, 26);
                ly = 0.2F;
                hz = 0.06F * wave(t, 40);
            }
            case SALUDAR -> {
                rx = -0.2F;
                rz = 2.5F + 0.35F * wave(t, 10);
                hz = 0.1F;
            }
            case ASENTIR -> hx += 0.28F * wave(t, 14);
            case NEGAR -> {
                hy = 0.45F * wave(t, 16);
                rx = -0.5F;
                ry = -0.35F + 0.3F * wave(t, 16);
            }
            case SENALAR -> {
                rx = -1.55F + 0.06F * wave(t, 12);
                ry = 0.1F;
                hy = 0.12F;
            }
            case ENCOGERSE -> {
                rx = -0.45F;
                lx = -0.45F;
                rz = 0.65F;
                lz = -0.65F;
                hz = 0.22F;
            }
            case PENSAR -> {
                rx = -1.5F;
                ry = -0.65F;
                hx += 0.1F;
                hz = -0.14F + 0.04F * wave(t, 34);
                lx = -0.5F;
                ly = 0.6F;
            }
            case CELEBRAR -> {
                float hop = 0.2F * wave(t, 9);
                rx = -2.8F + hop;
                lx = -2.8F + hop;
                rz = -0.4F; // con el brazo en alto, el signo que abre hacia fuera se invierte
                lz = 0.4F;
                hx -= 0.2F;
            }
            case ALARMA -> {
                rx = -1.25F + 0.2F * wave(t, 5);
                lx = -1.25F - 0.2F * wave(t, 5);
                ry = 0.5F; // manos abiertas hacia los lados
                ly = -0.5F;
                hy = 0.55F * wave(t, 24); // mira a los lados
            }
            case LAMENTAR -> {
                hx = 0.42F + 0.04F * wave(t, 20);
                hy = 0.14F * wave(t, 36);
                rx = 0.08F;
                lx = 0.08F;
            }
        }
        return new Pose(w, hx, hy, hz, rx, ry, rz, lx, ly, lz);
    }
}
