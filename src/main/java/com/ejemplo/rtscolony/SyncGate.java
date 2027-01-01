package com.ejemplo.rtscolony;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Lógica pura (sin Minecraft) para no reenviar estados de red que no cambiaron.
 * Se usa para caché por tick, marcar sucio y enviar solo cambios sin tocar el protocolo.
 */
public final class SyncGate<T> {
    private T last;
    private boolean hasLast;

    /** true la primera vez, cuando el valor cambia o después de invalidate(). */
    public boolean shouldSend(T value) {
        if (hasLast && Objects.equals(last, value)) return false;
        last = value;
        hasLast = true;
        return true;
    }

    /** Fuerza el próximo envío (por ejemplo, al entrar o salir un jugador). */
    public void invalidate() {
        hasLast = false;
        last = null;
    }

    public boolean hasValue() {
        return hasLast;
    }

    /** Detecta altas y bajas de jugadores comparando solo identificadores. */
    public static final class Audience {
        private final Set<UUID> known = new HashSet<>();

        /** true si cambió el conjunto de jugadores conectados. */
        public boolean update(Collection<UUID> online) {
            if (online.size() == known.size()) {
                boolean same = true;
                for (UUID id : online) {
                    if (!known.contains(id)) {
                        same = false;
                        break;
                    }
                }
                if (same) return false;
            }
            known.clear();
            known.addAll(online);
            return true;
        }

        public void clear() {
            known.clear();
        }

        public int size() {
            return known.size();
        }
    }

    /** Último estado enviado a cada jugador (para listas como las tropas). */
    public static final class PerPlayer<T> {
        private final Map<UUID, T> sent = new HashMap<>();

        public boolean shouldSend(UUID player, T value) {
            if (sent.containsKey(player) && Objects.equals(sent.get(player), value)) return false;
            sent.put(player, value);
            return true;
        }

        /** Olvida a un jugador: el próximo estado se le envía aunque no haya cambiado. */
        public void forget(UUID player) {
            sent.remove(player);
        }

        /** Olvida a los jugadores que ya no están para que al volver reciban el estado. */
        public void retain(Collection<UUID> online) {
            sent.keySet().retainAll(online);
        }

        public int size() {
            return sent.size();
        }

        public void clear() {
            sent.clear();
        }
    }

    /** Igualdad profunda para listas de celdas [x, z] o [x, z, altura]. */
    public static boolean sameCells(List<int[]> a, List<int[]> b) {
        if (a == b) return true;
        if (a == null || b == null || a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!Arrays.equals(a.get(i), b.get(i))) return false;
        }
        return true;
    }

    public static int cellsHash(List<int[]> list) {
        if (list == null) return 0;
        int hash = 1;
        for (int[] cell : list) hash = 31 * hash + Arrays.hashCode(cell);
        return hash;
    }
}
