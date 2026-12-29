package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.FreeMining;
import com.cyberday1.neoenchants.common.effect.Preservation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentHelper.class)
public abstract class PreservationMixin {
    @ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
    private static int neoenchants$limitWear(int wear, ServerLevel level, ItemStack stack) {
        return wear > 0 && FreeMining.waived(stack) ? 0 : Preservation.limitWear(level, stack, wear);
    }
}
