package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Explosiones de adorno (no dañan nada alrededor) y retirada de bloques al demoler. */
final class Blast {
    private Blast() {}

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Bloques que pone el jugador para cargar trenes: ninguna plantilla usa bloques de Create. */
    static boolean isPlayerGear(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("create") || state.is(RtsColony.CARGO.get());
    }

    /** Quita un bloque. Los contenedores con cosas y el equipo del jugador sueltan su objeto. */
    static void remove(ServerLevel level, BlockPos p) {
        BlockState state = level.getBlockState(p);
        if (state.isAir()) return;
        boolean full = level.getBlockEntity(p) instanceof Container box && !box.isEmpty();
        // La vía la coloca el mod gratis: no se devuelve como objeto.
        boolean track = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("create:track");
        // El surtidor lo pone el edificio: suelta lo guardado dentro, pero no el bloque (evita duplicarlo).
        if (com.ejemplo.rtscolony.sbw.SwBridge.isChargingStation(state)) full = false;
        if (full || isPlayerGear(state) && !track) level.destroyBlock(p, true);
        else level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
    }

    /** Estallido en un punto, con escombros del material indicado. */
    static void explode(ServerLevel level, BlockPos p, BlockState debris) {
        double x = p.getX() + 0.5, y = p.getY() + 0.5, z = p.getZ() + 0.5;
        particles(level, ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1, 0, 0);
        particles(level, ParticleTypes.FLAME, x, y, z, 30, 1.5, 0.12);
        particles(level, ParticleTypes.LARGE_SMOKE, x, y, z, 40, 2.0, 0.05);
        if (!debris.isAir()) {
            particles(level, new BlockParticleOption(ParticleTypes.BLOCK, debris), x, y, z, 120, 2.0, 0.3);
        }
        level.playSound(null, p, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS,
                6.0F, 0.7F + level.getRandom().nextFloat() * 0.3F);
    }

    /** Columnas de humo que quedan sobre los escombros. */
    static void smoke(ServerLevel level, BlockPos from, int side) {
        double half = side / 2.0;
        particles(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, from.getX() + half, from.getY() + 1.5,
                from.getZ() + half, side * 3, side / 4.0, 0.02);
    }

    /** Forzadas: la cámara RTS está lejos y sin esto no se verían. */
    private static void particles(ServerLevel level, ParticleOptions type, double x, double y, double z,
                                  int count, double spread, double speed) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, type, true, x, y, z, count, spread, spread, spread, speed);
        }
    }
}
