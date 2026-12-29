package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.TreeFixtures.axe;
import static com.cyberday1.neoenchants.test.TreeFixtures.chop;
import static com.cyberday1.neoenchants.test.TreeFixtures.floor;
import static com.cyberday1.neoenchants.test.TreeFixtures.leaf;
import static com.cyberday1.neoenchants.test.TreeFixtures.naturalLeaf;
import static com.cyberday1.neoenchants.test.TreeFixtures.scan;
import static com.cyberday1.neoenchants.test.TreeFixtures.supported;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Tuning;
import com.cyberday1.neoenchants.test.TreeFixtures.Chop;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.slf4j.Logger;

/** Giant trunks, shared crowns and detached branches. The test datapack marks acacia wood as a giant tree. */
final class GiantTreeTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    private GiantTreeTests() {}

    private static final Block BIG = Blocks.ACACIA_WOOD;

    /** Thick trunk with root flare, four branches, a crown of natural leaves, and two loose branch ends in the crown. */
    private static void growBig(GameTestHelper h, int cx, int cz) {
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int y = 16; y <= 23; y++) {
                    h.setBlock(new BlockPos(cx + dx, y, cz + dz), Blocks.ACACIA_LEAVES.defaultBlockState()
                        .setValue(BlockStateProperties.PERSISTENT, false).setValue(BlockStateProperties.DISTANCE, 1));
                }
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) < 4) {
                    for (int y = 2; y <= 19; y++) {
                        h.setBlock(new BlockPos(cx + dx, y, cz + dz), BIG);
                    }
                }
            }
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int out = 3; out <= 5; out++) {
                for (int y = 2; y <= 7 - out; y++) {
                    h.setBlock(new BlockPos(cx, y, cz).relative(d, out), BIG);
                }
            }
            for (int out = 3; out <= 5; out++) {
                h.setBlock(new BlockPos(cx, 18, cz).relative(d, out), BIG);
            }
        }
        for (int x : new int[] {-5, -4, 4, 5}) {
            h.setBlock(new BlockPos(cx + x, 21, cz + 4), BIG);
        }
    }

    /** Over the small-tree log cap, wider than 2x2: everything from the cut up falls, loose ends too; one sapling if cut at the ground. */
    static void bigTree(GameTestHelper h, int cut) {
        floor(h, Blocks.GRASS_BLOCK);
        growBig(h, 15, 15);
        List<BlockPos> wood = scan(h, st -> st.is(BIG));
        h.assertTrue(wood.size() > Tuning.LJ_MAX_LOGS, "fixture " + wood.size());
        Set<BlockPos> crown = supported(h, wood);
        withPlayer(h, p -> {
            Chop c = chop(h, p, new BlockPos(15, cut, 17), axe(h));
            h.assertTrue("felled".equals(c.report().verdict()), c.report().verdict());
            List<BlockPos> left = scan(h, st -> st.is(BIG));
            h.assertTrue(left.equals(wood.stream().filter(b -> b.getY() < cut).toList()), "wood left: " + left.size());
            h.assertTrue(crown.size() > 500 && scan(h, TreeFixtures::naturalLeaf).stream().noneMatch(crown::contains), "leaves left");
            h.assertTrue(scan(h, st -> st.is(Blocks.ACACIA_SAPLING)).size() == (cut == 2 ? 1 : 0), "saplings " + scan(h, st -> st.is(Blocks.ACACIA_SAPLING)));
            h.assertTrue(world(h, BIG.asItem()) == wood.size() - left.size(), "dropped " + world(h, BIG.asItem()));
            h.assertTrue(p.getMainHandItem().getDamageValue() == wood.size() - left.size(), "damage " + p.getMainHandItem().getDamageValue());
            // Loot merges within each batch. The time budget and random leaf drops vary between runs.
            int expected = 0;
            for (var batch : c.run().postBatches()) {
                // This fixture drops plain vanilla items without custom components.
                var items = batch.drops().stream().map(d -> d.stack()).filter(s -> !s.isEmpty())
                    .map(s -> s.getItem()).distinct().toList();
                for (var item : items) {
                    expected += Math.ceilDiv(batch.count(item), item.getDefaultInstance().getMaxStackSize());
                }
            }
            int actual = h.getEntities(Mc.ITEM_ENTITY).size();
            h.assertTrue(actual == expected, "expected " + expected + " stacked drops across " + c.r().sessions()
                + " batches, found " + actual);
            clearWorld(h);
        });
    }

    /** A wall touching the last reachable log must protect the branch on either side of the radius. */
    static void scanEdge(GameTestHelper h) {
        BlockPos cut = new BlockPos(2, 2, 5);
        BlockPos top = cut.above(3);
        BlockPos end = top.east(Tuning.LJ_BIG_RADIUS);
        h.setBlock(cut.below(), Blocks.DIRT);
        for (int y = 1; y < 3; y++) {
            h.setBlock(cut.above(y), BIG);
        }
        for (int dx = 0; dx <= Tuning.LJ_BIG_RADIUS; dx++) {
            h.setBlock(top.east(dx), BIG);
            h.setBlock(top.east(dx).above(), leaf(false));
        }
        withPlayer(h, p -> {
            for (var obstruction : List.of(end, end.east(), end.east().south())) {
                h.setBlock(cut, BIG);
                h.setBlock(obstruction, obstruction.equals(end.east().south()) ? BIG : Blocks.STONE_BRICKS);
                var result = chop(h, p, cut, axe(h));
                h.assertTrue(result.r().pre().extra().isEmpty() && h.getBlockState(top).is(BIG),
                    "felled branch at " + obstruction + " despite " + result.report());
                h.setBlock(obstruction, obstruction.equals(end) ? BIG : Blocks.AIR);
                clearWorld(h);
            }
            h.setBlock(cut, BIG);
            var control = chop(h, p, cut, axe(h));
            h.assertTrue("felled".equals(control.report().verdict()) && h.getBlockState(end).isAir(),
                "unobstructed edge should fall: " + control.report());
            clearWorld(h);
        });
    }

    /** The center log cannot break. A placement mod also vetoes the first alternate stump. */
    static void replantFallback(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        growBig(h, 15, 15);
        BlockPos center = new BlockPos(15, 2, 15);
        withPlayer(h, p -> {
            int[] placements = {0};
            Consumer<BlockEvent.EntityPlaceEvent> vetoFirst = e -> {
                if (e.getEntity() == p && e.getPlacedBlock().is(Blocks.ACACIA_SAPLING) && ++placements[0] == 1) {
                    e.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, vetoFirst);
            try (var claim = new BlockClaim(h, center)) {
                Chop result = chop(h, p, center.south(2), axe(h));
                h.assertTrue(claim.vetoed() && h.getBlockState(center).is(BIG), "central log was not protected");
                h.assertTrue(placements[0] == 2 && scan(h, st -> st.is(Blocks.ACACIA_SAPLING)).size() == 1,
                    "did not replant a single alternate stump");
                int drops = result.r().pre().count(Items.ACACIA_SAPLING);
                h.assertTrue(world(h, Items.ACACIA_SAPLING) == Math.max(0, drops - 1), "incorrect planting payment");
            } finally {
                NeoForge.EVENT_BUS.unregister(vetoFirst);
                clearWorld(h);
            }
        });
    }

    /** Branches of two trees grown into each other: only the chopped one falls. */
    static void bigMerged(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        growBig(h, 9, 15);
        growBig(h, 20, 15);
        List<BlockPos> other = scan(h, st -> st.is(BIG)).stream().filter(b -> b.getX() >= 15).toList();
        withPlayer(h, p -> {
            Chop c = chop(h, p, new BlockPos(9, 2, 17), axe(h));
            h.assertTrue("felled".equals(c.report().verdict()), c.report().verdict());
            h.assertTrue(scan(h, st -> st.is(BIG)).equals(other), "other tree: " + scan(h, st -> st.is(BIG)).size() + " of " + other.size());
            h.assertTrue(c.report().keptLeaves() > 0, "no leaf kept for the other tree");
            clearWorld(h);
        });
    }

    /** Thirteen higher ground contacts used to rescan the full 15x15x3 base on every tier. */
    static void tiered(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        BlockPos cut = new BlockPos(15, 2, 15);
        var slab = box(8, 2, 8, 22, 4, 22);
        BlockFixtures.fill(h, slab, BIG);
        BlockFixtures.fill(h, box(15, 5, 15, 15, 44, 15), BIG);
        withPlayer(h, p -> {
            for (boolean supported : new boolean[] {false, true}) {
                h.setBlock(cut, BIG);
                for (int y = 7; y <= 43; y += 3) {
                    h.setBlock(new BlockPos(16, y - 1, 15), supported ? Blocks.DIRT : Blocks.AIR);
                    h.setBlock(new BlockPos(16, y, 15), BIG);
                }
                Chop result = chop(h, p, cut, axe(h));
                h.assertTrue(result.report().verdict().contains("from the trunk") && result.r().pre().extra().isEmpty()
                    && BlockFixtures.countIs(h, slab, BIG) == slab.size() - 1, "wide base escaped detection " + result.report());
                if (LOGGER.isInfoEnabled()) {
                    LOGGER.info("NeoEnchants 728-log base, tiered {}: {} us planning", supported, result.report().planNanos() / 1000);
                }
                clearWorld(h);
            }

            // Keep the tiers but replace the slab with two legitimate trunks joined at the top.
            BlockFixtures.fill(h, slab, Blocks.AIR);
            var left = box(15, 2, 15, 15, 44, 15);
            var right = box(25, 2, 15, 25, 44, 15);
            BlockFixtures.fill(h, left, BIG);
            BlockFixtures.fill(h, right, BIG);
            for (int y = 7; y <= 43; y += 3) {
                h.setBlock(new BlockPos(24, y - 1, 15), Blocks.DIRT);
                h.setBlock(new BlockPos(24, y, 15), BIG);
            }
            BlockFixtures.fill(h, box(16, 44, 15, 24, 44, 15), BIG);
            for (BlockPos pos : box(12, 45, 12, 28, 46, 18)) {
                h.setBlock(pos, leaf(false));
            }
            Chop result = chop(h, p, cut, axe(h));
            h.assertTrue("felled".equals(result.report().verdict()) && result.report().keptLeaves() > 0
                && BlockFixtures.countIs(h, left, BIG) == 0 && BlockFixtures.countIs(h, right, BIG) == right.size(),
                "tiered tree lost stump ownership " + result.report());
            for (int y = 7; y <= 43; y += 3) {
                h.assertTrue(!h.getBlockState(new BlockPos(16, y, 15)).is(BIG) && h.getBlockState(new BlockPos(24, y, 15)).is(BIG),
                    "incorrect tier owner at height " + y);
            }
            clearWorld(h);
        });
    }

    /** The far trunk can keep leaves alive even across eleven leaf steps. */
    static void sharedBoundary(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        withPlayer(h, p -> {
            for (int span : new int[] {10, 12}) {
                BlockPos cut = new BlockPos(5, 2, span == 10 ? 6 : 21);
                for (int y = 0; y < 4; y++) {
                    h.setBlock(cut.above(y), BIG);
                    h.setBlock(cut.east(span).above(y), Blocks.OAK_LOG);
                }
                BlockPos top = cut.above(3);
                for (int x = 1; x < span; x++) {
                    h.setBlock(top.east(x), leaf(false));
                }
                Chop c = chop(h, p, cut, axe(h));
                h.assertTrue("felled".equals(c.report().verdict()), c.report().verdict());
                for (int x = 1; x < span; x++) {
                    boolean kept = span - x <= Tuning.LJ_LEAF_REACH;
                    h.assertTrue(naturalLeaf(h.getBlockState(top.east(x))) == kept, "span " + span + " leaf " + x);
                }
                clearWorld(h);
            }
        });
    }

    static void branchChain(GameTestHelper h) {
        BlockPos cut = new BlockPos(15, 2, 15);
        h.setBlock(cut.below(), Blocks.DIRT);
        for (int y = 2; y <= 46; y++) {
            boolean wood = y <= 6 || (y - 6) % 9 == 0;
            h.setBlock(new BlockPos(15, y, 15), wood ? BIG.defaultBlockState() : leaf(false));
        }
        withPlayer(h, p -> {
            Chop c = chop(h, p, cut, axe(h));
            h.assertTrue("felled".equals(c.report().verdict()), c.report().verdict());
            h.assertTrue(c.report().logs() == 9 && c.report().leaves() == 36, "incomplete detached branches: " + c.report());
            if (LOGGER.isInfoEnabled()) {
                LOGGER.info("NeoEnchants loose branch chain: {} us planning", c.report().planNanos() / 1000);
            }
            clearWorld(h);
        });
    }

    /** 4 stem logs and a 17×17×14 crown fit the budget until a detached 7×7 branch is found. */
    static void branchBudget(GameTestHelper h) {
        BlockPos cut = new BlockPos(15, 2, 15);
        h.setBlock(cut.below(), Blocks.DIRT);
        for (int y = 0; y < 4; y++) {
            h.setBlock(cut.above(y), BIG);
        }
        for (BlockPos b : box(7, 6, 7, 23, 19, 23)) {
            h.setBlock(b, BIG);
        }
        h.setBlock(new BlockPos(15, 20, 15), leaf(false));
        for (BlockPos b : box(12, 21, 12, 18, 21, 18)) {
            h.setBlock(b, BIG);
        }
        withPlayer(h, p -> {
            Chop c = chop(h, p, cut, axe(h));
            h.assertTrue("over the log cap".equals(c.report().verdict()) && c.report().logs() == 4050,
                "over-budget branch entered the plan: " + c.report());
            h.assertTrue(c.r().pre().extra().isEmpty() && h.getBlockState(cut.above()).is(BIG)
                && h.getBlockState(new BlockPos(15, 21, 15)).is(BIG), "over-budget tree partially felled");
            clearWorld(h);
            h.setBlock(cut, BIG);
            c = chop(h, p, cut, tool(h, Items.DIAMOND_AXE, ModEnchantments.LUMBERJACK, 2));
            h.assertTrue(c.report().logs() == 4099 && c.report().verdict().startsWith("only 1 natural")
                && c.r().pre().extra().isEmpty(), "level II must admit wood and retain build protection: " + c.report());
            clearWorld(h);
        });
    }

    /** Builds of the tree's own wood. Nothing but the cut block may break. Control: build 5, the tree alone, fells. */
    static void bigBuilds(GameTestHelper h) {
        withPlayer(h, p -> {
            for (int build = 0; build < 7; build++) {
                for (BlockPos b : scan(h, st -> !st.isAir())) {
                    h.setBlock(b, Blocks.AIR);
                }
                floor(h, Blocks.GRASS_BLOCK);
                BlockPos cut = new BlockPos(15, 2, 17);
                if (build != 3 && build != 6) {
                    growBig(h, 15, 15);
                }
                List<BlockPos> made = new ArrayList<>();
                switch (build) {
                    case 0 -> made.addAll(box(17, 2, 16, 23, 5, 16)); // wall, 4 high
                    case 1 -> made.addAll(box(17, 2, 16, 23, 9, 16)); // wall, 8 high
                    case 2 -> { // room against the trunk
                        made.addAll(box(17, 2, 11, 22, 5, 16));
                        made.removeAll(box(18, 2, 12, 21, 4, 15));
                    }
                    case 3 -> { // hut on its own under player-placed leaves
                        made.addAll(box(13, 2, 15, 17, 5, 19));
                        made.removeAll(box(14, 2, 16, 16, 5, 18));
                        for (BlockPos b : box(13, 6, 15, 17, 6, 19)) {
                            h.setBlock(b, leaf(true));
                        }
                        cut = new BlockPos(15, 2, 15);
                    }
                    case 6 -> { // closed hut with a few natural leaves on top
                        made.addAll(box(13, 2, 15, 17, 6, 19));
                        made.removeAll(box(14, 2, 16, 16, 5, 18));
                        for (BlockPos b : box(14, 7, 16, 16, 7, 18)) {
                            h.setBlock(b, leaf(false));
                        }
                        cut = new BlockPos(15, 2, 15);
                    }
                    case 4 -> h.setBlock(new BlockPos(18, 3, 16), Blocks.OAK_PLANKS); // touches the roots
                    default -> {}
                }
                for (BlockPos b : made) {
                    h.setBlock(b, BIG);
                }
                int wood = scan(h, st -> st.is(BIG)).size();
                if (build == 4) {
                    h.setBlock(new BlockPos(18, 3, 15), BIG);
                }
                Chop c = chop(h, p, cut, axe(h));
                boolean felled = "felled".equals(c.report().verdict());
                h.assertTrue(felled == (build == 5), "build " + build + ": " + c.report().verdict());
                h.assertTrue(felled || c.r().pre().extra().isEmpty() && scan(h, st -> st.is(BIG)).size() == wood - 1, "build " + build + " lost blocks");
                if (LOGGER.isInfoEnabled()) {
                    LOGGER.info("NeoEnchants big tree build {}: {}", build, c.report().verdict());
                }
                clearWorld(h);
            }
        });
    }

    /** A hut of the same wood joined to the tree only by a bridge high up: the tree falls, the hut stays; chopping the hut takes one block. */
    static void bigBridge(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        growBig(h, 9, 15);
        List<BlockPos> hut = new ArrayList<>(box(22, 2, 12, 26, 6, 16));
        hut.removeAll(box(23, 2, 13, 25, 5, 15));
        for (BlockPos b : hut) {
            h.setBlock(b, BIG);
        }
        for (BlockPos b : box(11, 6, 15, 21, 6, 15)) {
            h.setBlock(b, BIG);
        }
        withPlayer(h, p -> {
            Chop c = chop(h, p, hut.get(0), axe(h));
            h.assertTrue(!"felled".equals(c.report().verdict()) && c.r().pre().extra().isEmpty(), "hut felled: " + c.report().verdict());
            h.setBlock(hut.get(0), BIG);
            c = chop(h, p, new BlockPos(9, 2, 17), axe(h));
            h.assertTrue("felled".equals(c.report().verdict()), c.report().verdict());
            for (BlockPos b : hut) {
                h.assertTrue(h.getBlockState(b).is(BIG), "hut damaged at " + b);
            }
            h.assertTrue(h.getBlockState(new BlockPos(9, 10, 15)).isAir(), "trunk still there");
            clearWorld(h);
        });
    }
}
