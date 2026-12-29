package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Preservation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
//? if >=1.21.11 {
/*import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

@Mixin(Player.class)
public abstract class PreservedWeaponMixin {
    // Vanilla re-reads getWeaponItem() for enchanted damage and again through DamageSource at death.
    // Scope that lookup to this strike, including nested hits and callbacks that change equipment.
    @Unique private ItemStack neoenchants$strike;

    @ModifyReturnValue(method = "getWeaponItem", at = @At("RETURN"))
    private ItemStack neoenchants$weapon(ItemStack fallback) {
        return neoenchants$strike == null ? fallback : neoenchants$strike;
    }

    @WrapMethod(method = "attack")
    private void neoenchants$attack(Entity target, Operation<Void> original) {
        Player p = (Player) (Object) this;
        ItemStack parent = neoenchants$strike;
        neoenchants$strike = null;
        try {
            // Riptide already passed the use check and paid launch wear, possibly reaching one point.
            ItemStack weapon = p.getWeaponItem();
            if (!p.isAutoSpinAttack() && Preservation.warnIfBlocked(p, weapon)) { return; }
            neoenchants$strike = weapon;
            original.call(target);
        } finally {
            neoenchants$strike = parent;
        }
    }

    //? if >=1.21.11 {
    /*// Spear jabs and charge hits bypass Player.attack.
    @Inject(method = "cannotAttackWithItem", at = @At("HEAD"), cancellable = true)
    private void neoenchants$jab(ItemStack stack, int tolerance, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer p && Preservation.warnIfBlocked(p, stack)) cir.setReturnValue(true);
    }

    @WrapMethod(method = "stabAttack")
    private boolean neoenchants$stab(EquipmentSlot slot, Entity target, float damage, boolean hurts, boolean knocks,
                                      boolean dismounts, Operation<Boolean> original) {
        Player p = (Player) (Object) this;
        ItemStack weapon = p.getItemBySlot(slot);
        if (Preservation.warnIfBlocked(p, weapon)) return false;
        ItemStack parent = neoenchants$strike;
        neoenchants$strike = weapon;
        try {
            return original.call(slot, target, damage, hurts, knocks, dismounts);
        } finally {
            neoenchants$strike = parent;
        }
    }
    *///?}
}
