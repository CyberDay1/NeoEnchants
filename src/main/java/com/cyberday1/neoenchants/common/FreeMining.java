package com.cyberday1.neoenchants.common;

import net.minecraft.world.item.ItemStack;

/** Waive wear for this exact tool during a free Lumberjack cut. Mining hooks and statistics still run. */
public final class FreeMining {
    private static final ThreadLocal<ItemStack> TOOL = new ThreadLocal<>();

    private FreeMining() {}

    public static void run(ItemStack stack, Runnable mine) {
        ItemStack previous = TOOL.get();
        TOOL.set(stack);
        try {
            mine.run();
        } finally {
            if (previous == null) {
                TOOL.remove();
            } else {
                TOOL.set(previous);
            }
        }
    }

    public static boolean waived(ItemStack stack) {
        return TOOL.get() == stack;
    }
}
