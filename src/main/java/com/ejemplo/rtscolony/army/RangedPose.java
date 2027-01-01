package com.ejemplo.rtscolony.army;

/** Tiempos del disparo. t = ticks desde el último tiro (negativo o grande: aún no ha disparado). Java puro. */
final class RangedPose {
    private RangedPose() {}

    private static float smooth(float p) {
        p = Math.max(0, Math.min(1, p));
        return p * p * (3 - 2 * p);
    }

    /** Retroceso: sube de golpe (1,5 ticks) y vuelve despacio. 0 → 1 → 0. */
    static float recoil(float t, float length) {
        if (t < 0 || t >= length) return 0;
        if (t < 1.5F) return t / 1.5F;
        float rest = 1 - (t - 1.5F) / (length - 1.5F);
        return rest * rest;
    }

    /** Cuerda del arco: 1 = tensa. Aguanta tras soltar, vuelve a la cuerda y tensa para el siguiente tiro. */
    static float draw(float t, int cooldown) {
        if (t < 0 || t >= cooldown) return 1;
        float hold = Math.min(4, cooldown * 0.25F);
        if (t < hold) return 1;
        if (t < hold * 2) return 1 - smooth((t - hold) / hold);
        return smooth((t - hold * 2) / Math.max(1, cooldown * 0.9F - hold * 2));
    }

    /** Recarga de la ballesta: bajarla (1) y volver a apuntar (0) antes del siguiente tiro. */
    static float reload(float t, int cooldown) {
        float p = t / cooldown;
        if (p <= 0.15F || p >= 0.85F) return 0;
        return smooth((p - 0.15F) / 0.2F) * smooth((0.85F - p) / 0.2F);
    }

    /** Fuerza del retroceso de cada arma, en radianes. */
    static float kick(String kind) {
        return switch (kind) {
            case "SNIPER", "CAZADOR" -> 0.6F;
            case "GRENADIER" -> 0.5F;
            case "SHOTGUN" -> 0.45F;
            case "MARSHAL" -> 0.35F;
            case "RIFLE" -> 0.16F;
            case "ASSAULT" -> 0.13F;
            default -> 0.1F; // ametralladora: apoyada, tiembla poco
        };
    }
}
