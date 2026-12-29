package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.EnchantCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantCommand.class)
public abstract class EnchantCommandMixin {
    @Inject(method = "enchant", at = @At("HEAD"), cancellable = true)
    private static void neoenchants$rejectDisabled(CommandSourceStack source, Collection<? extends Entity> targets,
            Holder<Enchantment> enchantment, int level, CallbackInfoReturnable<Integer> result) {
        int max = EnchantmentLimits.syncedLimit(enchantment);
        if (max == 0 || level > max) {
            source.sendFailure(Component.translatableWithFallback("neoenchants.command.policy",
                "NeoEnchants settings do not allow that enchantment level."));
            result.setReturnValue(0);
        }
    }
}
