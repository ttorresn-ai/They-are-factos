package com.ejemplo.rtscolony.sbw;

/** Cálculos de rumbo, sin dependencias de Minecraft para poder probarlos aparte. */
final class Steering {
    private Steering() {}

    /** Ángulo en grados entre -180 y 180. */
    static float wrap(float degrees) {
        float d = degrees % 360;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }

    /** Guiñada de Minecraft que mira hacia (dx, dz): 0 es +Z y crece hacia la derecha. */
    static float yawTo(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Inclinación de Minecraft hacia un punto: positiva es hacia abajo. */
    static float pitchTo(double dy, double horizontal) {
        return (float) -Math.toDegrees(Math.atan2(dy, horizontal));
    }

    static float approach(float from, float to, float step) {
        float diff = wrap(to - from);
        return from + Math.max(-step, Math.min(step, diff));
    }

    static float clamp(double value, double min, double max) {
        return (float) Math.max(min, Math.min(max, value));
    }

    record Keys(boolean forward, boolean back, boolean left, boolean right, boolean brake) {}

    /**
     * Teclas para un vehículo de tierra o una lancha. error es lo que falta girar (positivo a la
     * derecha), turnRate lo que ya gira por tick, speed la velocidad actual y wanted la deseada.
     */
    static Keys drive(float error, float turnRate, double distance, double speed, double wanted, boolean pivots) {
        float e = wrap(error - turnRate * 4); // anticipa la inercia del giro
        boolean right = e > 5, left = e < -5;
        float off = Math.abs(wrap(error));
        if (pivots && off > 40) return new Keys(false, false, left, right, speed > 0.08); // las orugas giran en el sitio
        // Un coche con el destino detrás y cerca retrocede: marcha atrás el volante se invierte.
        if (!pivots && off > 100 && distance < 14) return new Keys(false, true, right, left, false);
        double limit = off > 35 ? Math.min(wanted, 0.2) : wanted;
        return new Keys(speed < limit, false, left, right, speed > limit * 1.5 + 0.05);
    }
}
