package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Concussion;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if >=1.21.11 {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?} else {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}

@Mixin(MaceItem.class)
public abstract class ConcussionMixin {
    // Only successful smash attacks reach the vanilla shockwave.
    //? if >=1.21.11 {
    /*@Inject(method = "hurtEnemy", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/world/item/MaceItem;knockback(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V"))
    private void neoenchants$impact(ItemStack mace, LivingEntity target, LivingEntity attacker, CallbackInfo ci) {
    *///?} else {
    @Inject(method = "hurtEnemy", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/world/item/MaceItem;knockback(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"))
    private void neoenchants$impact(ItemStack mace, LivingEntity target, LivingEntity attacker, CallbackInfoReturnable<Boolean> ci) {
    //?}
        Concussion.smash(mace, target, attacker);
    }
}
