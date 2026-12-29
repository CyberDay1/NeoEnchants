package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.ENDER_PULL;
import static com.cyberday1.neoenchants.common.ModEnchantments.INTUITION;
import static com.cyberday1.neoenchants.common.ModEnchantments.SMELTER;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakWith;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.Pipeline;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import org.slf4j.Logger;
//? if >=1.21.11 {
/*import net.minecraft.util.TriState;
*///?} else {
import net.neoforged.neoforge.common.util.TriState;
//?}

final class RewardBatchTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    private RewardBatchTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("reward_overflow_order", "empty", RewardBatchTests::overflowOrder);
        catalog.add("reward_large_batch", "empty", RewardBatchTests::largeBatch);
        catalog.add("reward_intuition_cap", "empty", RewardBatchTests::intuitionCap);
        catalog.add("reward_mending_profile", "mid", RewardBatchTests::mendingProfile);
    }

    /** Give Mending enough missing durability to spend every orb, including high Intuition rolls. */
    private static void mendingProfile(GameTestHelper h) {
        withPlayer(h, p -> {
            p.setPos(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(AT.above(2))));
            for (var ore : List.of(Blocks.IRON_ORE, Blocks.COAL_ORE)) {
                for (int rank : new int[] {4, 10}) {
                    ItemStack pick = tool(h, Items.DIAMOND_PICKAXE, Enchantments.FORTUNE, 3, SMELTER, 1,
                        ENDER_PULL, 2, Enchantments.MENDING, 1, INTUITION, rank);
                    int initial = 1400;
                    pick.setDamageValue(initial);
                    var product = ore == Blocks.IRON_ORE ? Items.IRON_INGOT : Items.COAL;
                    int before = inv(p, product);
                    int xp = 0;
                    for (int i = 0; i < 100; i++) {
                        Result result = breakWith(h, p, AT, ore, pick);
                        xp += result.post().xp();
                        for (var orb : h.getEntities(Mc.XP_ORB)) {
                            // Skip pickup cooldown only. Let vanilla apply the actual Mending logic.
                            for (int touch = 0; touch < 10 && !orb.isRemoved(); touch++) {
                                p.takeXpDelay = 0;
                                orb.playerTouch(p);
                            }
                            h.assertTrue(orb.isRemoved(), "Mending orb was not consumed");
                        }
                    }
                    int products = inv(p, product) - before;
                    int wear = pick.getDamageValue() - initial;
                    h.assertTrue(products >= 100 && products <= 400 && wear == 100 - 2 * xp,
                        "wrong Fortune yield or Mending payment for " + ore + " at " + rank);
                    LOGGER.info("NeoEnchants Mending: 100 {}, Intuition {}, {} products, {} XP, {} net wear, {} wear/block",
                        ore, rank, products, xp, wear, wear / 100.0);
                }
            }
        });
    }

    private static ItemStack named(String name, int count) {
        ItemStack stack = new ItemStack(Items.STONE, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static void checkOrder(GameTestHelper h, List<ItemStack> actual, List<ItemStack> expected, String stage) {
        h.assertTrue(actual.size() == expected.size(), stage + " stack count " + actual.size() + " vs " + expected.size());
        for (int i = 0; i < actual.size(); i++) {
            h.assertTrue(ItemStack.matches(actual.get(i), expected.get(i)), stage + " stack " + i + " was " + actual.get(i));
        }
    }

    private static void overflowOrder(GameTestHelper h) {
        withPlayer(h, p -> {
            List<ItemStack> drops = List.of(new ItemStack(Items.STONE, 21), named("blue", 40), new ItemStack(Items.COBBLESTONE, 60),
                new ItemStack(Items.STONE, 55), named("red", 50), named("blue", 30), new ItemStack(Items.BUCKET, 10),
                new ItemStack(Items.STONE, 55), new ItemStack(Items.BUCKET, 8), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_PICKAXE));
            List<ItemStack> pickups = new ArrayList<>();
            Consumer<ItemEntityPickupEvent.Pre> backpack = event -> {
                if (event.getPlayer() != p) { return; }
                ItemStack stack = event.getItemEntity().getItem();
                pickups.add(stack.copy());
                // Take one from the first stack, then refuse the remainder and all later drops.
                if (pickups.size() == 1) {
                    event.getItemEntity().setItem(stack.copyWithCount(stack.getCount() - 1));
                }
                event.setCanPickup(TriState.FALSE);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ItemEntityPickupEvent.Pre.class, backpack);
            try {
                breakWith(h, p, AT, Blocks.STONE, tool(h, Items.IRON_PICKAXE, ENDER_PULL, 1), s -> {
                    s.drops.clear();
                    for (ItemStack stack : drops) {
                        Sessions.captureItem(s.level, s.origin, s.originState, stack);
                    }
                });
            } finally {
                NeoForge.EVENT_BUS.unregister(backpack);
            }
            List<ItemStack> expected = new ArrayList<>(drops);
            expected.add(1, new ItemStack(Items.STONE, 20));
            checkOrder(h, pickups, expected, "pickup");
            List<ItemStack> spawned = h.getEntities(Mc.ITEM_ENTITY).stream().sorted(Comparator.comparingInt(ItemEntity::getId))
                .map(ItemEntity::getItem).toList();
            checkOrder(h, spawned, List.of(new ItemStack(Items.STONE, 64), named("blue", 64), new ItemStack(Items.COBBLESTONE, 60),
                new ItemStack(Items.STONE, 64), named("red", 50), named("blue", 6), new ItemStack(Items.BUCKET, 16),
                new ItemStack(Items.STONE, 2), new ItemStack(Items.BUCKET, 2), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_PICKAXE)),
                "spawn");
            clearWorld(h);
        });
    }

    private static void largeBatch(GameTestHelper h) {
        withPlayer(h, p -> {
            h.setBlock(AT, Blocks.STONE);
            // Exercise the batching path without smelting the synthetic logs or pulling them into inventory.
            p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.IRON_PICKAXE, com.cyberday1.neoenchants.common.ModEnchantments.VEIN_MINE, 1));
            long[] start = {0};
            Sessions.extraBreaks = s -> {
                s.drops.clear();
                ItemStack[] logs = {new ItemStack(Items.OAK_LOG), new ItemStack(Items.BIRCH_LOG)};
                for (int i = 0; i < 8192; i++) {
                    Sessions.captureItem(s.level, s.origin, s.originState, logs[i % 2]);
                }
            };
            Pipeline.afterStages = s -> start[0] = System.nanoTime();
            try {
                p.gameMode.destroyBlock(h.absolutePos(AT));
                long elapsed = System.nanoTime() - start[0];
                h.assertTrue(start[0] != 0 && h.getEntities(Mc.ITEM_ENTITY).size() == 128, "large batch spawn count");
                h.assertTrue(world(h, Items.OAK_LOG) == 4096 && world(h, Items.BIRCH_LOG) == 4096, "large batch items lost or duplicated");
                if (LOGGER.isInfoEnabled()) {
                    LOGGER.info("NeoEnchants 8192 drops stacked and spawned as 128 entities in {} us", elapsed / 1000);
                }
            } finally {
                Sessions.extraBreaks = null;
                Pipeline.afterStages = null;
                clearWorld(h);
            }
        });
    }

    private static void intuitionCap(GameTestHelper h) {
        h.assertTrue(Pipeline.intuitionFactor(-1) == 1 && Pipeline.intuitionFactor(4) == 2
            && Pipeline.intuitionFactor(10) == 3.5 && Pipeline.intuitionFactor(255) == 3.5, "Intuition clamping");
        withPlayer(h, p -> {
            for (int rank : new int[] {10, 255}) {
                ItemStack pick = tool(h, Items.IRON_PICKAXE, INTUITION, rank, SMELTER, 1);
                Result result = breakWith(h, p, AT, Blocks.GOLD_ORE, pick, s -> {
                    s.blockXp = 4;
                    Sessions.captureItem(s.level, s.origin, s.originState, new ItemStack(Items.RAW_GOLD, 4));
                });
                // Four block XP at 3.5x plus one furnace XP per raw gold, including the actual ore drop.
                h.assertTrue(result.post().xp() == 19 && world(h, Items.GOLD_INGOT) == 5, "Intuition " + rank + " scaled recipe XP or lost gold");
                clearWorld(h);
            }
        });
    }
}
