package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.RtsColony;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * Con la ciudad fundada, sustituye la música del juego por los temas del imperio, en orden
 * aleatorio. Suena por el canal "Música", así que se ajusta con ese control de volumen.
 */
final class EmpireMusic {
    private static final int TRACKS = 4;
    private static final Music[] MUSIC = new Music[TRACKS];
    private static final Shuffle SHUFFLE = new Shuffle(TRACKS);
    private static int current = -1;
    private static boolean playing;

    static {
        for (int i = 0; i < TRACKS; i++) {
            var id = ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "music.imperio" + i);
            // Entre 5 y 15 segundos de silencio entre temas.
            MUSIC[i] = new Music(Holder.direct(SoundEvent.createVariableRangeEvent(id)), 100, 300, true);
        }
    }

    private EmpireMusic() {}

    static void select(SelectMusicEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD || !Network.latest.founded()) {
            playing = false;
            return;
        }
        if (current < 0) current = SHUFFLE.next();
        var now = event.getPlayingMusic();
        boolean ours = now != null
                && now.getLocation().equals(MUSIC[current].getEvent().value().getLocation());
        if (playing && now == null) current = SHUFFLE.next(); // terminó: toca otro
        playing = ours;
        event.setMusic(MUSIC[current]);
    }
}
