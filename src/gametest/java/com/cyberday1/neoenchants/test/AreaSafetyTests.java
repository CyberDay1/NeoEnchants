package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.HARVESTER;
import static com.cyberday1.neoenchants.common.ModEnchantments.VEIN_MINE;
import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.BlockFixtures.countIs;
import static com.cyberday1.neoenchants.test.BlockFixtures.fill;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.measureArea;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.HarvesterTests.plantField;
import static com.cyberday1.neoenchants.test.HarvesterTests.wheat;
import static com.cyberday1.neoenchants.test.PlayerFixtures.hold;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;

import com.cyberday1.neoenchants.common.AreaQueue;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.test.neoforge.NeoEnchantsTestMod;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Real server hooks may change an area plan even between validation and vanilla's removal. */
final class AreaSafetyTests {
    private enum Change { DIMENSION, REPLACE, SWAP, RANK, CANCEL, BREAK_EVENT, LATE_DENIAL, LATE_SWAP }

    private AreaSafetyTests() {}

    static void register(GameTestCatalog catalog) {
        for (boolean queued : List.of(false, true)) {
            String suffix = queued ? "_queued" : "_instant";
            for (Change change : Change.values()) {
                catalog.add("budget_guard_" + change.name().toLowerCase(Locale.ROOT) + suffix, "big",
                    h -> callback(h, queued, change, NeoEnchantsTestMod.breakEvent()));
            }
            catalog.add("budget_denied_harvest" + suffix, "big", h -> denied(h, queued));
        }
        catalog.add("budget_origin_change", "big", AreaSafetyTests::originChange);
        catalog.add("budget_planning_vein", "big", h -> planning(h, false, false));
        catalog.add("budget_planning_queued", "big", h -> planning(h, true, false));
        catalog.add("budget_planning_tunnel", "big", h -> planning(h, false, true));
        catalog.add("budget_precision", "big", AreaSafetyTests::precision);
        catalog.add("budget_creative", "mid", AreaSafetyTests::creative);
    }

    /** On the second candidate's first check, replace the first with a different eligible variant. */
    private static void planning(GameTestHelper h, boolean queued, boolean tunnel) {
        withPlayer(h, p -> {
            var at = new BlockPos(10, 4, 10);
            var origin = h.absolutePos(at);
            var field = queued ? box(5, 4, 5, 16, 4, 16) : List.of(at, at.west(), at.east());
            fill(h, field, tunnel ? Blocks.STONE : Blocks.IRON_ORE);
            var replacement = tunnel ? Blocks.ANDESITE : Blocks.DEEPSLATE_IRON_ORE;
            var pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10);
            hold(p, pick);
            p.setPos(Vec3.atBottomCenterOf(origin.north(2).below()));
            p.setYRot(0);
            p.setXRot(0);
            BlockPos[] first = {null};
            boolean[] changed = {false};
            Consumer<PlayerEvent.HarvestCheck> alter = e -> {
                if (e.getEntity() != p || e.getPos() == null || e.getPos().equals(origin) || changed[0]) { return; }
                if (first[0] == null) { first[0] = e.getPos().immutable(); }
                else if (!first[0].equals(e.getPos())) {
                    changed[0] = true;
                    h.getLevel().setBlockAndUpdate(first[0], replacement.defaultBlockState());
                }
            };
            NeoForge.EVENT_BUS.addListener(PlayerEvent.HarvestCheck.class, alter);
            try {
                h.assertTrue(p.gameMode.destroyBlock(origin) && AreaQueue.pending(p) == queued, "wrong planning path");
                AreaQueueTests.drain(h, p);
                h.assertTrue(changed[0] && h.getLevel().getBlockState(first[0]).is(replacement)
                    && pick.getDamageValue() == field.size() - 1, "replaced candidate was mined, wear " + pick.getDamageValue());
            } finally {
                NeoForge.EVENT_BUS.unregister(alter);
                clearWorld(h);
            }
        });
    }

    private static <E extends BlockEvent> void callback(GameTestHelper h, boolean queued, Change change, Class<E> eventType) {
        withPlayer(h, p -> {
            var level = h.getLevel();
            var nether = level.getServer().getLevel(Level.NETHER);
            // Pick a Y that exists in both dimensions, even in a high-altitude test world.
            int y = change == Change.DIMENSION ? 72 - h.absolutePos(BlockPos.ZERO).getY() : 3;
            var at = new BlockPos(10, y, 10);
            var origin = h.absolutePos(at);
            var first = h.absolutePos(at.west()); // nearest-first tie breaker is X before Z
            var vein = queued ? box(5, y, 5, 16, y, 16) : List.of(at, at.west());
            fill(h, vein, Blocks.IRON_ORE);
            var pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10);
            var replacement = pick.copy();
            hold(p, pick);
            p.setPos(Vec3.atCenterOf(origin));
            var previous = change == Change.DIMENSION ? nether.getBlockState(first) : null;
            boolean[] entered = {false};
            boolean[] changed = {false};
            int[] checks = {0};
            Consumer<E> breaking = event -> {
                if (event.getLevel() != level || !first.equals(event.getPos())) { return; }
                entered[0] = true;
                if (change == Change.BREAK_EVENT) {
                    level.setBlockAndUpdate(first, Blocks.GOLD_BLOCK.defaultBlockState());
                    changed[0] = true;
                }
            };
            Consumer<PlayerEvent.HarvestCheck> harvest = event -> {
                if (event.getEntity() != p || !first.equals(event.getPos()) || changed[0]) { return; }
                // First check selects the ore. The second runs just before destroyBlock. A late
                // callback waits for the harvest decision inside destroyBlock after the break event.
                boolean late = change == Change.LATE_DENIAL || change == Change.LATE_SWAP;
                if (late ? !entered[0] : ++checks[0] != 2) { return; }
                switch (change) {
                    case DIMENSION -> {
                        PlayerFixtures.travelTo(p, nether, new BlockPos(first.getX(), 80, first.getZ()));
                        nether.setBlockAndUpdate(first, Blocks.GOLD_BLOCK.defaultBlockState());
                    }
                    case REPLACE -> level.setBlockAndUpdate(first, Blocks.GOLD_BLOCK.defaultBlockState());
                    case SWAP, LATE_SWAP -> hold(p, replacement);
                    case RANK -> pick.remove(DataComponents.ENCHANTMENTS);
                    case CANCEL -> AreaQueue.cancel(p);
                    case LATE_DENIAL -> event.setCanHarvest(false);
                    case BREAK_EVENT -> { return; }
                }
                changed[0] = true;
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, eventType, breaking);
            NeoForge.EVENT_BUS.addListener(PlayerEvent.HarvestCheck.class, harvest);
            try {
                h.assertTrue(p.gameMode.destroyBlock(origin), "original cut rejected");
                h.assertTrue(AreaQueue.pending(p) == queued, "unexpected scheduling path for " + change);
                AreaQueueTests.drain(h, p);
                h.assertTrue(changed[0] && Sessions.current() == null, "callback missed or session leaked for " + change);
                boolean swappedBlock = change == Change.REPLACE || change == Change.BREAK_EVENT;
                h.assertTrue(level.getBlockState(first).is(swappedBlock ? Blocks.GOLD_BLOCK : Blocks.IRON_ORE),
                    "invalidated target destroyed after " + change);
                if (change == Change.DIMENSION) {
                    h.assertTrue(p.level() == nether && nether.getBlockState(first).is(Blocks.GOLD_BLOCK),
                        "redirected break into the destination dimension");
                }
                // A local veto skips only that cell. A player change or cancellation ends the job.
                int paid = swappedBlock || change == Change.LATE_DENIAL ? vein.size() - 1 : 1;
                h.assertTrue(pick.getDamageValue() == paid && replacement.getDamageValue() == 0
                    && countIs(h, vein, Blocks.IRON_ORE) == vein.size() - paid - (swappedBlock ? 1 : 0),
                    "wrong remaining ore or charged a stale tool after " + change);
            } finally {
                NeoForge.EVENT_BUS.unregister(harvest);
                NeoForge.EVENT_BUS.unregister(breaking);
                if (previous != null) { nether.setBlockAndUpdate(first, previous); }
                AreaQueue.cancel(p);
                clearWorld(h);
            }
        });
    }

    private static void originChange(GameTestHelper h) {
        var row = box(7, 3, 7, 14, 3, 7);
        var origin = h.absolutePos(row.getFirst());
        withPlayer(h, p -> {
            for (int scenario = 0; scenario < 3; scenario++) {
                boolean move = scenario == 0;
                boolean mode = scenario == 1;
                fill(h, row, Blocks.IRON_ORE);
                var pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 1);
                hold(p, pick);
                var distant = Vec3.atCenterOf(origin.south(20));
                // Control: extended reach accepted by the original cut remains valid if the player stays put.
                p.setPos(move || mode ? Vec3.atCenterOf(origin) : distant);
                Consumer<BlockDropsEvent> alter = event -> {
                    if (event.getBreaker() != p || !origin.equals(event.getPos())) { return; }
                    if (move) { p.setPos(distant); }
                    if (mode) { p.setGameMode(GameType.CREATIVE); }
                };
                NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, alter);
                try {
                    h.assertTrue(p.gameMode.destroyBlock(origin), "origin cut failed");
                    int paid = move || mode ? 1 : row.size();
                    h.assertTrue(countIs(h, row, Blocks.IRON_ORE) == row.size() - paid && pick.getDamageValue() == paid
                        && world(h, Items.RAW_IRON) == paid, "did not preserve pre-callback context " + scenario);
                } finally {
                    NeoForge.EVENT_BUS.unregister(alter);
                    p.setGameMode(GameType.SURVIVAL);
                    clearWorld(h);
                }
            }
        });
    }

    private static BlockPos tree(GameTestHelper h, boolean large) {
        var trunk = new BlockPos(6, 3, 6);
        h.setBlock(trunk.below(2), Blocks.MUD);
        h.setBlock(trunk.below(), Blocks.MANGROVE_ROOTS);
        for (int y = 0; y < 3; y++) { h.setBlock(trunk.above(y), Blocks.MANGROVE_LOG); }
        int r = large ? 4 : 1;
        var leaves = Blocks.MANGROVE_LEAVES.defaultBlockState()
            .setValue(BlockStateProperties.PERSISTENT, false).setValue(BlockStateProperties.DISTANCE, 1);
        for (var pos : box(6 - r, 6, 6 - r, 6 + r, large ? 10 : 6, 6 + r)) { h.setBlock(pos, leaves); }
        return trunk;
    }

    private static void denied(GameTestHelper h, boolean queued) {
        var trunk = tree(h, queued);
        var field = queued ? box(14, 2, 14, 25, 2, 23) : box(14, 2, 14, 16, 2, 14);
        plantField(h, field, c -> wheat(7));
        var denied = List.of(trunk.above(), trunk.below(), trunk.above(3), field.get(1));
        var positions = denied.stream().map(h::absolutePos).toList();
        withPlayer(h, p -> {
            Consumer<PlayerEvent.HarvestCheck> veto = event -> {
                if (event.getEntity() == p && positions.contains(event.getPos())) { event.setCanHarvest(false); }
            };
            NeoForge.EVENT_BUS.addListener(PlayerEvent.HarvestCheck.class, veto);
            try {
                var axe = TreeFixtures.axe(h);
                var fell = measureArea(h, p, trunk, axe);
                var harvest = measureArea(h, p, field.getFirst(), tool(h, Items.DIAMOND_HOE, HARVESTER, 1));
                h.assertTrue((fell.ticks() > 0) == queued && (harvest.ticks() > 0) == queued, "wrong harvest scheduling path");
                h.assertTrue(h.getBlockState(trunk.above()).is(Blocks.MANGROVE_LOG)
                    && h.getBlockState(trunk.below()).is(Blocks.MANGROVE_ROOTS)
                    && h.getBlockState(trunk.above(3)).is(Blocks.MANGROVE_LEAVES)
                    && h.getBlockState(field.get(1)) == wheat(7), "harvest denial did not preserve the target");
                h.assertTrue(axe.getDamageValue() == 2 && world(h, Items.MANGROVE_LOG) == 2
                    && world(h, Items.WHEAT) == field.size() - 1 && h.getBlockState(field.getLast()) == wheat(0),
                    "unrelated targets or payments lost after a harvest denial");
                for (var pos : positions) {
                    h.assertTrue(!fell.result().pre().extra().contains(pos) && !harvest.result().pre().extra().contains(pos),
                        "denied block recorded as a successful cut");
                }
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
                clearWorld(h);
            }
        });
    }

    private static void precision(GameTestHelper h) {
        var vein = box(14, 2, 14, 25, 2, 25);
        var at = vein.getFirst();
        var trunk = tree(h, false);
        withPlayer(h, p -> {
            fill(h, vein, Blocks.IRON_ORE);
            var pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10);
            p.setPos(Vec3.atCenterOf(h.absolutePos(at)));
            hold(p, pick);
            h.assertTrue(p.gameMode.destroyBlock(h.absolutePos(at)) && AreaQueue.pending(p), "expected queued vein");
            ShapeSetting.precision(p, true);
            h.assertTrue(!AreaQueue.pending(p) && pick.getDamageValue() == 1, "precision failed to stop pending work");
            h.setBlock(at, Blocks.IRON_ORE);
            var ore = measureArea(h, p, at, pick);
            fill(h, vein, Blocks.DIRT);
            var dirt = measureArea(h, p, at, tool(h, Items.DIAMOND_SHOVEL, VEIN_MINE, 10));
            var logs = measureArea(h, p, trunk, TreeFixtures.axe(h));
            // Use an open plot. Replacing the ore and dirt in the same tick can leave
            // skylight at zero long enough for vanilla to uproot wheat before the cut.
            var field = box(1, 2, 14, 12, 2, 25);
            plantField(h, field, c -> wheat(7));
            h.assertTrue(field.stream().allMatch(c -> h.getBlockState(c) == wheat(7)), "incomplete precision field");
            var crop = field.getFirst();
            var crops = measureArea(h, p, crop, tool(h, Items.DIAMOND_HOE, HARVESTER, 1));
            for (var cut : List.of(ore, dirt, logs, crops)) {
                h.assertTrue(cut.result().broke() && cut.ticks() == 0 && cut.result().pre().extra().isEmpty(),
                    "precision chained or failed the original cut");
            }
            h.assertTrue(h.getBlockState(crop) == wheat(0)
                && field.stream().skip(1).allMatch(c -> h.getBlockState(c) == wheat(7)),
                "precision must retain only the cut crop's paid replant");
            HarvesterTests.assertOneSeedEach(h, crops.result(), List.of(h.absolutePos(crop)), Items.WHEAT_SEEDS);
            clearWorld(h);
        });
    }

    private static void creative(GameTestHelper h) {
        var trunk = tree(h, false);
        var field = box(2, 2, 2, 4, 2, 2);
        plantField(h, field, c -> wheat(7));
        withPlayer(h, p -> {
            p.setGameMode(GameType.CREATIVE);
            var axe = TreeFixtures.axe(h);
            var logs = measureArea(h, p, trunk, axe);
            var crops = measureArea(h, p, field.getFirst(), tool(h, Items.DIAMOND_HOE, HARVESTER, 1));
            h.assertTrue(logs.result().pre().extra().contains(h.absolutePos(trunk.above()))
                && crops.result().pre().extra().size() == 2 && axe.getDamageValue() == 0
                && world(h, Items.WHEAT) == 0 && world(h, Items.MANGROVE_LOG) == 0, "creative area semantics changed");
            clearWorld(h);
        });
    }
}
