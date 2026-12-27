//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.effect.AirReserves;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayer.class)
public abstract class AirReservesMixin {
    @WrapMethod(method = "removeVehicle")
    private void neoenchants$airReserves(Operation<Void> original) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        Entity mount = player.getVehicle();
        original.call();
        // EntityMountEvent can veto the dismount inside removeVehicle.
        if (mount instanceof AbstractNautilus nautilus && !player.isPassenger()) AirReserves.dismounted(player, nautilus);
    }
}
*///?}
