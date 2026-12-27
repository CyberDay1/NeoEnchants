package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Concussion;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class StaggerMixin implements Concussion.Staggered {
    @Unique private long neoenchants$resumeAt;

    @Override
    public void neoenchants$staggerUntil(long tick) {
        neoenchants$resumeAt = Math.max(neoenchants$resumeAt, tick);
    }

    @Override
    public boolean neoenchants$staggered() {
        return neoenchants$resumeAt != 0 && ((Mob) (Object) this).level().getGameTime() < neoenchants$resumeAt;
    }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void neoenchants$pauseAi(CallbackInfo ci) {
        if (neoenchants$staggered()) {
            ci.cancel();
        }
    }
}
