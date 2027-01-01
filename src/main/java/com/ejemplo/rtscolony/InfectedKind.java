package com.ejemplo.rtscolony;

/**
 * Tabla pura de variantes de infectado: atributos y peso en el sorteo de {@link Infected}.
 * Sin dependencias de Minecraft para poder probarla con JUnit.
 */
public enum InfectedKind {
    FRESH("Carne fresca", 14, 0.34, 3, 0, 0.9, 65),
    SLOW("Infectado", 20, 0.23, 3, 2, 1.0, 12),
    FAT("Gordo", 70, 0.18, 6, 4, 1.35, 6),
    EXECUTIVE("Ejecutivo", 40, 0.26, 4, 10, 1.05, 5),
    HARPY("Arpía", 24, 0.32, 4, 0, 0.95, 4),
    CORREDOR("Corredor", 10, 0.46, 3, 0, 0.92, 5),
    BRUTO("Bruto", 120, 0.16, 8, 8, 1.5, 3);

    public final String label;
    public final double health, speed, damage, armor, scale;
    public final int weight;

    InfectedKind(String label, double health, double speed, double damage, double armor, double scale, int weight) {
        this.label = label;
        this.health = health;
        this.speed = speed;
        this.damage = damage;
        this.armor = armor;
        this.scale = scale;
        this.weight = weight;
    }

    /** Suma de pesos; debe ser 100. */
    public static int totalWeight() {
        int total = 0;
        for (InfectedKind kind : values()) total += kind.weight;
        return total;
    }

    /** Porcentaje reservado a Carne fresca. */
    public static int freshPercent() {
        return FRESH.weight;
    }

    /** Elige variante para un sorteo uniforme en [0, totalWeight()). */
    public static InfectedKind roll(int roll) {
        int total = totalWeight();
        if (roll < 0 || roll >= total) {
            throw new IllegalArgumentException("Sorteo fuera de rango: " + roll);
        }
        int acc = 0;
        for (InfectedKind kind : values()) {
            acc += kind.weight;
            if (roll < acc) return kind;
        }
        return FRESH;
    }
}
