package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Preservation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.11 {
/*import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

@Mixin(Player.class)
public abstract class PreservedWeaponMixin {
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void neoenchants$attack(CallbackInfo ci) {
        Player p = (Player) (Object) this;
        if (Preservation.warnIfBlocked(p, p.getMainHandItem())) {
            ci.cancel();
        }
    }

    //? if >=1.21.11 {
    /*// Spear jabs and charge hits bypass Player.attack.
    @Inject(method = "cannotAttackWithItem", at = @At("HEAD"), cancellable = true)
    private void neoenchants$jab(ItemStack stack, int tolerance, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer p && Preservation.warnIfBlocked(p, stack)) cir.setReturnValue(true);
    }

    @Inject(method = "stabAttack", at = @At("HEAD"), cancellable = true)
    private void neoenchants$stab(EquipmentSlot slot, Entity target, float damage, boolean hurts, boolean knocks, boolean dismounts,
                                   CallbackInfoReturnable<Boolean> cir) {
        Player p = (Player) (Object) this;
        if (Preservation.warnIfBlocked(p, p.getItemBySlot(slot))) cir.setReturnValue(false);
    }
    *///?}
}
