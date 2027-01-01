package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Catálogo puro de los 12 hitos de colonia y su progreso. Java puro, sin Minecraft, para poder probarlo.
 * Cada hito se desbloquea una sola vez y entrega una recompensa pequeña y acotada; la persistencia se
 * guarda como máscara de bits en {@link Colony} (las partidas anteriores empiezan en 0).
 */
public final class Hitos {
    private Hitos() {}

    public static final int TROOPS_FIRST = 10;
    public static final int TROOPS_SECOND = 25;
    public static final int DAYS_FOR_SURVIVAL = 20;
    /** Tope blando de recompensa por hito, en unidades totales de recursos (prueba de acotado). */
    public static final int MAX_REWARD_PER_MILESTONE = 300;

    public enum Hito {
        FIRST_HOUSE("Primera casa", "Levanta tu primera Casa terminada.",
                makeReward(40, 20, 0, 0, 0, 0, 0, 0)),
        FIRST_LABORATORY("Primer laboratorio", "Pon en servicio un Laboratorio.",
                makeReward(60, 30, 0, 0, 0, 0, 0, 0)),
        FIRST_RESEARCH("Primera investigación", "Completa tu primera investigación.",
                makeReward(40, 0, 0, 50, 0, 0, 0, 0)),
        FIRST_HORDE_CONTAINED("Horda contenida", "Contén y extermina una horda que marche contra la colonia.",
                makeReward(0, 0, 60, 80, 0, 0, 0, 0)),
        TROOPS_10("Diez tropas", "Ten 10 tropas vivas en el censo.",
                makeReward(0, 0, 100, 40, 0, 0, 0, 0)),
        TROOPS_25("Veinticinco tropas", "Ten 25 tropas vivas en el censo.",
                makeReward(0, 0, 180, 80, 0, 0, 0, 0)),
        FIRST_VEHICLE("Primer vehículo", "Fabrica tu primer vehículo o pon en marcha un tren.",
                makeReward(0, 0, 0, 60, 40, 0, 0, 0)),
        FIRST_NEST_DESTROYED("Primer nido destruido", "Destruye un nido de infectados.",
                makeReward(100, 50, 50, 0, 0, 0, 0, 0)),
        BANK_BUILT("Banco construido", "Construye un Banco terminado.",
                makeReward(0, 0, 0, 100, 0, 0, 0, 0)),
        WALL_COMPLETED("Muralla terminada", "Termina un tramo de muralla.",
                makeReward(40, 80, 0, 0, 0, 0, 0, 0)),
        FIRST_HEAVY_MACHINE("Primera máquina pesada", "Pon en servicio tu primera máquina pesada de guerra.",
                makeReward(0, 0, 0, 80, 80, 80, 0, 0)),
        DAYS_20("Veinte días en pie", "Sobrevive 20 días al frente de la colonia.",
                makeReward(0, 0, 100, 150, 0, 0, 0, 0));

        public final String label;
        public final String description;
        private final int[] reward;

        Hito(String label, String description, int[] reward) {
            this.label = label;
            this.description = description;
            this.reward = reward;
        }

        /** Recompensa en el orden de Economy.Resource (madera, piedra, comida, oro, hierro, carbón, cobre, diamante). */
        public int[] reward() {
            return reward.clone();
        }
    }

    private static int[] makeReward(int wood, int stone, int food, int gold, int iron, int coal, int copper, int diamond) {
        return new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
    }

    /** Instantánea de la colonia para evaluar los hitos automáticos. Las marcas de evento las activa Colony/Nests. */
    public record Snapshot(int houses, int laboratories, boolean researchDone, boolean hordeContained, int troops,
                           boolean vehicle, int nestsDestroyed, boolean bank, boolean wall, boolean heavyMachine,
                           int daysSurvived) {}

    public static long bit(Hito h) {
        return 1L << h.ordinal();
    }

    public static boolean unlocked(long mask, Hito h) {
        return (mask & bit(h)) != 0;
    }

    /** Máscara con todos los bits válidos del catálogo. */
    public static long allMask() {
        long mask = 0;
        for (Hito h : Hito.values()) mask |= bit(h);
        return mask;
    }

    /** Descarta bits desconocidos (partidas de versiones futuras o datos corruptos). */
    public static long clean(long mask) {
        return mask & allMask();
    }

    public static int count(long mask) {
        return Long.bitCount(clean(mask));
    }

    public static List<Hito> missing(long mask) {
        List<Hito> out = new ArrayList<>();
        for (Hito h : Hito.values()) {
            if (!unlocked(mask, h)) out.add(h);
        }
        return out;
    }

    /** Hitos cuyo requisito ya se cumple en esta instantánea (incluidos los ya desbloqueados antes). */
    public static List<Hito> cumplidos(Snapshot s) {
        List<Hito> out = new ArrayList<>();
        for (Hito h : Hito.values()) {
            if (cumple(h, s)) out.add(h);
        }
        return out;
    }

    public static boolean cumple(Hito h, Snapshot s) {
        return switch (h) {
            case FIRST_HOUSE -> s.houses() >= 1;
            case FIRST_LABORATORY -> s.laboratories() >= 1;
            case FIRST_RESEARCH -> s.researchDone();
            case FIRST_HORDE_CONTAINED -> s.hordeContained();
            case TROOPS_10 -> s.troops() >= TROOPS_FIRST;
            case TROOPS_25 -> s.troops() >= TROOPS_SECOND;
            case FIRST_VEHICLE -> s.vehicle();
            case FIRST_NEST_DESTROYED -> s.nestsDestroyed() >= 1;
            case BANK_BUILT -> s.bank();
            case WALL_COMPLETED -> s.wall();
            case FIRST_HEAVY_MACHINE -> s.heavyMachine();
            case DAYS_20 -> s.daysSurvived() >= DAYS_FOR_SURVIVAL;
        };
    }

    /** Edificios que cuentan como máquina pesada para el hito correspondiente. */
    public static boolean esMaquinaPesada(BuildingType type) {
        if (type == null) return false;
        return switch (type) {
            case WAR_LAB, TANK_FACTORY, ARTILLERY_PARK, AIRPORT, AIRSHIP_DOCK, MISSILE_SILO, TESLA_SPIRE,
                    TITAN_FORGE, TESLA_LAB -> true;
            default -> false;
        };
    }

    /** Texto del anuncio en chat, en español. */
    public static String announce(Hito h) {
        return "¡Hito desbloqueado! " + h.label + ": " + h.description + " Recompensa: " + rewardText(h) + ".";
    }

    public static String rewardText(Hito h) {
        int[] r = h.reward;
        List<String> parts = new ArrayList<>();
        Economy.Resource[] resources = Economy.Resource.values();
        for (int i = 0; i < r.length && i < resources.length; i++) {
            if (r[i] <= 0) continue;
            parts.add("+" + r[i] + " " + resources[i].label.toLowerCase(Locale.ROOT));
        }
        return parts.isEmpty() ? "ninguna" : String.join(", ", parts);
    }

    /**
     * Progreso persistente: máscara de bits de los hitos ya desbloqueados. El desbloqueo es idempotente
     * y la recompensa solo se entrega la primera vez.
     */
    public static final class Progreso {
        private long mask;

        public Progreso() {}

        public Progreso(long saved) {
            load(saved);
        }

        public long mask() {
            return mask;
        }

        public boolean has(Hito h) {
            return unlocked(mask, h);
        }

        /** Marca el hito sin tocar recursos; devuelve true solo si era nuevo. */
        public boolean unlock(Hito h) {
            if (h == null || has(h)) return false;
            mask |= bit(h);
            return true;
        }

        /** Marca el hito y suma su recompensa la primera vez; el oro no tiene tope de almacén. */
        public boolean unlock(Hito h, int[] stock, int cap) {
            if (stock == null || stock.length < Economy.Resource.values().length) return false;
            if (!unlock(h)) return false;
            addReward(h, stock, cap);
            return true;
        }

        public void load(long saved) {
            mask = clean(saved);
        }

        public long save() {
            return clean(mask);
        }
    }

    private static void addReward(Hito h, int[] stock, int cap) {
        int[] r = h.reward;
        Economy.Resource[] resources = Economy.Resource.values();
        for (int i = 0; i < r.length && i < stock.length && i < resources.length; i++) {
            int n = r[i];
            if (n <= 0) continue;
            if (resources[i] != Economy.Resource.GOLD) {
                n = Math.max(0, Math.min(n, Math.max(0, cap - stock[i])));
            }
            stock[i] += n;
        }
    }
}
