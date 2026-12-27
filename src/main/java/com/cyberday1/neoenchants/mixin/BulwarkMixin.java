package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.Bulwark;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Explosion;
//? if >=1.21.11 {
/*import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;
*///?}
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

//? if >=1.21.11 {
/*@Mixin(ServerExplosion.class)
*///?} else {
@Mixin(Explosion.class)
//?}
public abstract class BulwarkMixin {
    @Shadow @Final private DamageSource damageSource;

    //? if >=1.21.11 {
    /*@WrapMethod(method = "hurtEntities(Ljava/util/List;)V")
    private void neoenchants$blast(List<BlockPos> blocks, Operation<Void> original) {
        Bulwark.during((Explosion) (Object) this, damageSource, () -> original.call(blocks));
    }
    *///?} else {
    @WrapMethod(method = "explode()V")
    private void neoenchants$blast(Operation<Void> original) {
        Bulwark.during((Explosion) (Object) this, damageSource, () -> original.call());
    }
    //?}
}
