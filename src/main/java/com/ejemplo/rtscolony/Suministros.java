package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Evento de suministros periódico (T30): programación, punto de caída, recompensa, guardianes,
 * caducidad y textos en español. Java puro, sin Minecraft, para poder probarlo. La parte de mundo
 * (caja visible, guardianes, chat y radar) vive en {@link SuministrosMundo}.
 */
public final class Suministros {
    private Suministros() {}

    public static final int DIAS_POR_DEFECTO = 3;
    public static final int MIN_DIAS = 1;
    public static final int MAX_DIAS = 30;
    /** Distancia del Ayuntamiento a la que cae la caja (bloques). */
    public static final int DIST_MIN = 40;
    public static final int DIST_MAX = 80;
    /** Días de juego que la caja permanece antes de perderse. */
    public static final int VIDA_DIAS = 2;
    /** Tope duro de la recompensa total (unidades de recursos). */
    public static final int MAX_RECOMPENSA = 300;
    public static final int GUARDIAS_MIN = 3;
    public static final int GUARDIAS_MAX = 5;
    /** Radio en bloques para recoger la caja con una tropa, un civil o el jugador. */
    public static final int RECOJO_RADIO = 6;

    // Orden de Economy.Resource: madera, piedra, comida, oro, hierro, carbón, cobre, diamante.
    private static final int[] BASE = {60, 50, 50, 40, 25, 20, 10, 0};

    /** Desplazamiento respecto al Ayuntamiento; distancia es la euclídea redondeada. */
    public record Punto(int dx, int dz, int distancia) {}

    /** Evento activo: coordenadas absolutas, día de caída/caducidad, guardianes y recompensa. */
    public record Activo(int id, int x, int z, long diaCaida, long diaCaduca, int guardianes, int[] recompensa) {
        public Activo {
            recompensa = recompensa == null
                    ? new int[Economy.Resource.values().length] : recompensa.clone();
        }

        @Override
        public int[] recompensa() {
            return recompensa.clone();
        }
    }

    public static int intervalo(int dias) {
        return Math.max(MIN_DIAS, Math.min(MAX_DIAS, dias));
    }

    public static long proximoCaducidad(long diaCaida) {
        return diaCaida + VIDA_DIAS;
    }

    public static boolean caducado(long diaActual, Activo activo) {
        return activo != null && diaActual >= activo.diaCaduca();
    }

    /** Punto de caída determinista con una semilla, a 40-80 bloques del Ayuntamiento. */
    public static Punto punto(long seed, int hallX, int hallZ) {
        Random random = new Random(seed);
        double angle = random.nextDouble() * Math.PI * 2;
        // 41..79 evita que el redondeo entero saque la distancia del rango 40..80.
        int distancia = DIST_MIN + 1 + random.nextInt(DIST_MAX - DIST_MIN - 1);
        int dx = (int) Math.round(Math.cos(angle) * distancia);
        int dz = (int) Math.round(Math.sin(angle) * distancia);
        return new Punto(dx, dz, (int) Math.round(Math.hypot(dx, dz)));
    }

    /** Recompensa determinista, positiva y acotada a {@link #MAX_RECOMPENSA} en total. */
    public static int[] recompensa(long seed) {
        Random random = new Random(seed * 31L + 7L);
        int[] r = BASE.clone();
        r[Economy.Resource.WOOD.ordinal()] += random.nextInt(21);  // +0..20
        r[Economy.Resource.FOOD.ordinal()] += random.nextInt(11);  // +0..10
        r[Economy.Resource.IRON.ordinal()] += random.nextInt(6);    // +0..5
        return r;
    }

    public static int guardianes(long seed) {
        Random random = new Random(seed * 17L + 3L);
        return GUARDIAS_MIN + random.nextInt(GUARDIAS_MAX - GUARDIAS_MIN + 1);
    }

    public static int total(int[] recompensa) {
        if (recompensa == null) return 0;
        int total = 0;
        for (int n : recompensa) total += Math.max(0, n);
        return total;
    }

    public static boolean dentroDeRadio(int x, int z, int puntoX, int puntoZ, int radio) {
        double dx = x - puntoX, dz = z - puntoZ;
        return dx * dx + dz * dz <= (double) radio * radio;
    }

    /** Rumbo en español (norte, sur, este u oeste) desde el Ayuntamiento hasta la caja. */
    public static String direccion(int hallX, int hallZ, int x, int z) {
        return Command.direction(x - hallX, z - hallZ).name().toLowerCase(Locale.ROOT);
    }

    public static String aviso(int hallX, int hallZ, Activo activo) {
        int distancia = (int) Math.round(Math.hypot(activo.x() - hallX, activo.z() - hallZ));
        return "¡Suministros caídos! Caja de la Frontera al " + direccion(hallX, hallZ, activo.x(), activo.z())
                + " (X " + activo.x() + ", Z " + activo.z() + ") a " + distancia
                + " bloques del Ayuntamiento. " + activo.guardianes()
                + " infectados la custodian; recógela antes de " + VIDA_DIAS + " días de juego.";
    }

    public static String recompensaTexto(int[] recompensa) {
        if (recompensa == null) return "ninguna";
        List<String> parts = new ArrayList<>();
        Economy.Resource[] resources = Economy.Resource.values();
        for (int i = 0; i < recompensa.length && i < resources.length; i++) {
            if (recompensa[i] <= 0) continue;
            parts.add("+" + recompensa[i] + " " + resources[i].label.toLowerCase(Locale.ROOT));
        }
        return parts.isEmpty() ? "ninguna" : String.join(", ", parts);
    }

    public static String textoRecogida(int[] recompensa) {
        return "Suministros recogidos: " + recompensaTexto(recompensa) + ".";
    }

    public static String textoGuardianes(int[] recompensa) {
        return "Guardianes de la caja eliminados. Suministros asegurados: " + recompensaTexto(recompensa) + ".";
    }

    public static String textoPerdida() {
        return "Se perdió el envío de suministros: nadie llegó a la caja a tiempo.";
    }

    /**
     * Estado puro del evento: próxima caída, evento activo y contadores. La persistencia en el
     * mundo la hace {@link SuministrosMundo} mediante {@link #save()} / {@link #load(List)}.
     */
    public static final class Control {
        private long nextDay = -1;
        private Activo activo;
        private int sequence;
        private int caidos, recogidos, perdidos;

        public long nextDay() {
            return nextDay;
        }

        public Activo activo() {
            return activo;
        }

        public int caidos() {
            return caidos;
        }

        public int recogidos() {
            return recogidos;
        }

        public int perdidos() {
            return perdidos;
        }

        /** Programa la primera caída si aún no hay calendario (partidas nuevas o anteriores). */
        public void ensureScheduled(long today, int intervalDays) {
            if (nextDay < 0) nextDay = today + intervalo(intervalDays);
        }

        public boolean due(long today) {
            return activo == null && nextDay >= 0 && today >= nextDay;
        }

        public Activo start(long today, int intervalDays, int hallX, int hallZ, long seed) {
            if (activo != null) return activo;
            int dias = intervalo(intervalDays);
            Punto p = punto(seed, hallX, hallZ);
            Activo a = new Activo(++sequence, hallX + p.dx(), hallZ + p.dz(), today,
                    proximoCaducidad(today), guardianes(seed), recompensa(seed));
            activo = a;
            nextDay = today + dias;
            caidos++;
            return a;
        }

        /** Caduca la caja si ya pasaron {@link #VIDA_DIAS} días; devuelve true si se perdió. */
        public boolean expire(long today, int intervalDays) {
            if (!caducado(today, activo)) return false;
            activo = null;
            perdidos++;
            nextDay = Math.max(nextDay, today + intervalo(intervalDays));
            return true;
        }

        /** Recoge la caja activa y devuelve su recompensa, o null si no había evento. */
        public int[] collect(long today, int intervalDays) {
            if (activo == null) return null;
            int[] reward = activo.recompensa();
            activo = null;
            recogidos++;
            nextDay = Math.max(nextDay, today + intervalo(intervalDays));
            return reward;
        }

        /** Formato de guardado: una línea "C|..." y, si hay evento, "A|...". */
        public List<String> save() {
            List<String> out = new ArrayList<>();
            out.add("C|" + nextDay + "|" + sequence + "|" + caidos + "|" + recogidos + "|" + perdidos);
            Activo a = activo;
            if (a != null) {
                StringBuilder reward = new StringBuilder();
                int[] r = a.recompensa;
                for (int i = 0; i < r.length; i++) {
                    if (i > 0) reward.append(',');
                    reward.append(r[i]);
                }
                out.add("A|" + a.id() + "|" + a.x() + "|" + a.z() + "|" + a.diaCaida() + "|"
                        + a.diaCaduca() + "|" + a.guardianes() + "|" + reward);
            }
            return out;
        }

        /** Carga tolerante: ignora líneas corruptas y deja el control vacío si no hay datos válidos. */
        public void load(List<String> lines) {
            nextDay = -1;
            activo = null;
            sequence = caidos = recogidos = perdidos = 0;
            if (lines == null) return;
            for (String line : lines) {
                if (line == null) continue;
                String[] f = line.split("\\|", -1);
                if (f.length == 0) continue;
                try {
                    if (f[0].equals("C") && f.length >= 6) {
                        nextDay = Long.parseLong(f[1].trim());
                        sequence = Math.max(0, Integer.parseInt(f[2].trim()));
                        caidos = Math.max(0, Integer.parseInt(f[3].trim()));
                        recogidos = Math.max(0, Integer.parseInt(f[4].trim()));
                        perdidos = Math.max(0, Integer.parseInt(f[5].trim()));
                    } else if (f[0].equals("A") && f.length >= 8) {
                        int id = Integer.parseInt(f[1].trim());
                        int x = Integer.parseInt(f[2].trim());
                        int z = Integer.parseInt(f[3].trim());
                        long drop = Long.parseLong(f[4].trim());
                        long expire = Long.parseLong(f[5].trim());
                        int guards = Integer.parseInt(f[6].trim());
                        String[] parts = f[7].trim().split(",", -1);
                        int[] reward = new int[Economy.Resource.values().length];
                        if (parts.length != reward.length) continue;
                        boolean ok = true;
                        for (int i = 0; i < reward.length; i++) {
                            reward[i] = Integer.parseInt(parts[i].trim());
                            if (reward[i] < 0) ok = false;
                        }
                        if (!ok || guards < 0 || expire <= drop) continue;
                        activo = new Activo(Math.max(0, id), x, z, drop, expire, guards, reward);
                        sequence = Math.max(sequence, Math.max(0, id));
                    }
                } catch (NumberFormatException ignored) {
                    // línea corrupta: se ignora
                }
            }
        }
    }
}
