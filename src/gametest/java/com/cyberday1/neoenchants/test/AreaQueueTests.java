package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.ENDER_PULL;
import static com.cyberday1.neoenchants.common.ModEnchantments.HARVESTER;
import static com.cyberday1.neoenchants.common.ModEnchantments.LUMBERJACK;
import static com.cyberday1.neoenchants.common.ModEnchantments.SMELTER;
import static com.cyberday1.neoenchants.common.ModEnchantments.VEIN_MINE;
import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.BlockFixtures.countIs;
import static com.cyberday1.neoenchants.test.BlockFixtures.fill;
import static com.cyberday1.neoenchants.test.HarvesterTests.plantField;
import static com.cyberday1.neoenchants.test.HarvesterTests.wheat;
import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.measureArea;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.common.AreaQueue;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.cyberday1.neoenchants.test.PlayerFixtures.Login;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.BatchRun;
import com.cyberday1.neoenchants.test.neoforge.NeoEnchantsTestMod;
import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.slf4j.Logger;

/** The default pass uses 96 / 3 ms. A second pass uses an actual server config with 32 / 2.5 ms. */
final class AreaQueueTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final List<BlockPos> ORE = box(18, 2, 1, 29, 2, 12);
    private static final List<BlockPos> FIELD = box(14, 2, 14, 29, 2, 29);

    private AreaQueueTests() {}

    static void register(GameTestCatalog catalog) {
        AreaSafetyTests.register(catalog);
        catalog.add("budget_threshold", "big", AreaQueueTests::threshold);
        catalog.add("budget_mining", "big", AreaQueueTests::mining);
        catalog.add("budget_player_placement", "big", AreaQueueTests::replacement);
        catalog.add("budget_connection_closed", "big", AreaQueueTests::closedConnection);
        catalog.add("budget_teleport", "big", h -> teleport(h, true));
        catalog.add("budget_teleport_instant", "big", h -> teleport(h, false));
        catalog.add("budget_veto_attempts", "big", AreaQueueTests::vetoAttempts);
        catalog.add("budget_server_tick", "big", GameTestCatalog.Environment.NATURAL_TICK, AreaQueueTests::serverTick);
        catalog.add("budget_field", "big", AreaQueueTests::field);
        catalog.add("budget_manual_crop", "big", AreaQueueTests::manualCrop);
        catalog.add("budget_switch", "big", AreaQueueTests::switchTool);
        catalog.add("budget_tunnel", "big", AreaQueueTests::tunnel);
        catalog.add("budget_harvest_check", "mid", AreaQueueTests::harvestCheck);
        catalog.add("budget_sharing", "big", AreaQueueTests::sharing);
        catalog.add("budget_deadline", "big", AreaQueueTests::deadline);
    }

    private static void cut(GameTestHelper h, ServerPlayer p, BlockPos at, ItemStack tool) {
        p.setPos(Vec3.atCenterOf(h.absolutePos(at)));
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        h.assertTrue(p.gameMode.destroyBlock(h.absolutePos(at)), "cut rejected");
        h.assertTrue(AreaQueue.pending(p) && Sessions.current() == null, "missing deferred plan");
    }

    static void drain(GameTestHelper h, ServerPlayer p) {
        int turns = 0;
        while (AreaQueue.pending(p)) {
            turns++;
            h.assertTrue(turns <= 1024, "job stalled");
            AreaQueue.tick(h.getLevel().getServer());
            h.assertTrue(Sessions.current() == null, "leaked capture");
        }
    }

    private static void threshold(GameTestHelper h) {
        boolean custom = "true".equals(System.getenv("NEOENCHANTS_CUSTOM_BUDGET"));
        int limit = custom ? 32 : 96;
        h.assertTrue(AreaQueue.blocksPerTick() == limit && AreaQueue.timeBudgetNanos() == (custom ? 2500000L : 3000000L),
            "wrong effective startup budget");
        if (LOGGER.isInfoEnabled()) {
            LOGGER.info("NeoEnchants shared budget: {} blocks, {} ns", limit, AreaQueue.timeBudgetNanos());
        }
        withPlayer(h, p -> {
            for (int n : new int[] {limit, limit + 1}) {
                fill(h, ORE.subList(0, n), Blocks.IRON_ORE);
                BatchRun run = measureArea(h, p, ORE.getFirst(), tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10));
                h.assertTrue((run.ticks() == 0) == (n == limit), "wrong immediate threshold " + n);
                h.assertTrue(world(h, Items.RAW_IRON) == n && p.getMainHandItem().getDamageValue() == n,
                    "wrong ore or wear at threshold " + n);
                clearWorld(h);
            }
        });
    }

    private static void mining(GameTestHelper h) {
        fill(h, ORE, Blocks.IRON_ORE);
        withPlayer(h, p -> {
            ItemStack tool = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10, SMELTER, 1, ENDER_PULL, 1);
            cut(h, p, ORE.getFirst(), tool);
            h.assertTrue(inv(p, Items.IRON_INGOT) == 1 && tool.getDamageValue() == 1, "cut did extra work");
            // Both variants match the vein tag, but this replacement was not planned.
            h.setBlock(ORE.get(1), Blocks.DEEPSLATE_IRON_ORE);
            try (var claim = new BlockClaim(h, ORE.get(2))) {
                drain(h, p);
                h.assertTrue(claim.vetoed(), "claimed block never reached the break event");
            }
            h.assertTrue(h.getBlockState(ORE.get(1)).is(Blocks.DEEPSLATE_IRON_ORE)
                && h.getBlockState(ORE.get(2)).is(Blocks.IRON_ORE), "replacement or claimed ore taken");
            h.assertTrue(inv(p, Items.IRON_INGOT) == 142 && tool.getDamageValue() == 142 && worldItems(h) == 0,
                "smelting, wear or pickup changed across turns");
            clearWorld(h);
        });
    }

    /** A second player replaces queued ore with the exact same state using the normal block item. */
    private static void replacement(GameTestHelper h) {
        fill(h, ORE, Blocks.IRON_ORE);
        try (var mining = new Login(h); var building = new Login(h)) {
            var pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10);
            cut(h, mining.player, ORE.getFirst(), pick);
            var pos = ORE.get(1);
            var initial = h.getBlockState(pos);
            h.setBlock(pos, Blocks.AIR);
            h.setBlock(pos.below(), Blocks.STONE);
            var base = h.absolutePos(pos.below());
            var builder = building.player;
            builder.setPos(Vec3.atBottomCenterOf(base.west(2).above()));
            var item = new ItemStack(Items.IRON_ORE);
            PlayerFixtures.hold(builder, item);
            var hit = new BlockHitResult(Vec3.atCenterOf(base).add(0, 0.5, 0), Direction.UP, base, false);
            builder.gameMode.useItemOn(builder, h.getLevel(), item, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(item.isEmpty() && h.getBlockState(pos) == initial, "second player failed to replace planned ore");
            drain(h, mining.player);
            h.assertTrue(h.getBlockState(pos) == initial && countIs(h, ORE, Blocks.IRON_ORE) == 1,
                "replacement was mined or unrelated targets were skipped");
            h.assertTrue(pick.getDamageValue() == 143 && world(h, Items.RAW_IRON) == 143, "wear or loot for replacement");
            clearWorld(h);
        }
        h.succeed();
    }

    /** The connection closes before logout removes the listed player. No further turn may run. */
    private static void closedConnection(GameTestHelper h) {
        fill(h, ORE, Blocks.IRON_ORE);
        withPlayer(h, p -> {
            var pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10);
            cut(h, p, ORE.getFirst(), pick);
            var connection = p.connection.getConnection();
            connection.channel().close().syncUninterruptibly();
            var server = h.getLevel().getServer();
            h.assertTrue(!connection.isConnected() && server.getPlayerList().getPlayer(p.getUUID()) == p,
                "missing disconnect window");
            AreaQueue.tick(server);
            h.assertTrue(!AreaQueue.pending(p) && pick.getDamageValue() == 1 && world(h, Items.RAW_IRON) == 1
                && countIs(h, ORE, Blocks.IRON_ORE) == ORE.size() - 1, "queued work continued after disconnect");
            clearWorld(h);
        });
    }

    /** A drop callback can move the player beyond the cut's range without changing dimensions. */
    private static void teleport(GameTestHelper h, boolean queued) {
        var vein = queued ? ORE : ORE.subList(0, 8);
        fill(h, vein, Blocks.IRON_ORE);
        withPlayer(h, p -> {
            var origin = h.absolutePos(ORE.getFirst());
            ItemStack pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10, ENDER_PULL, 1);
            p.setPos(Vec3.atCenterOf(origin));
            p.setItemInHand(InteractionHand.MAIN_HAND, pick);
            Consumer<BlockDropsEvent> move = e -> {
                if (e.getBreaker() == p && !e.getPos().equals(origin)) { p.setPos(Vec3.atCenterOf(origin.south(20))); }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockDropsEvent.class, move);
            try {
                h.assertTrue(p.gameMode.destroyBlock(origin), "cut rejected");
                h.assertTrue(AreaQueue.pending(p) == queued, "wrong scheduling path");
                if (queued) { AreaQueue.tick(h.getLevel().getServer()); }
            } finally {
                NeoForge.EVENT_BUS.unregister(move);
            }
            h.assertTrue(!AreaQueue.pending(p) && pick.getDamageValue() == 2 && inv(p, Items.RAW_IRON) == 2
                && countIs(h, vein, Blocks.IRON_ORE) == vein.size() - 2, "remote breaks or lost rewards after teleport");
        });
    }

    private static <E extends BlockEvent> int vetoOneTurn(GameTestHelper h, ServerPlayer p, Class<E> breakEvent) {
        int[] attempts = {0};
        Consumer<E> veto = event -> {
            var session = Sessions.current();
            if (session == null || session.player != p) { return; }
            attempts[0]++;
            ((ICancellableEvent) event).setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, breakEvent, veto);
        try {
            AreaQueue.tick(h.getLevel().getServer());
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }
        return attempts[0];
    }

    private static void vetoAttempts(GameTestHelper h) {
        fill(h, ORE, Blocks.IRON_ORE);
        withPlayer(h, p -> {
            ItemStack pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10, ENDER_PULL, 1);
            cut(h, p, ORE.getFirst(), pick);
            int vetoed = vetoOneTurn(h, p, NeoEnchantsTestMod.breakEvent());
            h.assertTrue(vetoed > 0 && vetoed <= AreaQueue.blocksPerTick() && AreaQueue.pending(p),
                "vetoed attempts in one turn: " + vetoed);
            h.assertTrue(countIs(h, ORE, Blocks.IRON_ORE) == ORE.size() - 1 && inv(p, Items.RAW_IRON) == 1
                && pick.getDamageValue() == 1 && worldItems(h) == 0, "vetoed ore broke, paid or cost wear");
            drain(h, p);
            int mined = ORE.size() - vetoed;
            h.assertTrue(countIs(h, ORE, Blocks.IRON_ORE) == vetoed && inv(p, Items.RAW_IRON) == mined
                && pick.getDamageValue() == mined && worldItems(h) == 0, "vetoed targets retried or remaining work lost");
        });
    }

    private static void serverTick(GameTestHelper h) {
        fill(h, ORE, Blocks.IRON_ORE);
        // Runs alone in the natural_tick batch. Only the real server hook may advance this job.
        ServerPlayer[] miner = new ServerPlayer[1];
        h.runAfterDelay(1, () -> {
            ServerPlayer p = survivalPlayer(h);
            try {
                cut(h, p, ORE.getFirst(), tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10, ENDER_PULL, 1));
                h.assertTrue(inv(p, Items.RAW_IRON) == 1, "extra ore delivered before a server tick");
                miner[0] = p;
            } finally {
                if (miner[0] == null) {
                    removePlayer(p);
                }
            }
        });
        h.runAfterDelay(2, () -> {
            ServerPlayer p = miner[0];
            try {
                int mined = inv(p, Items.RAW_IRON);
                h.assertTrue(mined > 1 && mined <= 1 + AreaQueue.blocksPerTick() && AreaQueue.pending(p),
                    "ore delivered through the first server tick: " + mined);
                h.assertTrue(countIs(h, ORE, Blocks.IRON_ORE) == ORE.size() - mined
                    && p.getMainHandItem().getDamageValue() == mined && worldItems(h) == 0, "server tick lost ore or wear");
            } finally {
                removePlayer(p);
            }
            h.succeed();
        });
    }

    private static void field(GameTestHelper h) {
        plantField(h, FIELD, c -> wheat(c.equals(FIELD.get(3)) ? 2 : 7));
        withPlayer(h, p -> {
            cut(h, p, FIELD.getFirst(), tool(h, Items.IRON_HOE, HARVESTER, 1));
            h.assertTrue(h.getBlockState(FIELD.getFirst()) == wheat(0) && world(h, Items.WHEAT) == 1, "origin not replanted");
            h.setBlock(FIELD.get(1), wheat(2));
            h.setBlock(FIELD.get(3), wheat(7));
            try (var claim = new BlockClaim(h, FIELD.get(2))) {
                drain(h, p);
                h.assertTrue(claim.vetoed(), "claimed block never reached the break event");
            }
            h.assertTrue(h.getBlockState(FIELD.get(1)) == wheat(2) && h.getBlockState(FIELD.get(2)) == wheat(7)
                && h.getBlockState(FIELD.get(3)) == wheat(7), "changed, protected or newly mature crop taken");
            long young = FIELD.stream().filter(c -> h.getBlockState(c) == wheat(0)).count();
            h.assertTrue(young == 128 && world(h, Items.WHEAT) == 128, "veto spares or replanting lost");
            clearWorld(h);
        });
    }

    private static void manualCrop(GameTestHelper h) {
        plantField(h, FIELD, c -> wheat(7));
        withPlayer(h, p -> {
            ItemStack hoe = tool(h, Items.IRON_HOE, HARVESTER, 4);
            cut(h, p, FIELD.getFirst(), hoe);
            BlockPos second = FIELD.get(1);
            var result = breakExisting(h, p, second, hoe, null);
            h.assertTrue(result.broke() && result.pre().extra().isEmpty() && AreaQueue.pending(p)
                && h.getBlockState(second) == wheat(0) && world(h, Items.WHEAT) == 2, "second manual replant failed");
            HarvesterTests.assertOneSeedEach(h, result, List.of(h.absolutePos(second)), Items.WHEAT_SEEDS);
            drain(h, p);
            h.assertTrue(world(h, Items.WHEAT) == FIELD.size() && FIELD.stream().allMatch(c -> h.getBlockState(c) == wheat(0)),
                "queued harvest missed or duplicated a manual break");
            clearWorld(h);
        });
    }

    private static void switchTool(GameTestHelper h) {
        plantField(h, FIELD, c -> wheat(7));
        fill(h, ORE, Blocks.DIRT);
        withPlayer(h, p -> {
            cut(h, p, FIELD.getFirst(), tool(h, Items.IRON_HOE, HARVESTER, 4));
            AreaQueue.tick(h.getLevel().getServer());
            int crops = world(h, Items.WHEAT);
            h.assertTrue(crops > 1 && crops <= AreaQueue.blocksPerTick() + 1, "first field batch missing");
            // Start a second job before the server gets another turn.
            ItemStack shovel = tool(h, Items.DIAMOND_SHOVEL, VEIN_MINE, 10);
            cut(h, p, ORE.getLast(), shovel);
            AreaQueue.tick(h.getLevel().getServer());
            int dirt = world(h, Items.DIRT);
            p.setItemInHand(InteractionHand.MAIN_HAND, shovel.copy());
            drain(h, p);
            h.assertTrue(dirt > 1 && dirt < 144 && world(h, Items.DIRT) == dirt && shovel.getDamageValue() == dirt,
                "replacement shovel continued job");
            h.assertTrue(world(h, Items.WHEAT) == crops && FIELD.stream().filter(c -> h.getBlockState(c) == wheat(0)).count() == crops,
                "cancelled harvest continued or lost replants");
            clearWorld(h);
        });
    }

    private static void tunnel(GameTestHelper h) {
        var tunnel = box(14, 2, 5, 16, 4, 14);
        fill(h, tunnel, Blocks.STONE);
        withPlayer(h, p -> {
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(15, 2, 3))));
            p.setXRot(0);
            p.setYRot(0);
            ShapeSetting.set(p, StoneShape.TUNNEL);
            ItemStack tool = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10);
            p.setItemInHand(InteractionHand.MAIN_HAND, tool);
            h.assertTrue(p.gameMode.destroyBlock(h.absolutePos(new BlockPos(15, 3, 5))), "tunnel origin");
            h.assertTrue(AreaQueue.pending(p) == (90 > AreaQueue.blocksPerTick()), "wrong tunnel threshold");
            p.setYRot(180);
            ShapeSetting.set(p, StoneShape.OFF);
            drain(h, p);
            h.assertTrue(countIs(h, tunnel, Blocks.STONE) == 0 && world(h, Items.COBBLESTONE) == 90
                && tool.getDamageValue() == 90, "tunnel changed direction or lost rewards");
            clearWorld(h);
        });
    }

    /** Denying drops alone must keep the block intact and spare tool durability. */
    private static void harvestCheck(GameTestHelper h) {
        var origin = new BlockPos(5, 3, 5);
        var denied = h.absolutePos(origin.west());
        withPlayer(h, p -> {
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 3))));
            p.setXRot(0);
            p.setYRot(0);
            ShapeSetting.set(p, StoneShape.TUNNEL);
            Consumer<PlayerEvent.HarvestCheck> deny = e -> {
                if (e.getEntity() == p && denied.equals(e.getPos())) { e.setCanHarvest(false); }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.HarvestCheck.class, deny);
            try {
                for (var block : List.of(Blocks.STONE, Blocks.IRON_ORE)) {
                    fill(h, List.of(origin.west(), origin, origin.east()), block);
                    var pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 1);
                    var result = breakExisting(h, p, origin, pick, null);
                    h.assertTrue(result.broke() && h.getBlockState(origin.west()).is(block) && h.getBlockState(origin.east()).isAir()
                        && pick.getDamageValue() == 2 && worldItems(h) == 2, "harvest rule ignored for " + block);
                    clearWorld(h);
                }
            } finally {
                NeoForge.EVENT_BUS.unregister(deny);
            }
        });
    }

    private static void sharing(GameTestHelper h) {
        TreeFixtures.floor(h, Blocks.DIRT);
        int logs = TreeFixtures.platform(h, 2, 2, 39, 11);
        fill(h, ORE, Blocks.IRON_ORE);
        plantField(h, FIELD, c -> wheat(7));
        try (var mining = new Login(h); var farming = new Login(h); var logging = new Login(h)) {
            ServerPlayer miner = mining.player;
            ServerPlayer farmer = farming.player;
            ServerPlayer forester = logging.player;
            var server = h.getLevel().getServer();
            try {
                cut(h, miner, ORE.getFirst(), tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10, ENDER_PULL, 1));
                cut(h, farmer, FIELD.getFirst(), tool(h, Items.DIAMOND_HOE, HARVESTER, 4, ENDER_PULL, 1));
                cut(h, forester, new BlockPos(6, 2, 6), tool(h, Items.DIAMOND_AXE, LUMBERJACK, 2, ENDER_PULL, 1, Enchantments.SILK_TOUCH, 1));
                int turns = 0;
                int peak = 0;
                int total = 0;
                int[] blocks = {0};
                Sessions.observer = s -> blocks[0] += s.extra.size();
                while (AreaQueue.pending(miner) || AreaQueue.pending(farmer) || AreaQueue.pending(forester)) {
                    turns++;
                    h.assertTrue(turns <= 2000, "queue stalled");
                    blocks[0] = 0;
                    AreaQueue.tick(server);
                    h.assertTrue(blocks[0] > 0 && blocks[0] <= AreaQueue.blocksPerTick(), "shared budget " + blocks[0]);
                    peak = Math.max(peak, blocks[0]);
                    total += blocks[0];
                    if (turns == 3) {
                        h.assertTrue(inv(miner, Items.RAW_IRON) > 1 && inv(farmer, Items.WHEAT) > 1
                            && inv(forester, Items.OAK_LOG) > 1, "one job starved");
                    }
                }
                h.assertTrue(inv(miner, Items.RAW_IRON) == 144 && inv(farmer, Items.WHEAT) == 256
                    && inv(forester, Items.OAK_LOG) == logs && inv(forester, Items.OAK_LEAVES) == 1194,
                    "rewards crossed or lost");
                h.assertTrue(total == 144 + 256 + logs + 1194 - 3 && worldItems(h) == 0, "combined total " + total);
                if (LOGGER.isInfoEnabled()) {
                    LOGGER.info("NeoEnchants three jobs: {} extras, {} turns, {} peak", total, turns, peak);
                }
            } finally {
                Sessions.observer = null;
            }
        }
        h.succeed();
    }

    private static void deadline(GameTestHelper h) {
        fill(h, ORE, Blocks.IRON_ORE);
        withPlayer(h, p -> {
            cut(h, p, ORE.getFirst(), tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10));
            // Model one slow third-party drop callback. No second target should start in this turn.
            Consumer<BlockDropsEvent> slow = e -> {
                if (e.getBreaker() != p) { return; }
                long until = System.nanoTime() + AreaQueue.timeBudgetNanos();
                long left;
                while ((left = until - System.nanoTime()) > 0) {
                    LockSupport.parkNanos(left);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockDropsEvent.class, slow);
            try {
                AreaQueue.tick(h.getLevel().getServer());
            } finally {
                NeoForge.EVENT_BUS.unregister(slow);
            }
            h.assertTrue(world(h, Items.RAW_IRON) == 2 && AreaQueue.pending(p), "time target ignored");
            drain(h, p);
            h.assertTrue(world(h, Items.RAW_IRON) == 144, "skipped work after yielding");
            clearWorld(h);
        });
    }
}
