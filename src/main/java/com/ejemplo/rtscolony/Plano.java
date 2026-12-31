package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.worldgen.FronteraField;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** Mapa en 2D: cualquier casilla cuya altura no sea la del suelo está bloqueada. */
final class Plano {
    private Plano() {}

    static boolean blocked(ServerLevel level, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) return false; // sin cargar: decide FronteraPaths
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) != FronteraField.GROUND;
    }
}
