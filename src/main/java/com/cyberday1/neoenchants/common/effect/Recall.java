package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/** Only the enchantments on the thrown stack count, even if its owner has switched hands. */
public final class Recall {
    private Recall() {}

    public static boolean canReturn(ServerPlayer owner, ItemStack weapon) {
        return owner.isAlive() && !owner.isSpectator() && LoaderHooks.isRealPlayer(owner)
            && weapon.is(ItemTags.TRIDENT_ENCHANTABLE)
            && EnchantmentLimits.itemLevel(owner.level(), ModEnchantments.RECALL, weapon) > 0
            && EnchantmentLimits.itemLevel(owner.level(), Enchantments.LOYALTY, weapon) > 0;
    }
}
