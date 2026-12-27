//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Spears;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.component.KineticWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KineticWeapon.class)
public abstract class BraceMixin {
    @WrapOperation(method = "damageEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;stabAttack(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/Entity;FZZZ)Z"))
    private boolean neoenchants$brace(LivingEntity wielder, EquipmentSlot slot, Entity target, float damage,
                                      boolean hurts, boolean knocks, boolean dismounts, Operation<Boolean> original) {
        // Check before wear can break the spear. A damage-only stab succeeds only if the hit was accepted.
        if (hurts && !knocks && !dismounts && wielder instanceof ServerPlayer player && target instanceof Mob mob
            && Spears.canBrace(player, slot, mob)) {
            boolean hit = original.call(wielder, slot, target, damage, hurts, knocks, dismounts);
            if (hit) Spears.stopRush(player, mob);
            return hit;
        }
        return original.call(wielder, slot, target, damage, hurts, knocks, dismounts);
    }
}
*///?}
