package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Daño alrededor de un edificio que se destruye. La gasolinera explota más fuerte e incendia. */
final class Derrumbe {
    private static final int FIRE_TRIES = 90;
    /** Los edificios tienen mucha más vida que las criaturas. */
    private static final int BUILDING_FACTOR = 5;

    private Derrumbe() {}

    static void golpe(ServerLevel level, BlockPos from, int side, int height, boolean gas) {
        double x = from.getX() + side / 2.0, z = from.getZ() + side / 2.0;
        double radius = side / 2.0 + (gas ? 16 : 6 + Math.min(6, height / 8));
        int damage = gas ? 30 : 8 + Math.min(12, height / 4);

        AABB area = new AABB(x - radius, from.getY() - 4, z - radius, x + radius, from.getY() + height + 4, z + radius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area)) {
            // Anclas y puntos de ataque no son criaturas: los edificios se dañan abajo.
            if (e instanceof StructureAnchorEntity || e instanceof RuinTargetEntity) continue;
            double d = Math.hypot(e.getX() - x, e.getZ() - z);
            if (d > radius) continue;
            e.hurt(level.damageSources().explosion(null, null), (float) (damage * (1 - 0.7 * d / radius)));
            if (gas) e.igniteForSeconds(8);
        }

        if (gas) {
            BlockPos middle = new BlockPos((int) x, from.getY() + 2, (int) z);
            Blast.explode(level, middle, Blocks.RED_CONCRETE.defaultBlockState());
            Blast.explode(level, middle.above(3), Blocks.IRON_BLOCK.defaultBlockState());
            burn(level, x, from.getY(), z, radius);
        }

        Colony.get(level).splash(level, x, z, radius, damage * BUILDING_FACTOR);
        Ruins.get(level).splash(level, x, z, radius, damage * BUILDING_FACTOR);
    }

    private static void burn(ServerLevel level, double x, int y, double z, double radius) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < FIRE_TRIES; i++) {
            BlockPos column = BlockPos.containing(x + (r.nextDouble() * 2 - 1) * radius, y,
                    z + (r.nextDouble() * 2 - 1) * radius);
            if (!level.isLoaded(column)) continue;
            for (int up = 8; up >= 0; up--) {
                BlockPos p = column.above(up);
                if (level.isEmptyBlock(p) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                    level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                    break;
                }
            }
        }
    }
}
