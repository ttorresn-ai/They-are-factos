package com.ejemplo.rtscolony.compat;

import com.ejemplo.rtscolony.ai.Voice;
import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioPlayer;
import de.maxhenkel.voicechat.api.audiochannel.EntityAudioChannel;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

/** Puente con Simple Voice Chat. Solo ese mod carga esta clase, así que es opcional. */
@ForgeVoicechatPlugin
public class VoicePlugin implements VoicechatPlugin {
    private static final float DISTANCE = 24;
    private final Map<UUID, AudioPlayer> playing = new ConcurrentHashMap<>(); // por NPC

    @Override
    public String getPluginId() {
        return "rtscolony";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, e -> Voice.start(engine(e.getVoicechat())));
        registration.registerEvent(VoicechatServerStoppedEvent.class, e -> {
            playing.clear();
            Voice.stop();
        });
        registration.registerEvent(MicrophonePacketEvent.class, e -> {
            VoicechatConnection from = e.getSenderConnection();
            if (from != null) Voice.microphone(from.getPlayer().getUuid(), e.getPacket().getOpusEncodedData());
        });
    }

    private Voice.Engine engine(VoicechatServerApi api) {
        return new Voice.Engine() {
            @Override
            public Voice.Decoder decoder() {
                OpusDecoder decoder = api.createDecoder();
                return new Voice.Decoder() {
                    @Override
                    public short[] decode(byte[] opus) {
                        return decoder.decode(opus);
                    }

                    @Override
                    public void close() {
                        decoder.close();
                    }
                };
            }

            @Override
            public void play(LivingEntity npc, short[] audio) {
                EntityAudioChannel channel = api.createEntityAudioChannel(UUID.randomUUID(), api.fromEntity(npc));
                if (channel == null) return;
                channel.setDistance(DISTANCE);
                AudioPlayer player = api.createAudioPlayer(channel, api.createEncoder(), audio);
                AudioPlayer previous = playing.put(npc.getUUID(), player);
                if (previous != null) previous.stopPlaying();
                player.startPlaying();
            }
        };
    }
}
