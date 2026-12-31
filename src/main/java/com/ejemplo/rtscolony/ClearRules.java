package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Qué se puede limpiar: construcciones a cualquier altura; relieve alto y bosque denso no. */
public final class ClearRules {
    private ClearRules() {}

    /** Altura sobre el suelo hasta la que se aplana el terreno natural. */
    public static final int MAX_ELEVATION = 6;
    /** Columnas de tronco por módulo (15x15) a partir de las cuales el bosque es muy denso. */
    public static final int MAX_TRUNKS = 14;
    /** Altura sobre el suelo hasta la que se buscan troncos. */
    private static final int TRUNK_SCAN = 7;

    /** Pasto, flores, hojas, nieve fina y parecidos: no son obstáculos. */
    public static boolean isVegetation(BlockState s) {
        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
                || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.SUGAR_CANE)) {
            return true;
        }
        return !s.isAir() && s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    /** Terreno generado por el mundo. Las casas también usan algunos: ver elevation. */
    private static boolean isTerrain(Level level, BlockPos p, BlockState s) {
        if (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.CALCITE)
                || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.SANDSTONE) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE)
                || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COAL_ORES) || s.is(BlockTags.COPPER_ORES)
                || s.is(BlockTags.GOLD_ORES) || s.is(BlockTags.DIAMOND_ORES) || s.is(BlockTags.REDSTONE_ORES)
                || s.is(BlockTags.LAPIS_ORES) || s.is(BlockTags.EMERALD_ORES)) {
            return true;
        }
        return s.is(BlockTags.TERRACOTTA) && level.getBiome(p).is(BiomeTags.IS_BADLANDS);
    }

    /** Desde el bloque señalado baja hasta el suelo, saltando vegetación (y construcciones si natural). */
    public static BlockPos ground(Level level, BlockPos clicked, boolean natural) {
        BlockPos p = clicked;
        for (int i = 0; i < 32; i++) {
            BlockState s = level.getBlockState(p);
            boolean skip = natural ? !isTerrain(level, p, s) : s.canBeReplaced() || isVegetation(s);
            if (!skip) return p.immutable();
            p = p.below();
        }
        return clicked.immutable();
    }

    /**
     * Altura del relieve natural del módulo. Solo cuenta el terreno macizo: continuo desde el suelo y de al
     * menos 3x3. Así no cuentan los pisos, techos con jardín ni muros de las construcciones.
     */
    private static int elevation(Level level, BlockPos from) {
        int side = BuildingType.CELL;
        int[][] column = new int[side][side];
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                BlockPos.MutableBlockPos p = from.offset(x, 1, z).mutable();
                while (p.getY() < level.getMaxBuildHeight() && isTerrain(level, p, level.getBlockState(p))) {
                    column[x][z]++;
                    p.move(0, 1, 0);
                }
            }
        }
        int peak = 0;
        for (int x = 1; x < side - 1; x++) {
            for (int z = 1; z < side - 1; z++) {
                int solid = column[x][z];
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) solid = Math.min(solid, column[x + dx][z + dz]);
                }
                peak = Math.max(peak, solid);
            }
        }
        return peak;
    }

    /** null si el módulo se puede limpiar; si no, el motivo. */
    public static String refusal(Level level, BlockPos from) {
        int peak = elevation(level, from);
        if (peak > MAX_ELEVATION) {
            return "No se puede limpiar: el relieve sube " + peak + " bloques (máx. " + MAX_ELEVATION + ")";
        }
        int trunks = 0;
        for (int x = 0; x < BuildingType.CELL; x++) {
            for (int z = 0; z < BuildingType.CELL; z++) {
                BlockPos ground = from.offset(x, 0, z);
                for (int y = 1; y <= TRUNK_SCAN; y++) {
                    BlockPos p = ground.above(y);
                    BlockState s = level.getBlockState(p);
                    if ((s.is(BlockTags.LOGS) || s.is(Blocks.MANGROVE_ROOTS))
                            && level.getBlockState(p.below()).is(BlockTags.DIRT)) {
                        trunks++;
                        break;
                    }
                }
            }
        }
        return trunks > MAX_TRUNKS ? "No se puede limpiar: el bosque es muy denso" : null;
    }
}
