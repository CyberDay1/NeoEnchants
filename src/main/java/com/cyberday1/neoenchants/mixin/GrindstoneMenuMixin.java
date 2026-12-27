package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Wayback;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GrindstoneMenu.class)
public abstract class GrindstoneMenuMixin {
    @ModifyReturnValue(method = "removeNonCursesFrom", at = @At("RETURN"))
    private ItemStack neoenchants$clearWayback(ItemStack result) {
        Wayback.clear(result);
        return result;
    }
}
