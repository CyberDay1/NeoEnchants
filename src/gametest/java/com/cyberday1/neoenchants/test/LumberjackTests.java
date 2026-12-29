package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.TreeFixtures.SX;
import static com.cyberday1.neoenchants.test.TreeFixtures.SY;
import static com.cyberday1.neoenchants.test.TreeFixtures.SZ;
import static com.cyberday1.neoenchants.test.TreeFixtures.axe;
import static com.cyberday1.neoenchants.test.TreeFixtures.chop;
import static com.cyberday1.neoenchants.test.TreeFixtures.floor;
import static com.cyberday1.neoenchants.test.TreeFixtures.grow;
import static com.cyberday1.neoenchants.test.TreeFixtures.leaf;
import static com.cyberday1.neoenchants.test.TreeFixtures.lowest;
import static com.cyberday1.neoenchants.test.TreeFixtures.naturalLeaf;
import static com.cyberday1.neoenchants.test.TreeFixtures.platform;
import static com.cyberday1.neoenchants.test.TreeFixtures.scan;
import static com.cyberday1.neoenchants.test.TreeFixtures.scanBox;
import static com.cyberday1.neoenchants.test.TreeFixtures.supported;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.common.AreaQueue;
import com.cyberday1.neoenchants.common.BreakSession;
import com.cyberday1.neoenchants.common.Lumberjack;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Tuning;
import com.cyberday1.neoenchants.test.TreeFixtures.Chop;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Snap;
import com.mojang.logging.LogUtils;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.slf4j.Logger;

/** Lumberjack on vanilla trees and at the log and durability limits. */
final class LumberjackTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    private LumberjackTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("lj_oak", "big", h -> tree(h, "oak", Blocks.GRASS_BLOCK, Blocks.OAK_LOG, 1, Blocks.OAK_SAPLING, false));
        catalog.add("lj_fancy_oak", "big", h -> tree(h, "fancy_oak", Blocks.GRASS_BLOCK, Blocks.OAK_LOG, 1, Blocks.OAK_SAPLING, false));
        catalog.add("lj_mega_spruce", "big", h -> tree(h, "mega_spruce", Blocks.GRASS_BLOCK, Blocks.SPRUCE_LOG, 4, Blocks.SPRUCE_SAPLING, false));
        catalog.add("lj_jungle", "big", h -> tree(h, "jungle_tree", Blocks.GRASS_BLOCK, Blocks.JUNGLE_LOG, 1, Blocks.JUNGLE_SAPLING, false));
        catalog.add("lj_mega_jungle", "big", h -> tree(h, "mega_jungle_tree", Blocks.GRASS_BLOCK, Blocks.JUNGLE_LOG, 4, Blocks.JUNGLE_SAPLING, false));
        catalog.add("lj_dark_oak_pull", "big", h -> tree(h, "dark_oak", Blocks.GRASS_BLOCK, Blocks.DARK_OAK_LOG, 4, Blocks.DARK_OAK_SAPLING, true));
        catalog.add("lj_mangrove", "big", h -> tree(h, "mangrove", Blocks.MUD, Blocks.MANGROVE_LOG, 1, Blocks.MANGROVE_PROPAGULE, false));
        catalog.add("lj_cherry", "big", h -> tree(h, "cherry", Blocks.GRASS_BLOCK, Blocks.CHERRY_LOG, 1, Blocks.CHERRY_SAPLING, false));
        catalog.add("lj_azalea", "big", h -> tree(h, "azalea_tree", Blocks.GRASS_BLOCK, Blocks.OAK_LOG, 1, null, false));
        catalog.add("lj_merged_canopy", "big", LumberjackTests::mergedCanopy);
        catalog.add("lj_borrowed_canopy", "big", TreeSaplingTests::borrowed);
        catalog.add("lj_partial_canopy", "big", TreeSaplingTests::partial);
        catalog.add("lj_vetoed_canopy", "big", TreeSaplingTests::vetoed);
        catalog.add("lj_log_house", "big", LumberjackBuildSafetyTests::logHouse);
        catalog.add("lj_tree_touching_build", "big", LumberjackBuildSafetyTests::touchingBuild);
        catalog.add("lj_grounded_post", "big", LumberjackBuildSafetyTests::groundedPost);
        catalog.add("lj_axe_wear", "mid", LumberjackTests::axeWear);
        catalog.add("lj_mining_hooks", "mid", LumberjackTests::miningHooks);
        catalog.add("lj_level_two_tree", "big", LumberjackTests::levelTwoTree);
        catalog.add("lj_level_two_wear", "mid", LumberjackTests::levelTwoWear);
        catalog.add("lj_mangrove_place_veto", "mid", LumberjackTests::mangroveVeto);
        catalog.add("lj_residual_floating_beam", "big", LumberjackBuildSafetyTests::floatingBeam);
        catalog.add("lj_over_cap_and_timing", "big", LumberjackTests::overCap);
        catalog.add("lj_big_tree", "big", h -> GiantTreeTests.bigTree(h, 2));
        catalog.add("lj_big_tree_partway", "big", h -> GiantTreeTests.bigTree(h, 6));
        catalog.add("lj_big_trees_merged", "big", GiantTreeTests::bigMerged);
        catalog.add("lj_big_tree_tiers", "big", GiantTreeTests::tiered);
        catalog.add("lj_big_shared_boundary", "big", GiantTreeTests::sharedBoundary);
        catalog.add("lj_big_scan_edge", "long", GiantTreeTests::scanEdge);
        catalog.add("lj_big_replant_fallback", "big", GiantTreeTests::replantFallback);
        catalog.add("lj_loose_branch_chain", "big", GiantTreeTests::branchChain);
        catalog.add("lj_loose_branch_budget", "big", GiantTreeTests::branchBudget);
        catalog.add("lj_big_tree_builds", "big", GiantTreeTests::bigBuilds);
        catalog.add("lj_big_tree_bridge", "big", GiantTreeTests::bigBridge);
        catalog.add("lj_worldgen_only_trunk", "big", LumberjackBuildSafetyTests::worldgenOnly);
        catalog.add("lj_itemless_species", "big", LumberjackBuildSafetyTests::itemlessSpecies);
        catalog.add("lj_sneak_smelter", "big", LumberjackTests::sneakSmelter);
    }

    private static void timing(GameTestHelper h, String name, Chop c) {
        var rep = c.report();
        int minTicks = Math.ceilDiv(rep.logs() - 1 + rep.leaves(), AreaQueue.blocksPerTick());
        h.assertTrue(c.run().ticks() >= minTicks && c.run().peakBlocks() > 0, "large tree bypassed scheduler");
        if (LOGGER.isInfoEnabled()) {
            LOGGER.info("NeoEnchants forestry {}: {} logs + {} leaves, {} us planning, {} us initial, {} turns, {} us peak turn, {} blocks peak",
                name, rep.logs(), rep.leaves(), rep.planNanos() / 1000, c.run().initialNanos() / 1000, c.run().ticks(), c.run().peakNanos() / 1000, c.run().peakBlocks());
        }
    }

    static int total(Snap s) {
        return s.drops().stream().mapToInt(d -> d.stack().getCount()).sum();
    }

    // ---------------------------------------------------------------- tests

    /**
     * One vanilla tree: chopping its lowest log fells every log and every leaf the logs kept alive, replants one
     * sapling per trunk base position (consuming dropped saplings first), wears the axe once per log (plus mangrove
     * root column) and never for leaves, and spawns exactly what the buffer held. {@code sapling} null: azalea or
     * flowering azalea.
     */
    static void tree(GameTestHelper h, String id, Block soil, Block log, int bases, Block sapling, boolean pull) {
        floor(h, soil);
        BlockPos at = new BlockPos(15, 2, 15);
        if (soil == Blocks.MUD) { // two mud layers, so mangrove roots end in mud, not stone
            for (int x = 0; x < SX; x++) {
                for (int z = 0; z < SZ; z++) {
                    h.setBlock(new BlockPos(x, 2, z), Blocks.MUD);
                }
            }
            at = at.above();
        }
        grow(h, id, at, 1);
        List<BlockPos> logs = scan(h, st -> st.is(log));
        List<BlockPos> leaves = scan(h, TreeFixtures::naturalLeaf);
        BlockPos origin = lowest(logs);
        int baseLayer = (int) logs.stream().filter(l -> l.getY() == origin.getY()).count();
        h.assertTrue(baseLayer == bases, id + ": fixture has " + baseLayer + " logs on the base layer, expected " + bases);
        withPlayer(h, p -> {
            Chop c = chop(h, p, origin, pull ? axe(h, ModEnchantments.ENDER_PULL, 1) : axe(h));
            Lumberjack.Report rep = c.report();
            h.assertTrue(rep != null && "felled".equals(rep.verdict()), id + ": not felled: " + (rep == null ? "no report" : rep.verdict()));
            if (LOGGER.isInfoEnabled()) {
                LOGGER.info("NeoEnchants lumberjack {}: {} logs, {} leaves felled, {} kept, {} bases, {} us",
                    id, rep.logs(), rep.leaves(), rep.keptLeaves(), rep.bases(), rep.nanos() / 1000);
            }
            h.assertTrue(scan(h, st -> st.is(log)).isEmpty(), id + ": logs left " + scan(h, st -> st.is(log)));
            for (BlockPos l : scan(h, TreeFixtures::naturalLeaf)) {
                h.assertTrue(h.getBlockState(l).getValue(BlockStateProperties.DISTANCE) == 7, id + ": living leaf left at " + l);
            }
            int roots = c.r().pre().count(Items.MANGROVE_ROOTS);
            h.assertTrue(c.r().pre().count(log.asItem()) == logs.size(), id + ": log items " + c.r().pre().count(log.asItem()) + " vs " + logs.size());
            h.assertTrue(p.getMainHandItem().getDamageValue() == logs.size() + roots,
                id + ": damage " + p.getMainHandItem().getDamageValue() + " for " + logs.size() + " logs + " + roots + " roots (" + rep.leaves() + " leaves free)");
            h.assertTrue(rep.leaves() >= Tuning.LJ_MIN_LEAVES && leaves.size() >= rep.leaves(), id + ": leaves " + rep.leaves());

            Predicate<BlockState> isSapling = sapling == null
                ? st -> st.is(Blocks.AZALEA) || st.is(Blocks.FLOWERING_AZALEA)
                : st -> st.is(sapling) && !(st.hasProperty(BlockStateProperties.HANGING) && st.getValue(BlockStateProperties.HANGING));
            List<BlockPos> planted = scan(h, isSapling);
            h.assertTrue(planted.size() == bases, id + ": planted " + planted.size() + ", expected " + bases);
            Item sap = h.getBlockState(planted.get(0)).getBlock().asItem();
            int dropped = c.r().pre().count(sap);
            int paid = Math.min(dropped, bases);
            h.assertTrue(c.r().post().count(sap) == dropped - paid || pull, id + ": saplings " + dropped + " -> " + c.r().post().count(sap));
            if (pull) {
                h.assertTrue(worldItems(h) == 0, id + ": items in world with Ender-Pull");
                h.assertTrue(inv(p, log.asItem()) == logs.size() && inv(p, sap) == dropped - paid, id + ": inventory logs/saplings");
            } else {
                h.assertTrue(worldItems(h) == total(c.r().post()), id + ": world items " + worldItems(h) + " vs buffer " + total(c.r().post()));
            }
            if ("oak".equals(id)) {
                // Control for "leaves are free": a leaf broken by hand with an axe does cost durability.
                h.setBlock(new BlockPos(3, 3, 3), leaf(false));
                int before = p.getMainHandItem().getDamageValue();
                breakExisting(h, p, new BlockPos(3, 3, 3), p.getMainHandItem(), null);
                h.assertTrue(p.getMainHandItem().getDamageValue() == before + 1, "control: hand-broken leaf cost no durability");
            }
            clearWorld(h);
        });
    }

    /**
     * Two oaks 4 apart with overlapping canopies. Chopping one takes its logs and only the leaves nothing else keeps
     * alive; every leaf within reach of the other tree stays, including shared ones (fixture asserts there are some).
     */
    static void mergedCanopy(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        grow(h, "oak", new BlockPos(13, 2, 15), 3);
        grow(h, "oak", new BlockPos(17, 2, 15), 7);
        List<BlockPos> a = scanBox(h, new BlockPos(13, 2, 15), new BlockPos(13, SY - 1, 15), st -> st.is(Blocks.OAK_LOG));
        List<BlockPos> b = scanBox(h, new BlockPos(17, 2, 15), new BlockPos(17, SY - 1, 15), st -> st.is(Blocks.OAK_LOG));
        h.assertTrue(scan(h, st -> st.is(Blocks.OAK_LOG)).size() == a.size() + b.size(), "fixture: logs off the trunks");
        Set<BlockPos> supA = supported(h, a);
        Set<BlockPos> supB = supported(h, b);
        Set<BlockPos> shared = new HashSet<>(supA);
        shared.retainAll(supB);
        h.assertTrue(!shared.isEmpty(), "fixture: canopies don't overlap");
        withPlayer(h, p -> {
            Chop c = chop(h, p, a.get(0), axe(h));
            h.assertTrue("felled".equals(c.report().verdict()), "tree A not felled: " + c.report().verdict());
            for (BlockPos l : a) {
                h.assertTrue(!h.getBlockState(l).is(Blocks.OAK_LOG), "A log left at " + l);
            }
            for (BlockPos l : b) {
                h.assertTrue(h.getBlockState(l).is(Blocks.OAK_LOG), "B log felled at " + l);
            }
            for (BlockPos l : supB) {
                h.assertTrue(naturalLeaf(h.getBlockState(l)), "leaf kept alive by B felled at " + l);
            }
            for (BlockPos l : supA) {
                if (!supB.contains(l)) {
                    h.assertTrue(!naturalLeaf(h.getBlockState(l)), "A-only leaf left at " + l);
                }
            }
            h.assertTrue(c.report().keptLeaves() >= shared.size(), "kept " + c.report().keptLeaves() + " < shared " + shared.size());
            if (LOGGER.isInfoEnabled()) {
                LOGGER.info("NeoEnchants lumberjack merged canopy: {} shared leaves kept, {} felled", shared.size(), c.report().leaves());
            }
            clearWorld(h);
        });
    }

    private static BlockPos smallOak(GameTestHelper h) {
        BlockPos cut = new BlockPos(5, 2, 5);
        h.setBlock(cut.below(), Blocks.DIRT);
        for (int y = 0; y < 3; y++) {
            h.setBlock(cut.above(y), Blocks.OAK_LOG);
        }
        for (BlockPos l : box(4, 5, 4, 6, 5, 6)) {
            h.setBlock(l, leaf(false));
        }
        return cut;
    }

    static void axeWear(GameTestHelper h) {
        withPlayer(h, p -> {
            for (int left : new int[] {6, 7}) {
                BlockPos cut = smallOak(h);
                ItemStack axe = BlockFixtures.withWear(axe(h), 2);
                axe.setDamageValue(axe.getMaxDamage() - left);
                Chop c = chop(h, p, cut, axe);
                boolean enough = left == 7;
                h.assertTrue("felled".equals(c.report().verdict()) == enough, "wear precheck: " + c.report().verdict());
                h.assertTrue(c.r().pre().extra().size() == (enough ? 11 : 0), "partial fell");
                h.assertTrue(!axe.isEmpty() && axe.getMaxDamage() - axe.getDamageValue() == (enough ? 1 : 4), "incorrect axe damage");
                clearWorld(h);
            }
        });
    }

    /** Three logs, nine free leaves, and at level II a free middle log. All twelve run the item hook. */
    static void miningHooks(GameTestHelper h) {
        withPlayer(h, p -> {
            for (int rank : new int[] {1, 2}) {
                ItemStack axe = CountingAxe.stack();
                axe.enchant(EnchantmentFixtures.holder(h, ModEnchantments.LUMBERJACK), rank);
                ItemStack spare = axe.copy();
                p.setItemInHand(InteractionHand.OFF_HAND, spare);
                int before = p.getStats().getValue(Stats.ITEM_USED, axe.getItem());
                Chop c = chop(h, p, smallOak(h), axe);
                String label = "Lumberjack " + rank + ": ";
                h.assertTrue(c.r().pre().extra().size() == 11 && c.r().pre().count(Items.OAK_LOG) == 3,
                    label + "expected all three logs and nine leaves");
                h.assertTrue(CountingAxe.calls(axe) == 12, label + "mineBlock calls " + CountingAxe.calls(axe));
                int uses = p.getStats().getValue(Stats.ITEM_USED, axe.getItem()) - before;
                h.assertTrue(uses == 12, label + "item uses " + uses);
                h.assertTrue(axe.getDamageValue() == (rank == 1 ? 3 : 2), label + "main-hand wear " + axe.getDamageValue());
                h.assertTrue(spare.getDamageValue() == 12, label + "offhand wear during callbacks " + spare.getDamageValue());
                clearWorld(h);
            }
        });
    }

    /** Three logs and a root. The final root and every leaf are free even with only one point left. */
    static void levelTwoWear(GameTestHelper h) {
        BlockPos cut = new BlockPos(5, 3, 5);
        h.setBlock(cut.below(2), Blocks.MUD);
        withPlayer(h, p -> {
            for (int left : new int[] {4, 5}) {
                h.setBlock(cut.below(), Blocks.MANGROVE_ROOTS);
                for (int y = 0; y < 3; y++) {
                    h.setBlock(cut.above(y), Blocks.MANGROVE_LOG);
                }
                for (BlockPos l : box(4, 6, 4, 6, 6, 6)) {
                    h.setBlock(l, Blocks.MANGROVE_LEAVES.defaultBlockState()
                        .setValue(BlockStateProperties.PERSISTENT, false).setValue(BlockStateProperties.DISTANCE, 1));
                }
                ItemStack axe = BlockFixtures.withWear(tool(h, Items.DIAMOND_AXE, ModEnchantments.LUMBERJACK, 2), 2);
                axe.setDamageValue(axe.getMaxDamage() - left);
                Chop c = chop(h, p, cut, axe);
                boolean enough = left == 5;
                h.assertTrue("felled".equals(c.report().verdict()) == enough, "level II wear precheck: " + c.report().verdict());
                h.assertTrue(c.r().pre().extra().size() == (enough ? 12 : 0), "partial level II fell");
                h.assertTrue(c.r().pre().count(Items.MANGROVE_ROOTS) == (enough ? 1 : 0), "root skipped or taken early");
                h.assertTrue(!axe.isEmpty() && axe.getMaxDamage() - axe.getDamageValue() == (enough ? 1 : 2), "incorrect level II damage");
                clearWorld(h);
            }
        });
    }

    static void mangroveVeto(GameTestHelper h) {
        BlockPos site = new BlockPos(5, 2, 5);
        BlockPos cut = site.above(2);
        h.setBlock(site.below(), Blocks.MUD);
        h.setBlock(site, Blocks.WATER);
        h.setBlock(site.above(), Blocks.MANGROVE_ROOTS);
        h.setBlock(cut, Blocks.MANGROVE_LOG);
        h.setBlock(cut.above(), Blocks.MANGROVE_LOG);
        for (BlockPos l : box(4, 6, 4, 6, 6, 6)) {
            h.setBlock(l, Blocks.MANGROVE_LEAVES.defaultBlockState()
                .setValue(BlockStateProperties.PERSISTENT, false).setValue(BlockStateProperties.DISTANCE, 1));
        }
        withPlayer(h, p -> {
            int[] events = {0};
            Consumer<BlockEvent.EntityPlaceEvent> veto = e -> {
                if (e.getEntity() != p || !e.getPos().equals(h.absolutePos(site))) { return; }
                h.assertTrue(e.getPlacedBlock().is(Blocks.MANGROVE_PROPAGULE), "wrong plant at site");
                events[0]++;
                e.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, veto);
            try {
                Result r = breakExisting(h, p, cut, axe(h), s -> s.drops.add(
                    new BreakSession.Drop(s.origin, s.originState, new ItemStack(Items.MANGROVE_PROPAGULE))));
                h.assertTrue(events[0] == 1 && h.getBlockState(site).is(Blocks.WATER), "veto failed to restore water, events " + events[0]);
                h.assertTrue(r.pre().count(Items.MANGROVE_PROPAGULE) == r.post().count(Items.MANGROVE_PROPAGULE), "veto spent propagule");
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            clearWorld(h);
        });
    }

    /**
     * 277 logs (over the 256 cap): only the cut log breaks, nothing else. Control and timing: exactly 256 logs with
     * about a thousand leaves fells completely over multiple ticks.
     */
    static void overCap(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        int over = platform(h, 2, 2, 39, 11);
        int max = platform(h, 18, 18, 39, 10);
        h.assertTrue(over > Tuning.LJ_MAX_LOGS && max == Tuning.LJ_MAX_LOGS, "fixture logs " + over + " / " + max);
        withPlayer(h, p -> {
            Chop c = chop(h, p, new BlockPos(6, 2, 6), axe(h));
            h.assertTrue("over the log cap".equals(c.report().verdict()) && c.r().pre().extra().isEmpty(), "over cap: " + c.report().verdict());
            h.assertTrue(scanBox(h, new BlockPos(2, 2, 2), new BlockPos(12, SY - 1, 12), st -> st.is(Blocks.OAK_LOG)).size() == over - 1, "over-cap tree lost logs");
            clearWorld(h);
            Chop m = chop(h, p, new BlockPos(22, 2, 22), axe(h));
            h.assertTrue("felled".equals(m.report().verdict()), "256-log tree: " + m.report().verdict());
            h.assertTrue(scanBox(h, new BlockPos(18, 2, 18), new BlockPos(27, SY - 1, 27), st -> st.is(Blocks.OAK_LOG)).isEmpty(), "256-log tree not cleared");
            timing(h, "I", m);
            clearWorld(h);
        });
    }

    /** Over both ordinary level I caps. An odd log count rounds up, including the original cut. */
    static void levelTwoTree(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        int count = platform(h, 2, 2, 39, 11);
        BlockPos cut = new BlockPos(6, 2, 6);
        withPlayer(h, p -> {
            Chop c = chop(h, p, cut, axe(h));
            h.assertTrue("over the log cap".equals(c.report().verdict()) && c.r().pre().extra().isEmpty(), "level I took a large tree");
            clearWorld(h);
            h.setBlock(cut, Blocks.OAK_LOG);
            ItemStack axe = tool(h, Items.DIAMOND_AXE, ModEnchantments.LUMBERJACK, 2);
            c = chop(h, p, cut, axe);
            timing(h, "II", c);
            h.assertTrue("felled".equals(c.report().verdict()), "level II rejected larger tree: " + c.report().verdict());
            h.assertTrue(c.report().leaves() > Tuning.LJ_MAX_LEAVES && c.r().pre().count(Items.OAK_LOG) == count, "incomplete large tree");
            h.assertTrue(axe.getDamageValue() == (count + 1) / 2, "level II wear " + axe.getDamageValue());
            clearWorld(h);
            int over = platform(h, 2, 2, 39, 19);
            h.assertTrue(over > Tuning.LJ_MAX_LOGS * Tuning.LJ_LEVEL_TWO_SIZE, "fixture under level II cap");
            BlockPos trunk = new BlockPos(10, 2, 10);
            c = chop(h, p, trunk, axe);
            h.assertTrue("over the log cap".equals(c.report().verdict()) && c.r().pre().extra().isEmpty(), "level II ignored cap");
            clearWorld(h);
            h.setBlock(trunk, Blocks.OAK_LOG);
            c = chop(h, p, trunk, tool(h, Items.DIAMOND_AXE, ModEnchantments.LUMBERJACK, 10));
            h.assertTrue("over the log cap".equals(c.report().verdict()) && c.r().pre().extra().isEmpty(), "raw level X bypassed the tree cap");
            clearWorld(h);
        });
    }

    /** Sneaking: only the cut log, and Smelter still turns it into charcoal. Control: standing up fells the same tree, all logs as charcoal. */
    static void sneakSmelter(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        BlockPos a = new BlockPos(8, 2, 15);
        BlockPos b = new BlockPos(22, 2, 15);
        grow(h, "fancy_oak", a, 5);
        grow(h, "fancy_oak", b, 5);
        withPlayer(h, p -> {
            p.setShiftKeyDown(true);
            Chop s;
            try {
                s = chop(h, p, a, axe(h, ModEnchantments.SMELTER, 1));
            } finally {
                p.setShiftKeyDown(false);
            }
            h.assertTrue(s.report() == null && s.r().pre().extra().isEmpty(), "sneaking ran Lumberjack");
            h.assertTrue(world(h, Items.CHARCOAL) == 1 && world(h, Items.OAK_LOG) == 0 && h.getBlockState(a.above()).is(Blocks.OAK_LOG), "sneak break");
            clearWorld(h);
            List<BlockPos> logs = scanBox(h, new BlockPos(16, 2, 0), new BlockPos(SX - 1, SY - 1, SZ - 1), st -> st.is(Blocks.OAK_LOG));
            Chop c = chop(h, p, b, axe(h, ModEnchantments.SMELTER, 1));
            h.assertTrue("felled".equals(c.report().verdict()), "standing: " + c.report().verdict());
            h.assertTrue(world(h, Items.CHARCOAL) == logs.size() && world(h, Items.OAK_LOG) == 0, "charcoal " + world(h, Items.CHARCOAL) + " for " + logs.size() + " logs");
            h.assertTrue(world(h, Items.OAK_SAPLING) + 1 >= c.r().pre().count(Items.OAK_SAPLING), "saplings were smelted");
            clearWorld(h);
        });
    }
}
