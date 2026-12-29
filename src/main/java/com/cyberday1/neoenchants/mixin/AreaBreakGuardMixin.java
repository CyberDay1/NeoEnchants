package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.FreeMining;
import com.cyberday1.neoenchants.common.Sessions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NeoForge fires the protection and harvest callbacks inside destroyBlock, after area selection. */
@Mixin(ServerPlayerGameMode.class)
public abstract class AreaBreakGuardMixin {
    @Shadow @Final protected ServerPlayer player;

    /** The break event runs before the block entity lookup. Stop before looking in a different level. */
    @Inject(method = "destroyBlock", cancellable = true, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private void neoenchants$afterBreakEvent(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!Sessions.allowExtra(player, pos, true, true)) { cir.setReturnValue(false); }
    }

    /** Respect the actual harvest decision before mineBlock can charge the tool. */
    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;canHarvestBlock(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean neoenchants$harvest(BlockState state, BlockGetter level, BlockPos pos, Player miner,
                                       Operation<Boolean> original, @Cancellable CallbackInfoReturnable<Boolean> cir) {
        boolean allowed = original.call(state, level, pos, miner);
        if (!Sessions.allowExtra(player, pos, allowed, true)) { cir.setReturnValue(false); }
        return allowed;
    }

    /** A free cut still invokes the tool's own mining logic and use statistic. */
    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;mineBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V"))
    private void neoenchants$mine(ItemStack stack, Level level, BlockState state, BlockPos pos, Player miner, Operation<Void> original) {
        if (Sessions.freeBreak(player, pos)) {
            FreeMining.run(stack, () -> original.call(stack, level, state, pos, miner));
        } else {
            original.call(stack, level, state, pos, miner);
        }
    }

    /** Also covers Creative, which skips the harvest and wear branch entirely. */
    @Inject(method = "removeBlock", at = @At("HEAD"), cancellable = true)
    private void neoenchants$beforeRemoval(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) BlockPos pos) {
        if (!Sessions.allowExtra(player, pos, true, false)) { cir.setReturnValue(false); }
    }
}
