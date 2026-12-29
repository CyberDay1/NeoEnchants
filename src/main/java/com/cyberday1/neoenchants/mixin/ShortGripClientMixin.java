//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.client.ShortGripClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
*///?}

//? if >=26.2 {
/*@Mixin(net.minecraft.client.gui.Hud.class)
*///?} else if >=1.21.11 {
/*@Mixin(net.minecraft.client.gui.Gui.class)
*///?}
//? if >=1.21.11 {
/*public abstract class ShortGripClientMixin {
    // Only substitute the target read by the attack indicator. Block and entity interactions
    // keep the real pick result. The HUD reads this field several times in the same condition.
    @WrapOperation(method = "extractCrosshair", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/Minecraft;crosshairPickEntity:Lnet/minecraft/world/entity/Entity;"))
    private Entity neoenchants$target(Minecraft client, Operation<Entity> original,
                                      @Share("jab") LocalRef<Entity> jab) {
        if (jab.get() != null) return jab.get();
        var player = client.player;
        if (player == null || client.getCameraEntity() != player || client.hitResult == null || !ShortGripClient.active(player)) {
            return original.call(client);
        }
        jab.set(ShortGripClient.target(player));
        return jab.get();
    }

    @WrapOperation(method = "extractCrosshair", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/component/AttackRange;isInRange(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;)Z"))
    private boolean neoenchants$inRange(AttackRange range, LivingEntity player, Vec3 contact, Operation<Boolean> original,
                                         @Share("jab") LocalRef<Entity> jab) {
        return jab.get() != null || original.call(range, player, contact);
    }
}
*///?}
