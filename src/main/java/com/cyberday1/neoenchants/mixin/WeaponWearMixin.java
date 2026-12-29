package com.cyberday1.neoenchants.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla charges the right stack but reports a main-hand break even on an offhand charge or spin. */
//? if >=1.21.11 {
/*@Mixin(ItemStack.class)
*///?} else {
@Mixin(net.minecraft.world.item.TridentItem.class)
//?}
public abstract class WeaponWearMixin {
    @WrapOperation(method = "postHurtEnemy", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void neoenchants$wear(ItemStack weapon, int wear, LivingEntity owner, EquipmentSlot slot, Operation<Void> original) {
        if (owner instanceof Player && owner.getOffhandItem() == weapon) { slot = EquipmentSlot.OFFHAND; }
        original.call(weapon, wear, owner, slot);
    }
}
