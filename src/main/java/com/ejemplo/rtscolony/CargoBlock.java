package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Muelle de carga. No tiene entidad de bloque, así que avisa él mismo cuando aparece o desaparece:
 * las tolvas de Create guardan en caché lo que tienen al lado.
 */
public class CargoBlock extends Block {
    public CargoBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        level.invalidateCapabilities(pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        level.invalidateCapabilities(pos);
    }
}
