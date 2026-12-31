package com.ejemplo.rtscolony.mixin;

import com.ejemplo.rtscolony.FronteraHorde;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Los zombis de la horda no se empujan: es el costo que más crece cuando se amontonan. */
@Mixin(LivingEntity.class)
public abstract class HordePushMixin {
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void rtscolony$notPushable(CallbackInfoReturnable<Boolean> cir) {
        if (rtscolony$horde()) cir.setReturnValue(false);
    }

    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
    private void rtscolony$skipPush(CallbackInfo ci) {
        if (rtscolony$horde()) ci.cancel();
    }

    private boolean rtscolony$horde() {
        return (Object) this instanceof Mob mob && !mob.level().isClientSide && FronteraHorde.isHorde(mob);
    }
}
