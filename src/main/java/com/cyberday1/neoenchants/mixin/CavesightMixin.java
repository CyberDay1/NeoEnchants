package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.Cavesight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class CavesightMixin {
    /** Wait until applicability and addition listeners have run. Restore the potion in place for vanilla's merge. */
    @WrapOperation(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffectInstance;update(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean neoenchants$merge(MobEffectInstance active, MobEffectInstance incoming, Operation<Boolean> original) {
        if ((Object) this instanceof ServerPlayer player) {
            MobEffectInstance potion = Cavesight.beforeMerge(player, active, incoming);
            if (potion != null) {
                if (incoming.getAmplifier() == 0) {
                    boolean changed = original.call(potion, incoming);
                    if (Cavesight.keepCovering(player, active, potion)) { return changed; }
                    ((CavesightEffectAccessor) (Object) active).neoenchants$restorePotion(potion);
                } else {
                    // Vanilla must attach any hidden, lower-level potion to the live instance.
                    ((CavesightEffectAccessor) (Object) active).neoenchants$restorePotion(potion);
                    original.call(active, incoming);
                }
                return true;
            }
        }
        return original.call(active, incoming);
    }

    @Inject(method = {"onEffectAdded", "forceAddEffect"}, at = @At("RETURN"))
    private void neoenchants$replace(MobEffectInstance effect, Entity source, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            Cavesight.replaced(player, effect);
        }
    }
}
