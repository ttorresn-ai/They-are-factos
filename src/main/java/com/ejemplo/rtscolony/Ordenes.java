package com.ejemplo.rtscolony;

import java.util.Arrays;

/**
 * Lógica pura de órdenes tácticas (T35): formaciones (bloque, línea, columna, dispersa, cuña,
 * círculo y táctica), puesto de retaguardia y comportamiento de atrincheramiento en campo abierto.
 * Sin clases de Minecraft para poder probarla con JUnit y usarla desde cliente y servidor.
 */
public final class Ordenes {
    private Ordenes() {}

    // Mismos valores que Army.BLOCK..Army.TACTICAL y el paquete TroopNet.Order/Reform.
    public static final int BLOCK = 0, LINE = 1, COLUMN = 2, SPREAD = 3, WEDGE = 4, CIRCLE = 5, TACTICAL = 6;
    public static final int FORMACIONES = 7;

    public static final String[] ETIQUETAS = {
            "Bloque", "Línea", "Columna", "Dispersa", "Cuña", "Círculo", "Táctica"
    };

    /** Distancia extra hacia atrás que ocupa una unidad marcada como retaguardia. */
    public static final double RETAGUARDIA_FONDO = 4.0;

    /** Desplazamiento relativo al destino: lateral (derecha positiva) y fondo (detrás positivo). */
    public record Puesto(double lateral, double fondo, boolean retaguardia) {}

    public static int normalizar(int formacion) {
        return formacion < BLOCK || formacion >= FORMACIONES ? TACTICAL : formacion;
    }

    public static String etiqueta(int formacion) {
        return ETIQUETAS[normalizar(formacion)];
    }

    /**
     * Calcula un puesto por unidad en el orden de entrada. Ordena internamente por rol (tanque,
     * cuerpo a cuerpo, línea de fuego, distancia y apoyo) y, a igualdad, por alcance, igual que la
     * formación táctica. Las unidades con {@code retaguardia[i]} se colocan {@link #RETAGUARDIA_FONDO}
     * bloques más atrás.
     */
    public static Puesto[] formacion(int formacion, int[] roles, double[] rangos, boolean[] retaguardia) {
        return formacion(formacion, roles, rangos, retaguardia, 0);
    }

    /** {@code frente} = unidades por fila elegidas al arrastrar; 0 = automático. */
    public static Puesto[] formacion(int formacion, int[] roles, double[] rangos, boolean[] retaguardia, int frente) {
        int n = roles == null ? 0 : roles.length;
        if (n == 0) return new Puesto[0];
        formacion = normalizar(formacion);
        double[] alcances = new double[n];
        for (int i = 0; i < n; i++) {
            alcances[i] = rangos != null && i < rangos.length ? rangos[i] : 0;
        }
        Integer[] orden = new Integer[n];
        for (int i = 0; i < n; i++) orden[i] = i;
        final int[] r = roles;
        final double[] g = alcances;
        Arrays.sort(orden, (a, b) -> {
            int c = Integer.compare(r[a], r[b]);
            return c != 0 ? c : Double.compare(g[a], g[b]);
        });
        int[] rolOrdenado = new int[n];
        for (int i = 0; i < n; i++) rolOrdenado[i] = r[orden[i]];

        int width = switch (formacion) {
            case LINE -> Math.min(frente > 0 ? frente : 16, n);
            case COLUMN -> 2;
            default -> frente > 0 ? Math.min(frente, n) : (int) Math.ceil(Math.sqrt(n * 2.0));
        };
        double gap = formacion == SPREAD ? 4 : 2;

        // Táctica: cada rol ocupa sus propias filas, centradas y separadas por un hueco.
        int frontage = frente > 0 ? frente : Math.max(4, Math.min(12, (int) Math.ceil(Math.sqrt(n * 3.0))));
        double[][] spots = new double[n][];
        double depth = 0;
        if (formacion == TACTICAL) {
            for (int start = 0; start < n; ) {
                int end = start;
                while (end < n && rolOrdenado[end] == rolOrdenado[start]) end++;
                for (int i = start; i < end; i += frontage) {
                    int inRow = Math.min(frontage, end - i);
                    for (int k = 0; k < inRow; k++) {
                        spots[i + k] = new double[] {(k - (inRow - 1) / 2.0) * 2, depth};
                    }
                    depth += 2;
                }
                depth += 1;
                start = end;
            }
        }

        Puesto[] out = new Puesto[n];
        for (int i = 0; i < n; i++) {
            double right = (i % width - (Math.min(width, n) - 1) / 2.0) * gap;
            double back = (i / width) * gap;
            if (formacion == TACTICAL) {
                right = spots[i][0];
                back = spots[i][1] - (depth - 3) / 2;
            } else if (formacion == WEDGE) { // punta delante, cada fila más ancha
                int row = (int) ((Math.sqrt(8 * i + 1) - 1) / 2);
                right = (i - row * (row + 1) / 2 - row / 2.0) * gap;
                back = row * gap;
            } else if (formacion == CIRCLE) {
                double angle = 2 * Math.PI * i / n;
                double radius = Math.max(2, n * gap / (2 * Math.PI));
                right = Math.cos(angle) * radius;
                back = Math.sin(angle) * radius;
            }
            int original = orden[i];
            boolean atras = retaguardia != null && original < retaguardia.length && retaguardia[original];
            out[original] = new Puesto(right, back + (atras ? RETAGUARDIA_FONDO : 0), atras);
        }
        return out;
    }

    /**
     * Destino {x, z} de cada unidad. Lo usan el servidor (para mover) y el cliente (para dibujar los
     * recuadros), así coinciden. Entre unidades iguales, la de la izquierda va al puesto de la izquierda
     * para que no se crucen. (fx, fz) es hacia dónde mira la formación.
     */
    public static double[][] destinos(int formacion, int[] roles, double[] rangos, boolean[] retaguardia,
            double[] xs, double[] zs, double tx, double tz, double fx, double fz, int frente) {
        int n = roles.length;
        double largo = Math.hypot(fx, fz);
        double ax = largo < 0.01 ? 0 : fx / largo, az = largo < 0.01 ? 1 : fz / largo;
        Puesto[] puestos = formacion(formacion, roles, rangos, retaguardia, frente);
        double[][] out = new double[n][];
        boolean[] hecho = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (hecho[i]) continue;
            java.util.List<Integer> grupo = new java.util.ArrayList<>();
            for (int k = i; k < n; k++) {
                if (roles[k] == roles[i] && rangos[k] == rangos[i] && retaguardia[k] == retaguardia[i]) {
                    grupo.add(k);
                    hecho[k] = true;
                }
            }
            var unidades = new java.util.ArrayList<>(grupo);
            unidades.sort(java.util.Comparator.comparingDouble(k -> -xs[k] * az + zs[k] * ax));
            var huecos = new java.util.ArrayList<>(grupo);
            huecos.sort(java.util.Comparator.<Integer>comparingDouble(k -> puestos[k].lateral())
                    .thenComparingDouble(k -> puestos[k].fondo()));
            for (int k = 0; k < grupo.size(); k++) {
                Puesto p = puestos[huecos.get(k)];
                out[unidades.get(k)] = new double[] {
                        tx - az * p.lateral() - ax * p.fondo(), tz + ax * p.lateral() - az * p.fondo()};
            }
        }
        return out;
    }

    /**
     * Arrastre de A a B = línea del frente. Devuelve {centro x, centro z, mira x, mira z, unidades por fila};
     * la formación mira al lado contrario de donde vienen las tropas (cx, cz).
     */
    public static double[] arrastre(double ax, double az, double bx, double bz, double cx, double cz) {
        double mx = (ax + bx) / 2, mz = (az + bz) / 2, largo = Math.hypot(bx - ax, bz - az);
        double fx = largo < 0.01 ? mx - cx : -(bz - az) / largo, fz = largo < 0.01 ? mz - cz : (bx - ax) / largo;
        if (fx * (mx - cx) + fz * (mz - cz) < 0) {
            fx = -fx;
            fz = -fz;
        }
        return new double[] {mx, mz, fx, fz, Math.max(2, (int) (largo / 2) + 1)};
    }

    /**
     * ¿La unidad atrincherada en campo abierto mantiene su puesto? La retaguardia sin blanco
     * fijado y sin orden de marcha no maniobra ni persigue: se queda en su puesto disparando.
     */
    public static boolean mantienePuesto(boolean rearguard, boolean sinMovimiento, boolean blancoFijado) {
        return rearguard && sinMovimiento && !blancoFijado;
    }

    /** La retaguardia solo persigue cuerpo a cuerpo si hay un blanco fijado explícitamente. */
    public static boolean puedePerseguir(boolean rearguard, boolean blancoFijado) {
        return !rearguard || blancoFijado;
    }
}
