package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.common.effect.Preservation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Break session boundary and NeoForge's actual block removal result. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow @Final protected ServerPlayer player;

    @WrapMethod(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z")
    private boolean neoenchants$session(BlockPos pos, Operation<Boolean> original) {
        if (!Sessions.freeBreak(this.player, pos) && Preservation.warnIfBlocked(this.player, this.player.getMainHandItem())) {
            // Delayed breaks don't use destroyAndAck, so correct vanilla clients' predicted block removal here.
            if (this.player.connection != null && this.player.level().isLoaded(pos)) {
                this.player.connection.send(new ClientboundBlockUpdatePacket(pos, this.player.level().getBlockState(pos)));
            }
            return false;
        }
        return Sessions.wrapBreak(this.player, pos, () -> original.call(pos));
    }

    @ModifyReturnValue(method = "removeBlock", at = @At("RETURN"))
    private boolean neoenchants$removed(boolean removed, BlockPos pos) {
        Sessions.removalResult(this.player, pos, removed);
        return removed;
    }

    /** Lumberjack's free breaks skip the tool-damage call. Events, loot and hunger still run. */
    @WrapOperation(
        method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;mineBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V"))
    private void neoenchants$freeBreak(ItemStack stack, Level level, BlockState state, BlockPos pos, Player player, Operation<Void> original) {
        if (!Sessions.freeBreak(this.player, pos)) {
            original.call(stack, level, state, pos, player);
        }
    }
}
