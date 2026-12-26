package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** Se publica en NeoForge.EVENT_BUS cuando cae la defensa de un edificio. */
public class StructureInfectedEvent extends Event {
    public final ServerLevel level;
    public final BlockPos corner;
    public final BuildingType type;

    StructureInfectedEvent(ServerLevel level, BlockPos corner, BuildingType type) {
        this.level = level;
        this.corner = corner;
        this.type = type;
    }
}
