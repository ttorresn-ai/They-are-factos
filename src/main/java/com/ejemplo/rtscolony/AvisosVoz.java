package com.ejemplo.rtscolony;

import net.minecraft.server.level.ServerLevel;

/** Difunde al cliente las voces épicas off-line; no hay llamadas a ElevenLabs en tiempo de juego. */
public final class AvisosVoz {
    /** Reglas puras de enfriamiento, testeables sin servidor. */
    public static final class Reglas {
        public static final long HORDA_COOLDOWN = 1200; // 60 s entre avisos de horda
        public static final long EVENTO_COOLDOWN = 100; // 5 s para no repetir victoria/derrota en el mismo golpe
        private long lastHorda = Long.MIN_VALUE / 4;
        private VozEpica.Aviso lastHordaTipo;
        private long lastEvento = Long.MIN_VALUE / 4;

        /** Acepta el aviso de horda y actualiza el estado; una escalada HORDA_1 -> HORDA_2 no espera el minuto. */
        public boolean permiteHorda(VozEpica.Aviso aviso, long now) {
            if (aviso != VozEpica.Aviso.HORDA_1 && aviso != VozEpica.Aviso.HORDA_2) return false;
            boolean escalada = aviso == VozEpica.Aviso.HORDA_2 && lastHordaTipo == VozEpica.Aviso.HORDA_1;
            if (!escalada && now - lastHorda < HORDA_COOLDOWN) return false;
            lastHorda = now;
            lastHordaTipo = aviso;
            return true;
        }

        /** Acepta victoria o derrota si no hubo otro evento en los últimos 5 s. */
        public boolean permiteEvento(VozEpica.Aviso aviso, long now) {
            if (aviso != VozEpica.Aviso.VICTORIA && aviso != VozEpica.Aviso.DERROTA) return false;
            if (now - lastEvento < EVENTO_COOLDOWN) return false;
            lastEvento = now;
            return true;
        }
    }

    private static final Reglas REGLAS = new Reglas();

    private AvisosVoz() {}

    /** Aviso de horda; como mucho uno por minuto para que no se pisen Radar, Nidos y Ruido. */
    public static void horda(ServerLevel level, VozEpica.Aviso aviso) {
        if (!REGLAS.permiteHorda(aviso, level.getGameTime())) return;
        enviar(aviso);
    }

    public static void victoria(ServerLevel level) {
        evento(level, VozEpica.Aviso.VICTORIA);
    }

    public static void derrota(ServerLevel level) {
        evento(level, VozEpica.Aviso.DERROTA);
    }

    private static void evento(ServerLevel level, VozEpica.Aviso aviso) {
        if (!REGLAS.permiteEvento(aviso, level.getGameTime())) return;
        enviar(aviso);
    }

    private static void enviar(VozEpica.Aviso aviso) {
        net.neoforged.neoforge.network.PacketDistributor.sendToAllPlayers(new Network.AvisoVoz(aviso.ordinal()));
    }
}
