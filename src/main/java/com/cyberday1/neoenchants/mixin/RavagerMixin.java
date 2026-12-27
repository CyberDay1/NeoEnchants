package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Concussion;
import net.minecraft.world.entity.monster.Ravager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A roar already winding up resolves outside serverAiStep and pushes even when its damage is vetoed. */
@Mixin(Ravager.class)
public abstract class RavagerMixin {
    @Inject(method = "roar", at = @At("HEAD"), cancellable = true)
    private void neoenchants$interruptRoar(CallbackInfo ci) {
        if (((Concussion.Staggered) this).neoenchants$staggered()) {
            ci.cancel();
        }
    }
}
