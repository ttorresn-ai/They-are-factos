package com.ejemplo.rtscolony.army;

import com.ejemplo.rtscolony.InfestedTargetEntity;
import com.ejemplo.rtscolony.RuinTargetEntity;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.joml.Vector3f;

/** Salpicaduras cuando una tropa hiere o es herida. Las máquinas sueltan chispas. Solo visual. */
public final class Blood {
    private static final DustParticleOptions DROP = new DustParticleOptions(new Vector3f(0.45F, 0, 0), 1.0F);

    private Blood() {}

    public static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (event.getNewDamage() <= 0 || !(victim.level() instanceof ServerLevel level)) return;
        if (!(victim instanceof SoldierEntity) && !(event.getSource().getEntity() instanceof SoldierEntity)) return;
        if (victim instanceof RuinTargetEntity || victim instanceof InfestedTargetEntity) return; // son edificios

        double x = victim.getX(), y = victim.getY(0.65), z = victim.getZ();
        int amount = Math.min(30, 6 + (int) event.getNewDamage()); // más daño, más salpicadura
        if (victim instanceof SoldierEntity s && s.kind().isMachine() && !s.isArmoredPerson()) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, amount, 0.25, 0.25, 0.25, 0.3);
            level.sendParticles(ParticleTypes.SMOKE, x, y, z, 4, 0.2, 0.2, 0.2, 0.02);
            return;
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                x, y, z, amount, 0.15, 0.2, 0.15, 0.08);
        level.sendParticles(DROP, x, y, z, amount / 2, 0.25, 0.3, 0.25, 0);
    }

    /** Goteo de las tropas malheridas. */
    static void drip(ServerLevel level, SoldierEntity s) {
        level.sendParticles(DROP, s.getX(), s.getY(0.5), s.getZ(), 2, 0.2, 0.3, 0.2, 0);
    }
}
