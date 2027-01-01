package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cola de audio con prioridad para voces de tropas y avisos épicos. Lógica pura sin Minecraft:
 * decide qué se reproduce, qué aviso viejo se cancela y qué se descarta por enfriamiento.
 *
 * Reglas: máximo {@link #MAX_VOCES} voces a la vez y como mucho {@link #MAX_EPICAS} épica;
 * enfriamiento por unidad, por tipo de evento y por frase/aviso concreto; una voz nueva solo
 * cancela otra de menor prioridad (nunca al revés). Horda y derrota van por delante del resto.
 */
public final class AudioQueue {
    public enum Categoria { EPICA, TROPA }

    /** Voces simultáneas como máximo (una épica y una de tropa, o dos tropas si no hay épica). */
    public static final int MAX_VOCES = 2;
    /** Nunca dos avisos épicos a la vez. */
    public static final int MAX_EPICAS = 1;
    /** La misma unidad no vuelve a hablar antes de este tiempo. */
    public static final long UNIDAD_COOLDOWN_MS = 1200;
    /** El mismo tipo de evento no se repite antes de este tiempo. */
    public static final long EVENTO_COOLDOWN_MS = 2500;
    /** La misma frase o aviso concreto no se repite antes de este tiempo. */
    public static final long CLAVE_COOLDOWN_MS = 6000;

    /** Petición de reproducción: clave única, sonido (ruta sin namespace), unidad, evento, prioridad y duración. */
    public record Pedido(String clave, String sonido, String unidad, String evento,
                         Categoria categoria, int prioridad, long duracionMs) {
        public Pedido {
            if (clave == null || clave.isBlank()) throw new IllegalArgumentException("clave vacía");
            if (categoria == null) throw new IllegalArgumentException("categoría nula");
            if (sonido == null) throw new IllegalArgumentException("sonido nulo");
            if (duracionMs < 1) duracionMs = 1;
        }

        /** Aviso épico off-line; el sonido es el evento de VozEpica y la duración su subtítulo. */
        public static Pedido epica(VozEpica.Aviso aviso) {
            return new Pedido("epica:" + aviso.name(), aviso.evento(), null, "epica:" + aviso.name(),
                    Categoria.EPICA, AudioQueue.prioridad(aviso), Math.max(3000, aviso.millis() + 400));
        }

        /** Voz de una tropa; el evento es el entero de UnitVoice (0..7) para el enfriamiento por evento. */
        public static Pedido tropa(String clave, String sonido, String unidad, int evento, long duracionMs) {
            String ev = "tropa:" + evento;
            return new Pedido(clave, sonido, unidad, ev, Categoria.TROPA,
                    AudioQueue.prioridadTropa(evento), duracionMs);
        }
    }

    /** Voz que está sonando (o debería sonar) entre {@code inicio} y {@code fin}. */
    public record Activo(Pedido pedido, long inicio, long fin) {
        public boolean terminado(long now) {
            return fin <= now;
        }
    }

    /** Resultado de encolar: si se acepta, qué voces viejas cancelar y qué queda activo. */
    public record Decision(boolean aceptado, Pedido pedido, List<Activo> cancelados, List<Activo> activos) {
        public Decision {
            cancelados = List.copyOf(cancelados);
            activos = List.copyOf(activos);
        }
    }

    private final List<Activo> activos = new ArrayList<>();
    private final Map<String, Long> ultimoUnidad = new HashMap<>();
    private final Map<String, Long> ultimoEvento = new HashMap<>();
    private final Map<String, Long> ultimaClave = new HashMap<>();

    /** Prioridad de cada aviso épico: derrota y horda por delante del resto. */
    public static int prioridad(VozEpica.Aviso aviso) {
        return switch (aviso) {
            case DERROTA -> 100;
            case HORDA_2 -> 95;
            case HORDA_1 -> 90;
            case VICTORIA -> 75;
            case HORDA_CONTENIDA -> 65;
            case NIDO -> 55;
            case INVESTIGACION -> 50;
            case PRIMERA_NOCHE -> 40;
        };
    }

    /** Prioridad de las voces de tropa; los enteros coinciden con UnitVoice.READY..DEATH. */
    public static int prioridadTropa(int evento) {
        return switch (evento) {
            case 5 -> 35; // PISSED (harto)
            case 0 -> 30; // READY (listo)
            case 7 -> 28; // DEATH (baja)
            case 3 -> 25; // ATTACK
            case 6 -> 22; // RETREAT (retirada)
            case 2 -> 20; // MOVE
            case 1, 4 -> 15; // SELECT, HOLD
            default -> 10;
        };
    }

    /**
     * Intenta reproducir una voz en el instante {@code now} (milisegundos). Si no hay hueco ni
     * prioridad suficiente devuelve {@code aceptado=false} sin tocar enfriamientos ni voces activas.
     */
    public Decision encolar(Pedido p, long now) {
        if (p == null) throw new IllegalArgumentException("pedido nulo");
        expirar(now);
        purgar(ultimoUnidad, now, UNIDAD_COOLDOWN_MS);
        purgar(ultimoEvento, now, EVENTO_COOLDOWN_MS);
        purgar(ultimaClave, now, CLAVE_COOLDOWN_MS);

        if (p.unidad() != null) {
            for (Activo a : activos) {
                if (p.unidad().equals(a.pedido().unidad())) return rechazado(p);
            }
            Long t = ultimoUnidad.get(p.unidad());
            if (t != null && now - t < UNIDAD_COOLDOWN_MS) return rechazado(p);
        }
        if (p.evento() != null) {
            Long t = ultimoEvento.get(p.evento());
            if (t != null && now - t < EVENTO_COOLDOWN_MS) return rechazado(p);
        }
        Long tc = ultimaClave.get(p.clave());
        if (tc != null && now - tc < CLAVE_COOLDOWN_MS) return rechazado(p);

        List<Activo> nuevos = new ArrayList<>(activos);
        List<Activo> cancelados = new ArrayList<>();

        if (p.categoria() == Categoria.EPICA) {
            Activo epica = null;
            for (Activo a : nuevos) {
                if (a.pedido().categoria() == Categoria.EPICA) {
                    epica = a;
                    break;
                }
            }
            if (epica != null) {
                if (p.prioridad() <= epica.pedido().prioridad()) return rechazado(p);
                nuevos.remove(epica);
                cancelados.add(epica);
            }
        }

        // Si no hay hueco, solo una voz de mayor prioridad puede desalojar a la más floja.
        // Una tropa nunca cancela una épica; una épica sí puede desalojar una tropa si va por delante.
        while (nuevos.size() >= MAX_VOCES) {
            Activo peor = null;
            for (Activo a : nuevos) {
                if (p.categoria() == Categoria.TROPA && a.pedido().categoria() == Categoria.EPICA) continue;
                if (peor == null || a.pedido().prioridad() < peor.pedido().prioridad()
                        || (a.pedido().prioridad() == peor.pedido().prioridad() && a.inicio() < peor.inicio())) {
                    peor = a;
                }
            }
            if (peor == null || p.prioridad() <= peor.pedido().prioridad()) return rechazado(p);
            nuevos.remove(peor);
            cancelados.add(peor);
        }

        int epic = 0;
        for (Activo a : nuevos) if (a.pedido().categoria() == Categoria.EPICA) epic++;
        if (p.categoria() == Categoria.EPICA) epic++;
        if (epic > MAX_EPICAS) return rechazado(p);

        activos.clear();
        activos.addAll(nuevos);
        activos.add(new Activo(p, now, now + p.duracionMs()));
        if (p.unidad() != null) ultimoUnidad.put(p.unidad(), now);
        if (p.evento() != null) ultimoEvento.put(p.evento(), now);
        ultimaClave.put(p.clave(), now);
        return new Decision(true, p, cancelados, activos);
    }

    /** Quita de la lista activa las voces cuyo audio ya terminó. */
    public void expirar(long now) {
        activos.removeIf(a -> a.terminado(now));
    }

    public List<Activo> activos() {
        return List.copyOf(activos);
    }

    public int cantidadActiva() {
        return activos.size();
    }

    public void limpiar() {
        activos.clear();
        ultimoUnidad.clear();
        ultimoEvento.clear();
        ultimaClave.clear();
    }

    private Decision rechazado(Pedido p) {
        return new Decision(false, p, List.of(), activos);
    }

    private static void purgar(Map<String, Long> mapa, long now, long vida) {
        if (mapa.isEmpty()) return;
        mapa.entrySet().removeIf(e -> now - e.getValue() >= vida);
    }
}
