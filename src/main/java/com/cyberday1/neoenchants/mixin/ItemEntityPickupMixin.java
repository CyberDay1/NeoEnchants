package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.Pipeline;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Check the final pickup decision after all Pre listeners and before any inventory mutation. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityPickupMixin {
    @WrapOperation(method = "playerTouch", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean neoenchants$pickup(Inventory inventory, ItemStack stack, Operation<Boolean> original) {
        return Pipeline.allowPickup((ItemEntity) (Object) this, inventory.player, stack) && original.call(inventory, stack);
    }
}
