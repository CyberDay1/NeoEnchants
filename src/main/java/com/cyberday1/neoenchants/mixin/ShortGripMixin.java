//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Spears;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.datafixers.util.Either;
import java.util.Collection;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PiercingWeapon.class)
public abstract class ShortGripMixin {
    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitEntitiesAlong(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/component/AttackRange;Ljava/util/function/Predicate;Lnet/minecraft/world/level/ClipContext$Block;)Lcom/mojang/datafixers/util/Either;"))
    private Either<BlockHitResult, Collection<EntityHitResult>> neoenchants$jab(
        Entity attacker, AttackRange range, Predicate<Entity> eligible, ClipContext.Block clip,
        Operation<Either<BlockHitResult, Collection<EntityHitResult>>> original,
        @Local(argsOnly = true) EquipmentSlot slot, @Share("shortGrip") LocalBooleanRef shortGrip) {
        if (!Spears.shortGrip(attacker, slot)) return original.call(attacker, range, eligible, clip);
        shortGrip.set(true);
        AttackRange close = new AttackRange(0, Spears.SHORT_REACH, 0, Spears.SHORT_REACH, range.hitboxMargin(), range.mobFactor());
        return original.call(attacker, close, eligible, clip).mapRight(hits -> Spears.nearest(attacker.getEyePosition(), hits));
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;postPiercingAttack()V"))
    private void neoenchants$lunge(LivingEntity attacker, Operation<Void> original, @Share("shortGrip") LocalBooleanRef shortGrip) {
        if (shortGrip.get() && attacker instanceof ServerPlayer player) Spears.postShortGrip(player);
        else original.call(attacker);
    }
}
*///?}
