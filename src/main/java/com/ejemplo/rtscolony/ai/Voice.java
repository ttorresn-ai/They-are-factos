package com.ejemplo.rtscolony.ai;

import com.ejemplo.rtscolony.CivilEntity;
import com.ejemplo.rtscolony.Gesture;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Conversaciones habladas. No usa clases de Simple Voice Chat: compat/VoicePlugin conecta aquí
 * su motor, y si el mod no está, {@link #available()} es falso.
 * El micrófono solo se guarda mientras el jugador tiene abierta una conversación con un NPC.
 */
public final class Voice {
    public interface Decoder {
        short[] decode(byte[] opus);

        void close();
    }

    public interface Engine {
        Decoder decoder();

        /** Reproduce audio mono de 48 kHz desde la posición del NPC. */
        void play(LivingEntity npc, short[] audio);
    }

    private static final long SILENCE_NS = 900_000_000L; // pausa que cierra una frase
    private static final int MIN_SAMPLES = VoiceApi.RATE * 2 / 5, MAX_SAMPLES = VoiceApi.RATE * 15;

    private static final class Session {
        final UUID npc;
        final Decoder decoder;
        private final List<short[]> frames = new ArrayList<>();
        private int samples;
        private long last;
        private boolean closed;

        Session(UUID npc, Decoder decoder) {
            this.npc = npc;
            this.decoder = decoder;
        }

        synchronized void add(byte[] opus) {
            if (closed || samples >= MAX_SAMPLES) return;
            short[] frame = decoder.decode(opus);
            frames.add(frame);
            samples += frame.length;
            last = System.nanoTime();
        }

        /** La frase completa, o null si aún se está hablando o fue demasiado corta. */
        synchronized short[] take() {
            if (samples == 0 || samples < MAX_SAMPLES && System.nanoTime() - last < SILENCE_NS) return null;
            short[] all = new short[samples];
            int at = 0;
            for (short[] f : frames) {
                System.arraycopy(f, 0, all, at, f.length);
                at += f.length;
            }
            frames.clear();
            samples = 0;
            return all.length < MIN_SAMPLES ? null : all;
        }

        synchronized void close() {
            closed = true;
            decoder.close();
        }
    }

    private static volatile Engine engine;
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>(); // por jugador

    private Voice() {}

    public static void start(Engine e) {
        engine = e;
    }

    public static void stop() {
        SESSIONS.values().forEach(Session::close);
        SESSIONS.clear();
        engine = null;
    }

    public static boolean available() {
        return engine != null;
    }

    /** Llamado desde el hilo de voz. */
    public static void microphone(UUID player, byte[] opus) {
        Session s = SESSIONS.get(player);
        if (s != null && opus != null && opus.length > 0) s.add(opus);
    }

    static void play(LivingEntity npc, short[] audio) {
        Engine e = engine;
        if (e != null && npc.isAlive()) e.play(npc, audio);
    }

    /** Empieza o termina la conversación con el NPC apuntado (-1: solo termina). */
    static void toggle(ServerPlayer player, int entityId) {
        LivingEntity npc = entityId < 0 ? null : AiService.npc(player, entityId);
        Session old = SESSIONS.remove(player.getUUID());
        if (old != null) old.close();
        if (npc == null || old != null && old.npc.equals(npc.getUUID())) {
            tell(player, old != null ? "Fin de la conversación" : "Mira de cerca a un NPC y vuelve a pulsar");
            return;
        }
        Engine e = engine;
        if (e == null) {
            tell(player, "Para hablar instala Simple Voice Chat (con J puedes escribir)");
            return;
        }
        if (!AiService.canTalk(npc)) {
            tell(player, "Ese NPC no tiene personalidad: dásela con J");
            return;
        }
        SESSIONS.put(player.getUUID(), new Session(npc.getUUID(), e.decoder()));
        if (npc instanceof CivilEntity civil) civil.gesture(Gesture.SALUDAR, 30);
        tell(player, "Escuchando: habla a " + npc.getName().getString() + " (misma tecla para terminar)");
    }

    public static void tick(MinecraftServer server) {
        for (var entry : SESSIONS.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Session s = entry.getValue();
            var found = player == null ? null : player.serverLevel().getEntity(s.npc);
            if (!(found instanceof LivingEntity npc) || !npc.isAlive() || !player.isAlive()
                    || npc.distanceTo(player) > 10) {
                s.close();
                SESSIONS.remove(entry.getKey());
                if (player != null) tell(player, "Fin de la conversación");
                continue;
            }
            if (npc instanceof CivilEntity civil) civil.listen(player, 40);
            short[] phrase = s.take();
            if (phrase != null) AiService.heard(player, npc, phrase);
        }
    }

    private static void tell(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }
}
