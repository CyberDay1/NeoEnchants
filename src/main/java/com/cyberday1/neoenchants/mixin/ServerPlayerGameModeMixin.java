package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.MiningHit;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.common.effect.Preservation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Break session boundary and NeoForge's actual block removal result. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin implements MiningHit {
    @Shadow @Final protected ServerPlayer player;

    @Shadow private boolean hasDelayedDestroy;
    @Shadow private BlockPos delayedDestroyPos;
    @Unique private @Nullable MiningHit.Target neoenchants$current;
    @Unique private @Nullable MiningHit.Target neoenchants$delayed;

    @Override
    public @Nullable Direction neoenchants$face(BlockPos pos) {
        var hit = neoenchants$current;
        return hit != null && hit.matches(player, pos) ? hit.face() : null;
    }

    /** A rotation packet can arrive after the break packet, especially at a floor/wall edge. */
    @WrapMethod(method = "handleBlockBreakAction")
    private void neoenchants$captureFace(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction face,
                                          int maxY, int sequence, Operation<Void> original) {
        var previous = neoenchants$current;
        boolean delayed = hasDelayedDestroy;
        var target = MiningHit.Target.capture(player, pos, face);
        neoenchants$current = target;
        try {
            original.call(pos, action, face, maxY, sequence);
            if (!delayed && hasDelayedDestroy && pos.equals(delayedDestroyPos)) {
                neoenchants$delayed = target;
            }
        } finally {
            neoenchants$current = previous;
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayerGameMode;destroyBlock(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean neoenchants$delayedFace(ServerPlayerGameMode mode, BlockPos pos, Operation<Boolean> original) {
        var previous = neoenchants$current;
        var target = neoenchants$delayed;
        neoenchants$delayed = null;
        if (target != null && target.staleAreaCut(player, pos)) {
            // Do not replay an old click against a new tool, replacement or destination dimension.
            neoenchants$correct(pos);
            return false;
        }
        neoenchants$current = target;
        try {
            return original.call(mode, pos);
        } finally {
            neoenchants$current = previous;
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void neoenchants$clearExpiredHit(CallbackInfo ci) {
        // Vanilla skips destroyBlock if the target turned to air.
        if (!hasDelayedDestroy) { neoenchants$delayed = null; }
    }

    @Unique
    private void neoenchants$correct(BlockPos pos) {
        if (player.connection != null && player.level().isLoaded(pos)) {
            player.connection.send(new ClientboundBlockUpdatePacket(pos, player.level().getBlockState(pos)));
        }
    }

    @WrapMethod(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z")
    private boolean neoenchants$session(BlockPos pos, Operation<Boolean> original) {
        if (!Sessions.freeBreak(this.player, pos) && Preservation.warnIfBlocked(this.player, this.player.getMainHandItem())) {
            // Delayed breaks don't use destroyAndAck, so correct vanilla clients' predicted block removal here.
            neoenchants$correct(pos);
            return false;
        }
        return Sessions.wrapBreak(this.player, pos, () -> original.call(pos));
    }

    @ModifyReturnValue(method = "removeBlock", at = @At("RETURN"))
    private boolean neoenchants$removed(boolean removed, BlockPos pos) {
        Sessions.removalResult(this.player, pos, removed);
        return removed;
    }
}
