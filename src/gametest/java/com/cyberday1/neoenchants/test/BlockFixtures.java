package com.cyberday1.neoenchants.test;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;

/** Shared test volumes, block counts and tool wear. */
final class BlockFixtures {
    private BlockFixtures() {}

    static ItemStack withWear(ItemStack stack, int cost) {
        Tool tool = stack.get(DataComponents.TOOL);
        //? if >=1.21.5 {
        /*stack.set(DataComponents.TOOL, new Tool(tool.rules(), tool.defaultMiningSpeed(), cost, tool.canDestroyBlocksInCreative()));
        *///?} else {
        stack.set(DataComponents.TOOL, new Tool(tool.rules(), tool.defaultMiningSpeed(), cost));
        //?}
        return stack;
    }

    static List<BlockPos> box(int x0, int y0, int z0, int x1, int y1, int z1) {
        List<BlockPos> out = new ArrayList<>();
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    out.add(new BlockPos(x, y, z));
                }
            }
        }
        return out;
    }

    static void fill(GameTestHelper h, List<BlockPos> rel, Block b) {
        for (BlockPos p : rel) {
            h.setBlock(p, b);
        }
    }

    static int countIs(GameTestHelper h, List<BlockPos> rel, Block b) {
        int n = 0;
        for (BlockPos p : rel) {
            if (h.getBlockState(p).is(b)) {
                n++;
            }
        }
        return n;
    }

    static int damage(ServerPlayer p) {
        return p.getMainHandItem().getDamageValue();
    }
}
