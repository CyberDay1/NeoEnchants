package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.assertXpAt;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakWith;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.BreakSession;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Pipeline;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.mixin.ItemEntityAccessor;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
//? if >=1.21.11 {
/*import net.minecraft.util.TriState;
*///?} else {
import net.neoforged.neoforge.common.util.TriState;
//?}

/** Block drops, furnace output, experience and inventory delivery. */
final class BlockRewardTests {
    private BlockRewardTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("smelt_lookup", "empty", BlockRewardTests::smeltLookup);
        catalog.add("capture_to_inventory", "empty", BlockRewardTests::captureToInventory);
        catalog.add("capture_spawns_once", "empty", BlockRewardTests::captureSpawnsOnce);
        catalog.add("capture_claimed_and_custom", "empty", BlockRewardTests::claimedAndCustom);
        catalog.add("smelter_fortune", "empty", BlockRewardTests::smelterFortune);
        catalog.add("smelter_conversions", "empty", BlockRewardTests::smelterConversions);
        catalog.add("smelter_deny_exact_source", "empty", BlockRewardTests::smelterDenyExactSource);
        catalog.add("intuition_scaling", "empty", BlockRewardTests::intuitionScaling);
        catalog.add("intuition_random_roll", "empty", BlockRewardTests::intuitionRandomRoll);
        catalog.add("intuition_ignores_recipe_xp", "empty", BlockRewardTests::intuitionIgnoresRecipeXp);
        catalog.add("ender_pull_overflow", "empty", BlockRewardTests::enderPullOverflow);
        catalog.add("ender_pull_smelter", "empty", BlockRewardTests::enderPullSmelter);
        catalog.add("ender_pull_xp", "mid", BlockRewardTests::enderPullXp);
        catalog.add("ender_pull_pickup_event", "empty", BlockRewardTests::enderPullPickupEvent);
        catalog.add("ender_pull_pickup_changes", "empty", BlockRewardTests::pickupChanges);
        catalog.add("combo_no_dupes", "empty", BlockRewardTests::comboNoDupes);
    }

    private static void enderPullXp(GameTestHelper h) {
        withPlayer(h, p -> {
            Vec3 at = Vec3.atCenterOf(h.absolutePos(new BlockPos(10, 2, 10)));
            p.setPos(at.x, at.y, at.z);
            breakWith(h, p, AT, Blocks.DIAMOND_ORE, tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1));
            assertXpAt(h, Vec3.atCenterOf(h.absolutePos(AT)));
            clearWorld(h);
            ItemStack pick = tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 2, Enchantments.MENDING, 1);
            pick.setDamageValue(30);
            breakWith(h, p, AT, Blocks.DIAMOND_ORE, pick);
            assertXpAt(h, at);
            int before = pick.getDamageValue();
            h.getEntities(Mc.XP_ORB).get(0).playerTouch(p);
            h.assertTrue(pick.getDamageValue() < before, "pulled XP did not mend the pick");
            clearWorld(h);
            ItemStack smelter = tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 2, ModEnchantments.SMELTER, 1,
                ModEnchantments.INTUITION, 4);
            fillInventory(p, smelter, -1, ItemStack.EMPTY);
            Result gold = breakWith(h, p, AT, Blocks.GOLD_ORE, smelter);
            h.assertTrue(gold.post().xp() == 1 && world(h, Items.GOLD_INGOT) == 1, "recipe XP or overflow changed");
            assertXpAt(h, at);
            h.assertTrue(h.getEntities(Mc.ITEM_ENTITY).get(0).position().distanceToSqr(Vec3.atCenterOf(h.absolutePos(AT))) < 1,
                "overflow moved to the player");
            clearWorld(h);
        });
    }

    /** Furnace XP for n items of a 0.7 XP recipe, before the roll. */
    private static boolean furnaceXpOk(int xp, int n, float perItem) {
        int lo = (int) Math.floor((double) perItem * n);
        return xp == lo || xp == lo + 1;
    }

    private static void smeltLookup(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Mc.Smelted iron = Mc.smelt(level, new ItemStack(Items.RAW_IRON, 5));
        h.assertTrue(iron.result().is(Items.IRON_INGOT) && iron.result().getCount() == 1, "raw iron: " + iron.result());
        h.assertTrue(Math.abs(iron.xp() - 0.7f) < 1e-6, "raw iron recipe xp " + iron.xp());
        h.assertTrue(Mc.smelt(level, new ItemStack(Items.COBBLESTONE)).result().is(Items.STONE), "cobblestone did not smelt");
        h.assertTrue(Mc.smelt(level, new ItemStack(Items.DIRT)).result().isEmpty(), "dirt smelted");
        h.succeed();
    }

    /** Ender-Pull: drops land in the inventory, nothing spawns in the world before the session closes. */
    private static void captureToInventory(GameTestHelper h) {
        withPlayer(h, p -> {
            Result r = breakWith(h, p, AT, Blocks.EMERALD_ORE, tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1));
            h.assertTrue(r.broke(), "destroyBlock returned false");
            h.assertTrue(h.getLevel().getBlockState(h.absolutePos(AT)).isAir(), "block not broken");
            h.assertTrue(r.pre().count(Items.EMERALD) == 1, "buffer: " + r.pre().drops());
            h.assertTrue(r.pre().blockXp() >= 3 && r.pre().blockXp() <= 7, "buffered xp " + r.pre().blockXp());
            h.assertTrue(r.itemsBeforeSpawn() == 0 && r.orbsBeforeSpawn() == 0, "loader spawned before flush");
            h.assertTrue(inv(p, Items.EMERALD) == 1, "emerald not in inventory");
            h.assertTrue(h.getEntities(Mc.ITEM_ENTITY).isEmpty(), "item entity spawned despite Ender-Pull");
            h.assertTrue(!h.getEntities(Mc.XP_ORB).isEmpty(), "xp not spawned (orbs are not pulled)");
            h.assertTrue(p.getMainHandItem().getDamageValue() == 1, "tool damage " + p.getMainHandItem().getDamageValue());
        });
    }

    /** Ordinary tools leave the actual vanilla entity and XP at the block. */
    private static void captureSpawnsOnce(GameTestHelper h) {
        withPlayer(h, p -> {
            List<ItemEntity> drops = new ArrayList<>();
            Consumer<BlockDropsEvent> observe = event -> {
                if (event.getBreaker() == p) { drops.addAll(event.getDrops()); }
            };
            NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, observe);
            try {
                Result r = breakWith(h, p, AT, Blocks.EMERALD_ORE, tool(h, Items.IRON_PICKAXE));
                h.assertTrue(r.itemsBeforeSpawn() == 1 && r.orbsBeforeSpawn() > 0 && r.pre().drops().isEmpty()
                    && r.pre().blockXp() == 0, "captured ordinary drops or XP");
                h.assertTrue(world(h, Items.EMERALD) == 1 && inv(p, Items.EMERALD) == 0 && drops.size() == 1
                    && h.getEntities(Mc.ITEM_ENTITY).getFirst() == drops.getFirst()
                    && ((ItemEntityAccessor) drops.getFirst()).neoenchants$pickupDelay() == 10, "replaced a plain drop");
            } finally {
                NeoForge.EVENT_BUS.unregister(observe);
                clearWorld(h);
            }
        });
    }

    /** A listener intentionally leaves its collected drop in the list, alongside customized entities. */
    private static void claimedAndCustom(GameTestHelper h) {
        withPlayer(h, p -> {
            for (var pick : List.of(new ItemStack(Items.IRON_PICKAXE), tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1),
                tool(h, Items.IRON_PICKAXE, ModEnchantments.SMELTER, 1))) {
                int before = inv(p, Items.RAW_IRON);
                List<ItemEntity> custom = new ArrayList<>();
                Consumer<BlockDropsEvent> listener = event -> {
                    if (event.getBreaker() != p) { return; }
                    ItemEntity iron = event.getDrops().getFirst();
                    iron.setNoPickUpDelay();
                    iron.playerTouch(p);
                    h.assertTrue(iron.isRemoved(), "fixture did not collect the original drop");
                    for (int i = 0; i < 5; i++) {
                        var item = new ItemEntity(h.getLevel(), iron.getX(), iron.getY(), iron.getZ(), new ItemStack(Items.EMERALD));
                        item.setDefaultPickUpDelay();
                        custom.add(item);
                    }
                    custom.get(0).setPickUpDelay(600);
                    custom.get(1).setCustomName(Component.literal("Reserved"));
                    custom.get(2).getPersistentData().putInt("test", 42);
                    custom.get(3).lifespan = 37;
                    custom.get(4).setUnlimitedLifetime();
                    event.getDrops().addAll(custom);
                };
                NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, listener);
                try {
                    Result result = breakWith(h, p, AT, Blocks.IRON_ORE, pick);
                    h.assertTrue(result.broke() && result.pre().drops().isEmpty() && inv(p, Items.RAW_IRON) == before + 1
                        && inv(p, Items.IRON_INGOT) == 0 && worldItems(h) == 5 && world(h, Items.EMERALD) == 5
                        && inv(p, Items.EMERALD) == 0, "an already collected block drop paid twice");
                    h.assertTrue(h.getEntities(Mc.ITEM_ENTITY).containsAll(custom)
                        && ((ItemEntityAccessor) custom.get(0)).neoenchants$pickupDelay() == 600 && custom.get(1).hasCustomName()
                        && Mc.intOrZero(custom.get(2).getPersistentData(), "test") == 42 && custom.get(3).lifespan == 37
                        && custom.get(4).getAge() == Short.MIN_VALUE, "custom block drop data changed");
                } finally {
                    NeoForge.EVENT_BUS.unregister(listener);
                    clearWorld(h);
                }
            }
        });
    }

    // ---------------------------------------------------------------- Smelter

    /** Fortune III + Smelter: ingots == the raw-iron count Fortune rolled for that same break. Control: no Smelter keeps raw iron. */
    private static void smelterFortune(GameTestHelper h) {
        withPlayer(h, p -> {
            int sumSmelt = 0;
            int maxSmelt = 0;
            int sumPlain = 0;
            for (int i = 0; i < 20; i++) {
                clearWorld(h);
                Result r = breakWith(h, p, AT, Blocks.IRON_ORE, tool(h, Items.IRON_PICKAXE, Enchantments.FORTUNE, 3, ModEnchantments.SMELTER, 1));
                int n = r.pre().count(Items.RAW_IRON);
                h.assertTrue(n >= 1 && r.pre().drops().size() == 1, "buffer " + r.pre().drops());
                h.assertTrue(r.post().count(Items.IRON_INGOT) == n && r.post().count(Items.RAW_IRON) == 0, "post " + r.post().drops());
                h.assertTrue(world(h, Items.IRON_INGOT) == n && world(h, Items.RAW_IRON) == 0 && worldItems(h) == n, "world ingots for n=" + n);
                h.assertTrue(r.pre().blockXp() == 0 && furnaceXpOk(r.post().xp(), n, 0.7f), "xp " + r.post().xp() + " for n=" + n);
                sumSmelt += n;
                maxSmelt = Math.max(maxSmelt, n);
            }
            for (int i = 0; i < 20; i++) {
                clearWorld(h);
                Result r = breakWith(h, p, AT, Blocks.IRON_ORE, tool(h, Items.IRON_PICKAXE, Enchantments.FORTUNE, 3));
                int n = world(h, Items.RAW_IRON);
                h.assertTrue(r.pre().drops().isEmpty() && n >= 1 && n <= 4 && world(h, Items.IRON_INGOT) == 0, "control smelted");
                h.assertTrue(r.post().xp() == 0, "control xp " + r.post().xp());
                sumPlain += n;
            }
            // P(20 Fortune III rolls all give 1) = 0.4^20: Fortune must have multiplied.
            h.assertTrue(sumSmelt > 20 && maxSmelt >= 2, "Fortune not applied before Smelter: " + sumSmelt);
            h.assertTrue(sumPlain > 20, "control Fortune " + sumPlain);
            clearWorld(h);
        });
    }

    /** Silk Touch iron ore -> 1 ingot, silk stone -> smooth stone, cobble -> stone, sand -> glass, log -> charcoal. Each with a no-Smelter control. */
    private static void smelterConversions(GameTestHelper h) {
        Object[][] cases = {
            // tool, silk?, block, plain drop, smelted drop
            {Items.IRON_PICKAXE, true, Blocks.IRON_ORE, Items.IRON_ORE, Items.IRON_INGOT},
            {Items.IRON_PICKAXE, true, Blocks.STONE, Items.STONE, Items.SMOOTH_STONE},
            {Items.IRON_PICKAXE, false, Blocks.COBBLESTONE, Items.COBBLESTONE, Items.STONE},
            {Items.IRON_PICKAXE, false, Blocks.STONE, Items.COBBLESTONE, Items.STONE},
            {Items.IRON_SHOVEL, false, Blocks.SAND, Items.SAND, Items.GLASS},
            {Items.IRON_AXE, false, Blocks.OAK_LOG, Items.OAK_LOG, Items.CHARCOAL},
        };
        withPlayer(h, p -> {
            for (Object[] c : cases) {
                Item toolItem = (Item) c[0];
                boolean silk = (Boolean) c[1];
                Block block = (Block) c[2];
                Item plain = (Item) c[3];
                Item smelted = (Item) c[4];
                for (boolean smelter : new boolean[] {false, true}) {
                    clearWorld(h);
                    List<Object> ench = new ArrayList<>();
                    if (silk) { ench.add(Enchantments.SILK_TOUCH); ench.add(1); }
                    if (smelter) { ench.add(ModEnchantments.SMELTER); ench.add(1); }
                    breakWith(h, p, AT, block, tool(h, toolItem, ench.toArray()));
                    String what = block + (silk ? " silk" : "") + (smelter ? " +Smelter" : " plain");
                    Item expect = smelter ? smelted : plain;
                    Item other = smelter ? plain : smelted;
                    h.assertTrue(world(h, expect) == 1 && world(h, other) == 0 && worldItems(h) == 1,
                        what + ": expected 1 " + expect + ", world " + h.getEntities(Mc.ITEM_ENTITY).stream().map(ItemEntity::getItem).toList());
                }
            }
            clearWorld(h);
        });
    }

    /**
     * Deny tag (test datapack adds deepslate_iron_ore) and exact per-block sources: one session breaks iron ore (origin)
     * and deepslate iron ore (nested break). Same raw-iron item from both; only the denied source stays raw.
     */
    private static void smelterDenyExactSource(GameTestHelper h) {
        h.assertTrue(Blocks.DEEPSLATE_IRON_ORE.defaultBlockState().is(Pipeline.SMELTER_DENY), "test datapack tag not loaded");
        h.assertTrue(!Blocks.IRON_ORE.defaultBlockState().is(Pipeline.SMELTER_DENY), "iron ore denied");
        BlockPos second = new BlockPos(3, 1, 1);
        withPlayer(h, p -> {
            ItemStack smelterPick = tool(h, Items.IRON_PICKAXE, ModEnchantments.SMELTER, 1);
            // Single blocks: denied stays raw, allowed smelts.
            clearWorld(h);
            breakWith(h, p, AT, Blocks.DEEPSLATE_IRON_ORE, smelterPick.copy());
            h.assertTrue(world(h, Items.RAW_IRON) == 1 && world(h, Items.IRON_INGOT) == 0, "denied block was smelted");
            clearWorld(h);
            breakWith(h, p, AT, Blocks.IRON_ORE, smelterPick.copy());
            h.assertTrue(world(h, Items.IRON_INGOT) == 1 && world(h, Items.RAW_IRON) == 0, "allowed block not smelted");
            // Both in one session.
            clearWorld(h);
            h.setBlock(second, Blocks.DEEPSLATE_IRON_ORE);
            BlockPos a = h.absolutePos(AT);
            BlockPos b = h.absolutePos(second);
            Result r = breakWith(h, p, AT, Blocks.IRON_ORE, smelterPick.copy(), s -> s.player.gameMode.destroyBlock(b));
            h.assertTrue(r.sessions() == 1, "nested break opened its own session: " + r.sessions());
            h.assertTrue(h.getLevel().getBlockState(b).isAir(), "nested block not broken");
            h.assertTrue(r.pre().drops().size() == 2, "buffer " + r.pre().drops());
            for (BreakSession.Drop d : r.pre().drops()) {
                boolean fromA = d.source().equals(a) && d.state().is(Blocks.IRON_ORE);
                boolean fromB = d.source().equals(b) && d.state().is(Blocks.DEEPSLATE_IRON_ORE);
                h.assertTrue(fromA || fromB, "inexact source " + d.source() + " " + d.state());
            }
            h.assertTrue(r.post().count(Items.IRON_INGOT) == 1 && r.post().count(Items.RAW_IRON) == 1, "post " + r.post().drops());
            h.assertTrue(world(h, Items.IRON_INGOT) == 1 && world(h, Items.RAW_IRON) == 1 && worldItems(h) == 2, "world after mixed session");
            h.assertTrue(r.itemsBeforeSpawn() == 0, "nested break spawned before close");
            clearWorld(h);
        });
    }

    // ---------------------------------------------------------------- Intuition

    /**
     * Exact per-level math through the pipeline's roll, plus real breaks: sculk (constant 1 XP) gives exactly 2 at IV,
     * the buffered base stays 1 (the JSON effect is gone), and zero-XP blocks stay 0.
     */
    private static void intuitionScaling(GameTestHelper h) {
        for (int lvl = 1; lvl <= 4; lvl++) {
            int got = Pipeline.roll(4 * Pipeline.intuitionFactor(lvl), () -> 0.0);
            h.assertTrue(got == 4 + lvl, "4 xp at level " + lvl + " gave " + got);
        }
        h.assertTrue(Pipeline.roll(1.25, () -> 0.2) == 2 && Pipeline.roll(1.25, () -> 0.3) == 1, "roll threshold");
        h.assertTrue(Pipeline.roll(2.0, () -> 0.0) == 2, "whole number rolled up");
        withPlayer(h, p -> {
            for (int i = 0; i < 10; i++) {
                Result plain = breakWith(h, p, AT, Blocks.SCULK, tool(h, Items.IRON_HOE));
                var orbs = h.getEntities(Mc.XP_ORB);
                h.assertTrue(plain.pre().blockXp() == 0 && plain.post().xp() == 0 && orbs.size() == 1
                    && orbs.getFirst().getValue() == 1, "plain sculk XP was rerouted or changed");
                Result iv = breakWith(h, p, AT, Blocks.SCULK, tool(h, Items.IRON_HOE, ModEnchantments.INTUITION, 4));
                h.assertTrue(iv.pre().blockXp() == 1, "base changed before stage 5c (JSON effect still active?) " + iv.pre().blockXp());
                h.assertTrue(iv.post().xp() == 2, "Intuition IV on 1 xp gave " + iv.post().xp());
                Result stone = breakWith(h, p, AT, Blocks.STONE, tool(h, Items.IRON_PICKAXE, ModEnchantments.INTUITION, 4));
                h.assertTrue(stone.pre().blockXp() == 0 && stone.post().xp() == 0, "zero-xp block gave " + stone.post().xp());
                clearWorld(h);
            }
        });
    }

    /** 400 sculk breaks per level: the random roll lifts the average to 1 + 0.25 x level (truncation would stay at 400). */
    private static void intuitionRandomRoll(GameTestHelper h) {
        int n = 400;
        withPlayer(h, p -> {
            for (int lvl = 0; lvl <= 4; lvl++) {
                int total = 0;
                ItemStack hoe = lvl == 0 ? tool(h, Items.IRON_HOE, ModEnchantments.ENDER_PULL, 1)
                    : tool(h, Items.IRON_HOE, ModEnchantments.INTUITION, lvl);
                for (int i = 0; i < n; i++) {
                    total += breakWith(h, p, AT, Blocks.SCULK, hoe.copy()).post().xp();
                    if (i % 50 == 0) {
                        clearWorld(h);
                    }
                }
                double expect = n * Pipeline.intuitionFactor(lvl);
                // sd = sqrt(n f (1-f)) <= 10 here; 45 is >4.5 sd. Level 0 and 4 have no fraction, so must be exact.
                double tol = (lvl == 0 || lvl == 4) ? 0 : 45;
                h.assertTrue(Math.abs(total - expect) <= tol, "level " + lvl + ": " + total + " xp over " + n + " breaks, expected " + expect);
            }
            clearWorld(h);
        });
    }

    /** Smelter recipe XP (0.7 per iron) is never scaled: with Intuition IV every break pays 0 or 1, never 2. */
    private static void intuitionIgnoresRecipeXp(GameTestHelper h) {
        withPlayer(h, p -> {
            int total = 0;
            ItemStack pick = tool(h, Items.IRON_PICKAXE, Enchantments.SILK_TOUCH, 1, ModEnchantments.SMELTER, 1, ModEnchantments.INTUITION, 4);
            for (int i = 0; i < 100; i++) {
                Result r = breakWith(h, p, AT, Blocks.IRON_ORE, pick.copy());
                h.assertTrue(r.pre().blockXp() == 0, "silk iron ore had block xp");
                h.assertTrue(r.post().xp() <= 1, "recipe xp scaled by Intuition: " + r.post().xp());
                total += r.post().xp();
                if (i % 25 == 0) {
                    clearWorld(h);
                }
            }
            // Expect 70 (sd 4.6). Proves the recipe XP is paid at all.
            h.assertTrue(total >= 45 && total <= 95, "recipe xp total " + total);
            Result control = breakWith(h, p, AT, Blocks.IRON_ORE, tool(h, Items.IRON_PICKAXE, Enchantments.SILK_TOUCH, 1, ModEnchantments.INTUITION, 4));
            h.assertTrue(control.post().xp() == 0, "xp without Smelter " + control.post().xp());
            clearWorld(h);
        });
    }

    // ---------------------------------------------------------------- Ender-Pull

    private static void fillInventory(ServerPlayer p, ItemStack tool, int lastSlot, ItemStack last) {
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        for (int i = 1; i < 36; i++) {
            p.getInventory().setItem(i, i == lastSlot ? last.copy() : new ItemStack(Items.DIRT, 64));
        }
    }

    /** Full inventory: the drop lands on the ground exactly once. Nearly full: what fits goes in, the rest drops, nothing lost or duplicated. */
    private static void enderPullOverflow(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack pull = tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1);
            fillInventory(p, pull.copy(), -1, ItemStack.EMPTY);
            h.assertTrue(p.getInventory().getFreeSlot() == -1, "inventory not full");
            clearWorld(h);
            Result r = breakWith(h, p, AT, Blocks.EMERALD_ORE, p.getMainHandItem());
            h.assertTrue(world(h, Items.EMERALD) == 1 && inv(p, Items.EMERALD) == 0, "full inventory: world " + world(h, Items.EMERALD));
            h.assertTrue(inv(p, Items.DIRT) == 35 * 64, "inventory contents changed");
            h.assertTrue(r.post().xp() == r.pre().blockXp() && r.pre().blockXp() > 0 && !h.getEntities(Mc.XP_ORB).isEmpty(), "xp not spawned");

            ItemStack all = tool(h, Items.IRON_PICKAXE, Enchantments.FORTUNE, 3, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1);
            boolean overflowed = false;
            for (int i = 0; i < 30; i++) {
                fillInventory(p, all.copy(), 35, new ItemStack(Items.IRON_INGOT, 63));
                clearWorld(h);
                Result q = breakWith(h, p, AT, Blocks.IRON_ORE, p.getMainHandItem());
                int n = q.pre().count(Items.RAW_IRON);
                h.assertTrue(inv(p, Items.IRON_INGOT) == 64, "slot not topped up: " + inv(p, Items.IRON_INGOT));
                h.assertTrue(world(h, Items.IRON_INGOT) == n - 1 && worldItems(h) == n - 1, "overflow for n=" + n + ": world " + world(h, Items.IRON_INGOT));
                h.assertTrue(inv(p, Items.IRON_INGOT) + world(h, Items.IRON_INGOT) == 63 + n, "items lost or duplicated");
                overflowed |= n >= 2;
            }
            h.assertTrue(overflowed, "never overflowed (no Fortune roll above 1 in 30 tries)");
            clearWorld(h);
        });
    }

    /** Smelter + Ender-Pull: the ingot (not raw iron) lands in the inventory; nothing in the world. */
    private static void enderPullSmelter(GameTestHelper h) {
        withPlayer(h, p -> {
            clearWorld(h);
            breakWith(h, p, AT, Blocks.IRON_ORE, tool(h, Items.IRON_PICKAXE, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1));
            h.assertTrue(inv(p, Items.IRON_INGOT) == 1 && inv(p, Items.RAW_IRON) == 0, "inventory ingots " + inv(p, Items.IRON_INGOT));
            h.assertTrue(worldItems(h) == 0, "items in world");
            breakWith(h, p, AT, Blocks.IRON_ORE, tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1));
            h.assertTrue(inv(p, Items.RAW_IRON) == 1 && inv(p, Items.IRON_INGOT) == 1, "control: raw iron not pulled");
            clearWorld(h);
        });
    }

    /** Ender-Pull goes through NeoForge's pickup event, which is where backpack mods take items. Whole, partial and refused pickups. */
    private static void enderPullPickupEvent(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack all = tool(h, Items.IRON_PICKAXE, Enchantments.FORTUNE, 3, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1);
            int[] room = {Integer.MAX_VALUE};
            int[] stored = {0};
            boolean[] refuse = {false};
            Consumer<ItemEntityPickupEvent.Pre> backpack = e -> {
                if (e.getPlayer() != p) { return; }
                ItemStack left = e.getItemEntity().getItem().copy();
                int n = Math.min(room[0], left.getCount());
                if (refuse[0]) {
                    e.setCanPickup(TriState.FALSE);
                }
                if (n == 0) { return; }
                // As Sophisticated Backpacks does it: replace the stack and refuse this pickup, even for a part.
                room[0] -= n;
                stored[0] += n;
                left.shrink(n);
                e.getItemEntity().setItem(left);
                e.setCanPickup(TriState.FALSE);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ItemEntityPickupEvent.Pre.class, backpack);
            try {
                clearWorld(h);
                int n = breakWith(h, p, AT, Blocks.IRON_ORE, all.copy()).pre().count(Items.RAW_IRON);
                h.assertTrue(stored[0] == n && inv(p, Items.IRON_INGOT) == 0 && worldItems(h) == 0, "backpack got " + stored[0] + " of " + n);

                boolean split = false;
                for (int i = 0; i < 30; i++) {
                    room[0] = 1;
                    stored[0] = 0;
                    int before = inv(p, Items.IRON_INGOT);
                    n = breakWith(h, p, AT, Blocks.IRON_ORE, all.copy()).pre().count(Items.RAW_IRON);
                    h.assertTrue(stored[0] == 1 && inv(p, Items.IRON_INGOT) - before == n - 1 && worldItems(h) == 0, "partial pickup of " + n);
                    split |= n >= 2;
                }
                h.assertTrue(split, "never split (no Fortune roll above 1 in 30 tries)");

                room[0] = 0;
                refuse[0] = true;
                int before = inv(p, Items.IRON_INGOT);
                n = breakWith(h, p, AT, Blocks.IRON_ORE, all.copy()).pre().count(Items.RAW_IRON);
                h.assertTrue(inv(p, Items.IRON_INGOT) == before && world(h, Items.IRON_INGOT) == n, "refused pickup of " + n);
            } finally {
                NeoForge.EVENT_BUS.unregister(backpack);
            }
            clearWorld(h);
        });
    }

    private static void pickupChanges(GameTestHelper h) {
        checkPickupChanges(h, (p, drops) -> breakWith(h, p, AT, Blocks.STONE, tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1), s -> {
            s.drops.clear();
            for (ItemEntity item : drops) {
                Sessions.captureItem(s.level, s.origin, s.originState, item.getItem());
            }
        }));
    }

    /** Apply the same listener to both kinds of Ender-Pull delivery, including a nested ordinary pickup. */
    static void checkPickupChanges(GameTestHelper h, BiConsumer<ServerPlayer, List<ItemEntity>> deliver) {
        withPlayer(h, p -> {
            Vec3 origin = Vec3.atCenterOf(h.absolutePos(AT));
            p.setPos(origin);
            for (var decision : List.of(TriState.DEFAULT, TriState.TRUE)) {
                p.getInventory().clearContent();
                var drops = new ArrayList<ItemEntity>();
                for (Item type : List.of(Items.DIAMOND, Items.IRON_INGOT, Items.EMERALD, Items.GOLD_INGOT, Items.COAL, Items.LAPIS_LAZULI)) {
                    drops.add(new ItemEntity(h.getLevel(), origin.x, origin.y, origin.z, new ItemStack(type, 3)));
                }
                UUID other = UUID.randomUUID();
                List<ItemEntity> ground = new ArrayList<>();
                Consumer<ItemEntityPickupEvent.Pre> edit = e -> {
                    if (e.getPlayer() != p) { return; }
                    ItemEntity item = e.getItemEntity();
                    ItemStack stack = item.getItem();
                    e.setCanPickup(decision);
                    if (stack.is(Items.DIAMOND) && stack.getCount() == 3) {
                        item.setItem(stack.copyWithCount(2));
                    } else if (stack.is(Items.IRON_INGOT)) {
                        stack.shrink(1);
                    } else if (stack.is(Items.EMERALD)) {
                        stack.shrink(1);
                        item.setTarget(other);
                        ground.add(item);
                    } else if (stack.is(Items.GOLD_INGOT)) {
                        item.setPickUpDelay(600);
                        ground.add(item);
                    } else if (stack.is(Items.COAL)) {
                        item.discard();
                        var nested = new ItemEntity(h.getLevel(), origin.x, origin.y, origin.z, new ItemStack(Items.FLINT));
                        nested.setNeverPickUp();
                        nested.playerTouch(p);
                    } else if (stack.is(Items.FLINT)) {
                        e.setCanPickup(TriState.TRUE);
                    } else if (stack.is(Items.LAPIS_LAZULI)) {
                        h.assertTrue(h.getLevel().addFreshEntity(item), "listener failed to spawn the drop");
                        ground.add(item);
                    }
                };
                NeoForge.EVENT_BUS.addListener(ItemEntityPickupEvent.Pre.class, edit);
                try {
                    deliver.accept(p, drops);
                    h.assertTrue(inv(p, Items.DIAMOND) == 2 && inv(p, Items.IRON_INGOT) == 2,
                        "inserted a stale stack or lost a partial pickup " + decision);
                    h.assertTrue(inv(p, Items.EMERALD) == 0 && inv(p, Items.GOLD_INGOT) == 0 && inv(p, Items.COAL) == 0
                        && inv(p, Items.LAPIS_LAZULI) == 0 && inv(p, Items.FLINT) == 1, "wrong inventory after Pre " + decision);
                    h.assertTrue(ground.size() == 3 && h.getEntities(Mc.ITEM_ENTITY).containsAll(ground)
                        && other.equals(ground.get(0).getTarget()) && ((ItemEntityAccessor) ground.get(1)).neoenchants$pickupDelay() == 600,
                        "lost a listener's entity or pickup lock " + decision);
                    h.assertTrue(world(h, Items.EMERALD) == 2 && world(h, Items.GOLD_INGOT) == 3
                        && world(h, Items.LAPIS_LAZULI) == 3 && worldItems(h) == 8, "wrong remainder after Pre " + decision);
                } finally {
                    NeoForge.EVENT_BUS.unregister(edit);
                    clearWorld(h);
                }
            }
        });
    }

    /** Every Phase 1 enchantment on one pick: counts and XP add up with nothing in the world. */
    private static void comboNoDupes(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack all = tool(h, Items.IRON_PICKAXE, Enchantments.FORTUNE, 3, ModEnchantments.SMELTER, 1,
                ModEnchantments.INTUITION, 4, ModEnchantments.ENDER_PULL, 1);
            int ingots = 0;
            int emeralds = 0;
            for (int i = 0; i < 10; i++) {
                clearWorld(h);
                Result r = breakWith(h, p, AT, Blocks.IRON_ORE, all.copy());
                int n = r.pre().count(Items.RAW_IRON);
                ingots += n;
                h.assertTrue(inv(p, Items.IRON_INGOT) == ingots && inv(p, Items.RAW_IRON) == 0, "iron: inventory " + inv(p, Items.IRON_INGOT) + " vs " + ingots);
                h.assertTrue(furnaceXpOk(r.post().xp(), n, 0.7f), "iron xp " + r.post().xp() + " for n=" + n);
                Result e = breakWith(h, p, AT, Blocks.EMERALD_ORE, all.copy());
                emeralds += e.pre().count(Items.EMERALD);
                h.assertTrue(inv(p, Items.EMERALD) == emeralds, "emeralds " + inv(p, Items.EMERALD) + " vs " + emeralds);
                h.assertTrue(e.post().xp() == 2 * e.pre().blockXp(), "emerald xp " + e.post().xp() + " from " + e.pre().blockXp());
                h.assertTrue(worldItems(h) == 0, "items in world");
            }
            clearWorld(h);
        });
    }
}
