package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.TreeFixtures.floor;
import static com.cyberday1.neoenchants.test.TreeFixtures.platform;
import static com.cyberday1.neoenchants.test.TreeFixtures.scanBox;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.holder;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.common.AreaQueue;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.test.PlayerFixtures.Login;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Drive the actual server queue one tick at a time, without advancing random leaf decay or item pickup. */
final class LumberjackQueueTests {
    private static final BlockPos CUT = new BlockPos(6, 2, 6);

    private LumberjackQueueTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("lj_queue_rewards", "big", LumberjackQueueTests::rewards);
        catalog.add("lj_queue_tool_swap", "big", h -> interrupt(h, true));
        catalog.add("lj_queue_distance", "big", h -> interrupt(h, false));
        catalog.add("lj_queue_recheck", "big", LumberjackQueueTests::recheck);
        catalog.add("lj_queue_fairness", "big", LumberjackQueueTests::fairness);
        catalog.add("lj_queue_logout", "big", LumberjackQueueTests::logout);
    }

    private static int tree(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        return platform(h, 2, 2, 39, 11);
    }

    private static int remaining(GameTestHelper h, Block block) {
        return scanBox(h, new BlockPos(2, 2, 2), new BlockPos(12, 47, 12), st -> st.is(block)).size();
    }

    private static int inventory(ServerPlayer p) {
        return inv(p, Items.OAK_LOG) + inv(p, Items.OAK_LEAVES);
    }

    private static ItemStack cut(GameTestHelper h, ServerPlayer p, BlockPos at, boolean pull) {
        // Silk Touch makes each successful break worth exactly one item, including the leaves.
        ItemStack axe = tool(h, Items.DIAMOND_AXE, ModEnchantments.LUMBERJACK, 2, Enchantments.SILK_TOUCH, 1);
        if (pull) {
            axe.enchant(holder(h, ModEnchantments.ENDER_PULL), 2);
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, axe);
        p.setPos(Vec3.atCenterOf(h.absolutePos(at)));
        h.assertTrue(p.gameMode.destroyBlock(h.absolutePos(at)), "initial cut failed");
        h.assertTrue(AreaQueue.pending(p) && Sessions.current() == null, "cut did not close with a pending job");
        h.assertTrue(axe.getDamageValue() == 1 && (pull ? inventory(p) : worldItems(h)) == 1,
            "initial cut must pay and deliver just the origin");
        return axe;
    }

    private static void tick(GameTestHelper h) {
        h.assertTrue(Sessions.current() == null, "session open before queue tick");
        AreaQueue.tick(h.getLevel().getServer());
        h.assertTrue(Sessions.current() == null, "queue tick leaked a session");
    }

    private static void rewards(GameTestHelper h) {
        int logs = tree(h);
        int leaves = remaining(h, Blocks.OAK_LEAVES);
        withPlayer(h, p -> {
            ItemStack axe = cut(h, p, CUT, true);
            h.assertTrue(remaining(h, Blocks.OAK_LOG) == logs - 1 && h.getBlockState(CUT).isAir(), "cut broke extra logs");
            int ticks = 0;
            while (AreaQueue.pending(p)) {
                ticks++;
                h.assertTrue(ticks <= logs + leaves, "queue failed to finish");
                int before = inventory(p);
                tick(h);
                int added = inventory(p) - before;
                h.assertTrue(added > 0 && added <= AreaQueue.blocksPerTick(), "batch delivered " + added + " items");
                h.assertTrue(axe.getDamageValue() == (inv(p, Items.OAK_LOG) + 1) / 2, "level II wear reset between ticks");
            }
            h.assertTrue(inv(p, Items.OAK_LOG) == logs && inv(p, Items.OAK_LEAVES) == leaves && worldItems(h) == 0,
                "Ender-Pull lost or duplicated queued loot");
            h.assertTrue(remaining(h, Blocks.OAK_LOG) == 0 && remaining(h, Blocks.OAK_LEAVES) == 0, "unfinished canopy");
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    h.assertTrue(h.getBlockState(CUT.offset(x, 0, z)).is(Blocks.OAK_SAPLING), "missing stump replant");
                }
            }
        });
    }

    private static ItemStack startBatch(GameTestHelper h, ServerPlayer p) {
        ItemStack axe = cut(h, p, CUT, false);
        tick(h);
        h.assertTrue(AreaQueue.pending(p) && worldItems(h) > 1, "no in-progress batch with visible drops");
        return axe;
    }

    private static void interrupt(GameTestHelper h, boolean swap) {
        int logs = tree(h);
        withPlayer(h, p -> {
            ItemStack axe = startBatch(h, p);
            int drops = worldItems(h);
            int wear = axe.getDamageValue();
            int logsLeft = remaining(h, Blocks.OAK_LOG);
            h.assertTrue(logsLeft + world(h, Items.OAK_LOG) == logs, "unsettled log drops before cancellation");
            if (swap) {
                p.setItemInHand(InteractionHand.MAIN_HAND, axe.copy());
            } else {
                p.setPos(Vec3.atCenterOf(h.absolutePos(CUT.east(17))));
            }
            tick(h);
            h.assertTrue(!AreaQueue.pending(p), "interrupted job still queued");
            h.assertTrue(worldItems(h) == drops && remaining(h, Blocks.OAK_LOG) == logsLeft, "job ran after interruption");
            h.assertTrue(axe.getDamageValue() == wear && p.getMainHandItem().getDamageValue() == wear, "charged wear after interruption");
            clearWorld(h);
        });
    }

    private static void recheck(GameTestHelper h) {
        int logs = tree(h);
        withPlayer(h, p -> {
            ItemStack axe = cut(h, p, CUT, false);
            BlockPos changed = CUT.above(3);
            BlockPos claimed = CUT.above(4);
            BlockPos rotated = CUT.above(5);
            h.setBlock(changed, Blocks.BIRCH_LOG);
            var sideways = Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
            h.setBlock(rotated, sideways);
            try (var claim = new BlockClaim(h, claimed)) {
                int ticks = 0;
                while (AreaQueue.pending(p)) {
                    ticks++;
                    h.assertTrue(ticks <= 2048, "queue stalled at a changed or protected position");
                    tick(h);
                }
                h.assertTrue(claim.vetoed(), "claimed block never reached the break event");
            }
            h.assertTrue(h.getBlockState(changed).is(Blocks.BIRCH_LOG) && h.getBlockState(claimed).is(Blocks.OAK_LOG),
                "queue broke a replacement or ignored a claim");
            h.assertTrue(h.getBlockState(rotated) == sideways, "queue broke a reoriented log");
            h.assertTrue(remaining(h, Blocks.OAK_LOG) == 2 && world(h, Items.OAK_LOG) == logs - 3, "wrong surviving logs or drops");
            h.assertTrue(axe.getDamageValue() == (logs - 3 + 1) / 2, "skipped logs counted for wear");
            clearWorld(h);
        });
    }

    private static void fairness(GameTestHelper h) {
        int logsA = tree(h);
        int logsB = platform(h, 18, 18, 39, 10);
        withPlayer(h, a -> {
            try (var login = new Login(h)) {
                ServerPlayer b = login.player;
                cut(h, a, CUT, true);
                cut(h, b, new BlockPos(22, 2, 22), true);
                int ticks = 0;
                while (AreaQueue.pending(a) || AreaQueue.pending(b)) {
                    ticks++;
                    h.assertTrue(ticks <= 4096, "shared queue stalled");
                    int before = inventory(a) + inventory(b);
                    tick(h);
                    int x = inventory(a);
                    int y = inventory(b);
                    h.assertTrue(x + y - before <= AreaQueue.blocksPerTick(), "players exceeded the server budget");
                    if (x + y - 2 > AreaQueue.blocksPerTick()) {
                        h.assertTrue(x > 1 && y > 1, "one player monopolized the queue");
                    }
                }
                h.assertTrue(inv(a, Items.OAK_LOG) == logsA && inv(b, Items.OAK_LOG) == logsB, "jobs crossed player inventories");
                h.assertTrue(worldItems(h) == 0, "shared queue bypassed Ender-Pull");
            }
        });
    }

    private static void logout(GameTestHelper h) {
        tree(h);
        ServerPlayer p;
        int drops;
        int logsLeft;
        try (var login = new Login(h)) {
            p = login.player;
            // Force a sapling into the first batch, independent of leaf RNG, so logout has a payment to refund.
            boolean[] sent = {false};
            Consumer<BlockDropsEvent> bonus = event -> {
                if (sent[0] || event.getBreaker() != p || event.getPos().equals(h.absolutePos(CUT))) { return; }
                sent[0] = Sessions.captureItem(h.getLevel(), event.getPos(), event.getState(), new ItemStack(Items.OAK_SAPLING));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockDropsEvent.class, bonus);
            try {
                startBatch(h, p);
                h.assertTrue(sent[0] && world(h, Items.OAK_SAPLING) == 0, "sapling payment was not reserved");
                drops = worldItems(h);
                logsLeft = remaining(h, Blocks.OAK_LOG);
            } finally {
                NeoForge.EVENT_BUS.unregister(bonus);
            }
        }
        tick(h);
        h.assertTrue(world(h, Items.OAK_SAPLING) == 1 && h.getBlockState(CUT).isAir(), "interruption lost a sapling or replanted");
        h.assertTrue(!AreaQueue.pending(p) && worldItems(h) == drops + 1 && remaining(h, Blocks.OAK_LOG) == logsLeft,
            "logout left a queued job or continued felling");
        clearWorld(h);
        h.succeed();
    }
}
