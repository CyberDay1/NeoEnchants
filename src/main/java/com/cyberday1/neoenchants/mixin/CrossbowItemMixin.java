package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.Kills;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CrossbowItem.class)
public abstract class CrossbowItemMixin {
    @Inject(method = "createProjectile", at = @At("RETURN"))
    private void neoenchants$rocket(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo,
                                     boolean critical, CallbackInfoReturnable<Projectile> result) {
        if (result.getReturnValue() instanceof FireworkRocketEntity rocket) {
            Kills.recordRocket(rocket, shooter, weapon);
        }
    }
}
