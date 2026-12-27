//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Mooring;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HappyGhast.class)
public abstract class HappyGhastMixin {
    @Shadow private int serverStillTimeout;
    @Shadow private void setServerStillTimeout(int ticks) { throw new AssertionError(); }

    @Inject(method = "removePassenger", at = @At("RETURN"))
    private void neoenchants$park(Entity passenger, CallbackInfo ci) {
        Mooring.dismount((HappyGhast) (Object) this, passenger);
    }

    @Inject(method = "addPassenger", at = @At("RETURN"))
    private void neoenchants$release(Entity passenger, CallbackInfo ci) {
        Mooring.release((HappyGhast) (Object) this);
    }

    @Inject(method = "mobInteract", at = @At("HEAD"))
    private void neoenchants$beforeEquip(CallbackInfoReturnable<InteractionResult> ci) {
        // Notice a harness sheared and replaced in the same tick, before the new stack goes on.
        HappyGhast ghast = (HappyGhast) (Object) this;
        if (ghast.getBodyArmorItem().isEmpty()) Mooring.release(ghast);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void neoenchants$hold(CallbackInfo ci) {
        // Keep vanilla's synchronized platform and move control active through the end-of-tick decrement.
        // Longer dismount and player-on-top timeouts retain their normal behavior.
        if (Mooring.retainParkingIfEligible((HappyGhast) (Object) this) && serverStillTimeout < 2) setServerStillTimeout(2);
    }
}
*///?}
