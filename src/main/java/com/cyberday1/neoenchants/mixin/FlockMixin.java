package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Flock;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ShearsItem.class)
public abstract class FlockMixin {
    @WrapMethod(method = "interactLivingEntity")
    private InteractionResult neoenchants$flock(ItemStack stack, Player player, LivingEntity target, InteractionHand hand,
                                                Operation<InteractionResult> original) {
        return Flock.shear(player, target, hand, () -> original.call(stack, player, target, hand));
    }
}
