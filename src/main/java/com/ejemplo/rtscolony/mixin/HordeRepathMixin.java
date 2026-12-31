package com.ejemplo.rtscolony.mixin;

import com.ejemplo.rtscolony.FronteraHorde;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Al perseguir, un zombi de la horda recalcula su camino cada 1 a 2 s y no a cada rato. */
@Mixin(PathNavigation.class)
public abstract class HordeRepathMixin {
    @Shadow @Final protected Mob mob;
    @Unique private long rtscolony$nextRepath;

    @Shadow public abstract boolean isDone();

    @Inject(method = "moveTo(Lnet/minecraft/world/entity/Entity;D)Z", at = @At("HEAD"), cancellable = true)
    private void rtscolony$throttle(Entity target, double speed, CallbackInfoReturnable<Boolean> cir) {
        if (!FronteraHorde.isHorde(mob)) return;
        long now = mob.level().getGameTime();
        double distance = mob.distanceToSqr(target);
        if (!isDone() && now < rtscolony$nextRepath && distance > 9) {
            cir.setReturnValue(true);
        } else {
            rtscolony$nextRepath = now + Math.min(40, 20 + (int) (Math.sqrt(distance) / 4));
        }
    }
}
