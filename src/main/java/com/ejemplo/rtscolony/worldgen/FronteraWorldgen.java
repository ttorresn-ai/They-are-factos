package com.ejemplo.rtscolony.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registros del tipo de mundo "Frontera" (datos en data/rtscolony/worldgen). */
public final class FronteraWorldgen {
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITIES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, "rtscolony");
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, "rtscolony");

    private FronteraWorldgen() {}

    public static void register(IEventBus modBus) {
        DENSITIES.register("frontera", () -> FronteraDensity.MAP_CODEC);
        FEATURES.register("frontera_decor", FronteraDecor::new);
        DENSITIES.register(modBus);
        FEATURES.register(modBus);
    }
}
