package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.effect.Wayback;
//? if >=1.21.11 {
/*import net.minecraft.server.level.ServerLevel;
*///?}
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drop stale Wayback pointers on previously bound compasses, including ones retrieved from storage. */
@Mixin(CompassItem.class)
public abstract class CompassItemMixin {
    @Inject(method = "inventoryTick", at = @At("HEAD"))
    private void neoenchants$clearDisabled(ItemStack stack,
        //? if >=1.21.11 {
        /*ServerLevel level, Entity owner, net.minecraft.world.entity.EquipmentSlot slot, CallbackInfo ci) {
        *///?} else {
        net.minecraft.world.level.Level level, Entity owner, int slot, boolean selected, CallbackInfo ci) {
        if (level.isClientSide()) { return; }
        //?}
        if (stack.has(DataComponents.CUSTOM_DATA) && EnchantmentLimits.itemLevel(level, ModEnchantments.WAYBACK, stack) == 0) {
            Wayback.clear(stack);
        }
    }
}
