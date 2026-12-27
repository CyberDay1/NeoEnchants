package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Airbrake;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class AirbrakeMixin {
    @Unique private int neoenchants$lastBrakeTick = Integer.MIN_VALUE;

    @Inject(method = "setKnownMovement", at = @At("TAIL"))
    private void neoenchants$airbrake(Vec3 movement, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        // Several movement packets can arrive in one tick. Never compound corrections for a burst.
        if (player.tickCount != neoenchants$lastBrakeTick && Airbrake.brake(player, movement)) {
            neoenchants$lastBrakeTick = player.tickCount;
        }
    }
}
