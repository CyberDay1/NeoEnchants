package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Farming;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public abstract class CultivatorMixin {
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", remap = false,
        target = "Lnet/neoforged/neoforge/common/CommonHooks;onPlaceItemIntoWorld(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult neoenchants$till(UseOnContext context, Operation<InteractionResult> original) {
        return Farming.useHoe(context, () -> original.call(context));
    }
}
