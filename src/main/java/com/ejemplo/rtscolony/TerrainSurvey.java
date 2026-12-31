package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.Economy.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Cuenta árboles, menas, roca, agua y tierra fértil de un módulo. Sirve en servidor y cliente. */
public final class TerrainSurvey {
    private TerrainSurvey() {}

    private static final int DEPTH = 6; // los afloramientos de Hordes Overhaul están en la superficie

    /** null si el módulo no está cargado (se conserva el último conteo). */
    public static int[] scan(Level level, BlockPos corner) {
        int side = BuildingType.CELL;
        if (!level.hasChunkAt(corner) || !level.hasChunkAt(corner.offset(side - 1, 0, side - 1))
                || !level.hasChunkAt(corner.offset(side - 1, 0, 0)) || !level.hasChunkAt(corner.offset(0, 0, side - 1))) {
            return null;
        }
        int[] count = new int[Terrain.values().length];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = corner.getX(); x < corner.getX() + side; x++) {
            for (int z = corner.getZ(); z < corner.getZ() + side; z++) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                // Atraviesa la copa hasta el primer tronco o el suelo.
                for (int i = 0; i < 24; i++) {
                    BlockState above = level.getBlockState(p.set(x, top, z));
                    if (!above.isAir() && !above.is(BlockTags.LEAVES)) break;
                    top--;
                }
                Terrain found = null;
                for (int y = top; y > top - DEPTH && found == null; y--) {
                    BlockState state = level.getBlockState(p.set(x, y, z));
                    found = classify(state);
                    // La tierra solo cuenta si es la superficie; bajo un árbol o roca no.
                    if (found == Terrain.FERTILE && y != top) found = null;
                }
                if (found != null) count[found.ordinal()]++;
            }
        }
        return count;
    }

    public static Terrain classify(BlockState s) {
        if (s.is(BlockTags.LOGS)) return Terrain.TREE;
        if (s.is(BlockTags.IRON_ORES)) return Terrain.IRON;
        if (s.is(BlockTags.COAL_ORES)) return Terrain.COAL;
        if (s.is(BlockTags.COPPER_ORES)) return Terrain.COPPER;
        if (s.is(BlockTags.GOLD_ORES)) return Terrain.GOLD;
        if (s.is(BlockTags.DIAMOND_ORES)) return Terrain.DIAMOND;
        if (s.is(Blocks.WATER)) return Terrain.WATER;
        if (s.is(Blocks.STONE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.ANDESITE)
                || s.is(Blocks.DIORITE) || s.is(Blocks.GRANITE)) return Terrain.ROCK;
        if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT)) return Terrain.FERTILE;
        return null;
    }
}
