package com.cyberday1.neoenchants.test;

import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** GameTest-only axe with stack-specific enchantment rules and observable mining side effects. */
public final class CountingAxe extends Item {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GameTestCatalog.NAMESPACE);
    private static final DeferredItem<CountingAxe> AXE = ITEMS.registerItem("counting_axe", CountingAxe::new);

    private CountingAxe(Properties properties) {
        super(properties.durability(128));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    static ItemStack stack() {
        var stack = new ItemStack(AXE.get());
        stack.set(DataComponents.TOOL, new ItemStack(Items.DIAMOND_AXE).get(DataComponents.TOOL));
        return stack;
    }

    @Override
    //? if >=26 {
    /*public int getEnchantmentLevel(net.minecraft.world.item.ItemInstance stack, Holder<Enchantment> enchantment) {
    *///?} else {
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
    //?}
        var custom = stack.get(DataComponents.CUSTOM_NAME);
        if (custom != null && "Bonus".equals(custom.getString()) && enchantment.is(ModEnchantments.VEIN_MINE)) {
            return 1;
        }
        return super.getEnchantmentLevel(stack, enchantment);
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            if (enchantment.is(ModEnchantments.VEIN_MINE)) { return true; }
            if (enchantment.is(ModEnchantments.INTUITION)) { return false; }
        }
        return super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
        // Count calls on this stack without sharing mutable state across tests.
        stack.update(DataComponents.REPAIR_COST, 0, calls -> calls + 1);
        owner.getOffhandItem().hurtAndBreak(1, owner, EquipmentSlot.OFFHAND);
        return super.mineBlock(stack, level, state, pos, owner);
    }

    static int calls(ItemStack stack) {
        return stack.getOrDefault(DataComponents.REPAIR_COST, 0);
    }
}
