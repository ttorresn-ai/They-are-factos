package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.RtsColony;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Sonido al seleccionar un edificio. Solo cliente; se oye igual a cualquier distancia de la cámara. */
final class SelectionSounds {
    private static SoundInstance playing;

    private SelectionSounds() {}

    static void play(BuildingType type) {
        String name = type.isDesign() ? "design" : type.template == null ? "default" : type.name().toLowerCase(Locale.ROOT);
        var event = SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "select." + name));
        var sounds = Minecraft.getInstance().getSoundManager();
        if (playing != null) sounds.stop(playing); // que no se amontonen al hacer muchos clics
        playing = SimpleSoundInstance.forUI(event, 1.0F, 0.8F);
        sounds.play(playing);
    }
}
