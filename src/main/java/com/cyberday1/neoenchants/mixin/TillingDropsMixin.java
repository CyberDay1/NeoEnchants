package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Farming;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
public abstract class TillingDropsMixin {
    @Inject(method = "popResourceFromFace", at = @At("HEAD"), cancellable = true)
    private static void neoenchants$rootDrop(Level level, BlockPos pos, Direction face, ItemStack stack, CallbackInfo ci) {
        if (Farming.deferRootDrop(level, pos, face, stack)) {
            ci.cancel();
        }
    }
}
