package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.RtsColony;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Al crear un mundo, Frontera sale elegido; el jugador puede cambiarlo. */
@EventBusSubscriber(modid = RtsColony.MODID, value = Dist.CLIENT)
public final class DefaultWorld {
    private DefaultWorld() {}

    private static final ResourceKey<WorldPreset> FRONTERA = ResourceKey.create(Registries.WORLD_PRESET,
            ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "frontera"));
    /** Init se repite al redimensionar: solo se preselecciona la primera vez. */
    private static final Set<Screen> DONE = Collections.newSetFromMap(new WeakHashMap<>());

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof CreateWorldScreen screen) || !DONE.add(screen)) return;
        var state = screen.getUiState();
        var current = state.getWorldType().preset();
        if (current == null || !(current.is(WorldPresets.NORMAL) || current.unwrapKey()
                .map(k -> k.location().getNamespace().equals("hordes_overhaul")).orElse(false))) return;
        for (var entry : state.getNormalPresetList()) {
            if (entry.preset() != null && entry.preset().is(FRONTERA)) {
                state.setWorldType(entry);
                return;
            }
        }
    }
}
