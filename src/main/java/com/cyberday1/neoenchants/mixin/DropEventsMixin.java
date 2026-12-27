package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.Kills;
import com.cyberday1.neoenchants.common.Sessions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Even a LOWEST listener can be followed by another mod cancelling or replacing the drops. */
@Mixin(value = CommonHooks.class, remap = false)
public abstract class DropEventsMixin {
    @ModifyExpressionValue(method = {"handleBlockDrops", "onLivingDrops"}, require = 2,
        at = @At(value = "INVOKE", target = "Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;"))
    private static Event neoenchants$afterDropHandlers(Event event) {
        if (event instanceof BlockDropsEvent block && !block.isCanceled()) {
            Sessions.captureDrops(block);
        } else if (event instanceof LivingDropsEvent mob && !mob.isCanceled()) {
            Kills.drops(mob.getEntity(), mob.getSource(), mob.getDrops());
        }
        return event;
    }
}
