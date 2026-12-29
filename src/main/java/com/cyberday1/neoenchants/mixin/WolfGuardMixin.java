package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Bulwark;
import com.cyberday1.neoenchants.common.effect.WolfGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
//? if >=1.21.11 {
/*import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.wolf.Wolf;
*///?} else {
import net.minecraft.world.entity.animal.Wolf;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Wolf.class)
public abstract class WolfGuardMixin {
    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void neoenchants$goals(CallbackInfo ci) {
        WolfGuard.addGoals((Wolf) (Object) this);
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void neoenchants$checkTarget(CallbackInfo ci) {
        WolfGuard.beforeAi((Wolf) (Object) this);
    }

    /** Reduce only damage absorbed by wolf armor, before vanilla rounds up and applies durability rules. */
    @ModifyArg(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;ceil(F)I"), index = 0)
    private float neoenchants$coveredWear(float damage, @Local(argsOnly = true) DamageSource source) {
        return Bulwark.coveredDamage((Wolf) (Object) this, source, damage);
    }

    // Vanilla unsits a wolf and may consume the last point of armor in this call.
    //? if >=1.21.11 {
    /*@WrapMethod(method = "hurtServer")
    private boolean neoenchants$hurt(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
    *///?} else {
    @WrapMethod(method = "hurt")
    private boolean neoenchants$hurt(DamageSource source, float amount, Operation<Boolean> original) {
    //?}
        Wolf wolf = (Wolf) (Object) this;
        boolean hadRetreat = WolfGuard.beforeDamage(wolf);
        boolean sitting = wolf.isOrderedToSit();
        //? if >=1.21.11 {
        /*boolean hit = original.call(level, source, amount);
        *///?} else {
        boolean hit = original.call(source, amount);
        //?}
        if (hadRetreat) {
            WolfGuard.afterDamage(wolf, sitting);
        }
        return hit;
    }
}
