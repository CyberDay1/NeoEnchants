package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Recall;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
*///?} else {
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
//?}
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownTrident.class)
public abstract class ThrownTridentMixin extends AbstractArrow {
    @Shadow @Final private static EntityDataAccessor<Byte> ID_LOYALTY;
    @Shadow private boolean dealtDamage;
    @Unique private boolean neoenchants$armed;

    protected ThrownTridentMixin(EntityType<? extends AbstractArrow> type, Level level) {
        super(type, level);
    }

    @Inject(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V", at = @At("RETURN"))
    private void neoenchants$launch(Level level, LivingEntity owner, ItemStack weapon, CallbackInfo ci) {
        neoenchants$armed = !owner.isShiftKeyDown();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void neoenchants$recall(CallbackInfo ci) {
        if (dealtDamage || !(level() instanceof ServerLevel) || isNoPhysics() || getEntityData().get(ID_LOYALTY) <= 0) {
            return;
        }
        //? if >=1.21.11 {
        /*if (isInGround()) return;
        *///?} else {
        if (inGround) { return; }
        //?}
        if (!(getOwner() instanceof ServerPlayer owner) || owner.level() != level()) { return; }
        boolean sneak = owner.isShiftKeyDown();
        boolean pressed = neoenchants$armed && sneak;
        neoenchants$armed = !sneak;
        if (!pressed || pickup == Pickup.DISALLOWED || pickup == Pickup.CREATIVE_ONLY && !owner.hasInfiniteMaterials()) {
            return;
        }
        if (!Recall.canReturn(owner, getWeaponItem())) { return; }

        // Vanilla starts Loyalty this tick, disables further hits and owns all pickup and despawn handling.
        dealtDamage = true;
        setDeltaMovement(Vec3.ZERO);
        markHurt();
    }
}
