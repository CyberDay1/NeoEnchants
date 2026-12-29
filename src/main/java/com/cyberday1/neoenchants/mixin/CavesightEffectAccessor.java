package com.cyberday1.neoenchants.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MobEffectInstance.class)
public interface CavesightEffectAccessor {
    @Invoker("setDetailsFrom")
    void neoenchants$restorePotion(MobEffectInstance potion);
}
