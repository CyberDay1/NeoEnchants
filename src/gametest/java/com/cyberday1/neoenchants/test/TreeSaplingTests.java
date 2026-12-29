package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.BlockFixtures.countIs;
import static com.cyberday1.neoenchants.test.BlockFixtures.fill;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.TreeFixtures.axe;
import static com.cyberday1.neoenchants.test.TreeFixtures.chop;
import static com.cyberday1.neoenchants.test.TreeFixtures.floor;
import static com.cyberday1.neoenchants.test.TreeFixtures.leaf;

import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.test.neoforge.NeoEnchantsTestMod;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Shared or protected leaves cannot keep paying for replacement saplings. */
final class TreeSaplingTests {
    private TreeSaplingTests() {}

    static void borrowed(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        BlockPos cut = new BlockPos(15, 2, 15);
        fill(h, box(17, 2, 15, 17, 4, 15), Blocks.OAK_LOG);
        var canopy = box(14, 3, 14, 16, 3, 16);
        for (BlockPos pos : canopy) {
            int distance = 17 - pos.getX() + Math.abs(pos.getZ() - 15);
            h.setBlock(pos, leaf(false).setValue(BlockStateProperties.DISTANCE, distance));
        }
        withPlayer(h, p -> {
            // Reuse the same nine natural leaves, first with a single log, then a 2x2 pad.
            for (int side : new int[] {1, 2, 2}) {
                var pad = box(15, 2, 15, 14 + side, 2, 14 + side);
                fill(h, pad, Blocks.BIRCH_LOG);
                var result = chop(h, p, cut, axe(h));
                h.assertTrue(result.report().keptLeaves() == 9 && result.report().leaves() == 0
                    && countIs(h, canopy, Blocks.OAK_LEAVES) == 9, "borrowed leaves changed");
                h.assertTrue(countIs(h, pad, Blocks.AIR) == pad.size() && world(h, Items.BIRCH_LOG) == pad.size()
                    && world(h, Items.BIRCH_SAPLING) == 0, "reused a neighbor's canopy to earn a sapling");
                clearWorld(h);
            }
        });
    }

    /** Six shared leaves, plus four or five owned leaves. Silk Touch makes the low-drop case deterministic. */
    static void partial(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        BlockPos cut = new BlockPos(9, 2, 8);
        var pad = box(9, 2, 8, 10, 2, 9);
        fill(h, box(15, 2, 8, 15, 4, 8), Blocks.OAK_LOG);
        withPlayer(h, p -> {
            for (int expected : new int[] {0, 1, 4}) {
                int owned = expected == 4 ? 5 : 4;
                fill(h, pad, Blocks.DARK_OAK_LOG);
                for (int x = 9 - owned; x < 15; x++) {
                    h.setBlock(new BlockPos(x, 3, 8), Blocks.DARK_OAK_LEAVES.defaultBlockState()
                        .setValue(BlockStateProperties.PERSISTENT, false)
                        .setValue(BlockStateProperties.DISTANCE, Math.min(15 - x, 1 + Math.max(0, 9 - x))));
                }
                Consumer<BlockDropsEvent> payment = event -> {
                    if (expected == 1 && event.getBreaker() == p && event.getPos().equals(h.absolutePos(cut))) {
                        Sessions.captureItem(h.getLevel(), event.getPos(), event.getState(), new ItemStack(Items.DARK_OAK_SAPLING));
                    }
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockDropsEvent.class, payment);
                try {
                    var result = chop(h, p, cut, axe(h, Enchantments.SILK_TOUCH, 1));
                    h.assertTrue(result.report().keptLeaves() == 6 && world(h, Items.DARK_OAK_LEAVES) == owned,
                        "unexpected shared canopy " + result.report());
                    h.assertTrue(countIs(h, pad, Blocks.DARK_OAK_SAPLING) == expected && world(h, Items.DARK_OAK_SAPLING) == 0,
                        "expected " + expected + " replacements from " + owned + " removed leaves");
                } finally {
                    NeoForge.EVENT_BUS.unregister(payment);
                    clearWorld(h);
                }
            }
        });
    }

    static void vetoed(GameTestHelper h) {
        vetoed(h, NeoEnchantsTestMod.breakEvent());
    }

    private static <E extends BlockEvent> void vetoed(GameTestHelper h, Class<E> breakEvent) {
        floor(h, Blocks.DIRT);
        BlockPos cut = new BlockPos(15, 2, 15);
        withPlayer(h, p -> {
            for (int radius : new int[] {1, 5}) {
                h.setBlock(cut, Blocks.OAK_LOG);
                h.setBlock(cut.above(), Blocks.OAK_LOG);
                var canopy = box(15 - radius, 4, 15 - radius, 15 + radius, 6, 15 + radius);
                for (BlockPos pos : canopy) {
                    h.setBlock(pos, leaf(false));
                }
                int[] denied = {0};
                Consumer<E> veto = event -> {
                    var session = Sessions.current();
                    if (session != null && session.player == p && event.getState().is(Blocks.OAK_LEAVES)) {
                        ((ICancellableEvent) event).setCanceled(true);
                        denied[0]++;
                    }
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, breakEvent, veto);
                try {
                    var result = chop(h, p, cut, axe(h));
                    h.assertTrue((result.run().ticks() > 0) == (radius == 5) && denied[0] == result.report().leaves()
                        && denied[0] > 0, "veto fixture did not reach all planned leaves " + result.report());
                    h.assertTrue(h.getBlockState(cut).isAir() && world(h, Items.OAK_LOG) == 2
                        && countIs(h, canopy, Blocks.OAK_LEAVES) == canopy.size(), "protected leaves earned a free sapling");
                } finally {
                    NeoForge.EVENT_BUS.unregister(veto);
                    clearWorld(h);
                }
            }
        });
    }
}
