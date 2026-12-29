package com.cyberday1.neoenchants.mixin;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
public abstract class AnvilLimitsMixin {
    //? if >=1.21.11 {
    /*private static final String CALCULATE = "createResultInternal";
    *///?} else {
    private static final String CALCULATE = "createResult";
    //?}

    // An unused book can be consumed or pass its prior-work cost to the result during a rename.
    @Inject(method = CALCULATE, at = @At("HEAD"), cancellable = true)
    private void neoenchants$protectBook(CallbackInfo ci) {
        AnvilMenu menu = (AnvilMenu) (Object) this;
        var item = menu.getSlot(1).getItem();
        if (!item.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) { return; }
        var books = net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(item);
        if (books.isEmpty()) { return; }
        for (var ench : books.keySet()) {
            if (EnchantmentLimits.syncedLimit(ench) > 0) { return; }
        }
        menu.getSlot(2).set(net.minecraft.world.item.ItemStack.EMPTY);
        //? if >=1.21.11 {
        /*menu.setCost(0);
        *///?} else {
        menu.setMaximumCost(0);
        //?}
        ci.cancel();
    }

    /** Only filter the addition. Leave dormant enchantments on a repaired or renamed base item. */
    @ModifyExpressionValue(method = CALCULATE, at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentsForCrafting(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/enchantment/ItemEnchantments;"))
    private ItemEnchantments neoenchants$books(ItemEnchantments incoming) {
        for (var ench : incoming.keySet()) {
            if (EnchantmentLimits.syncedLimit(ench) == 0) {
                var filtered = new ItemEnchantments.Mutable(incoming);
                filtered.removeIf(h -> EnchantmentLimits.syncedLimit(h) == 0);
                return filtered.toImmutable();
            }
        }
        return incoming;
    }

    /** Transfer earned ranks at the regular anvil cost. Two normal maximum books still give a normal book.
     * Other enchanting mods can replace the vanilla max lookup. Effects remain bounded independently. */
    @ModifyExpressionValue(method = CALCULATE, require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
    private int neoenchants$max(int ordinary, @Local Holder<Enchantment> ench,
                                   @Local ItemEnchantments incoming, @Local ItemEnchantments.Mutable base) {
        int cap = EnchantmentLimits.syncedLimit(ench);
        if (cap == Integer.MAX_VALUE) { return ordinary; }
        return Math.max(base.getLevel(ench), Math.min(cap, Math.max(ordinary, incoming.getLevel(ench))));
    }
}
