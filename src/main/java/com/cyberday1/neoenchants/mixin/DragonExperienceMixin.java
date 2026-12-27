package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.Kills;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(EnderDragon.class)
public abstract class DragonExperienceMixin {
    @ModifyArg(method = "tickDeath", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"), index = 1)
    private Vec3 neoenchants$dragonXp(Vec3 origin) {
        return Kills.xpPosition((EnderDragon) (Object) this, origin);
    }
}
