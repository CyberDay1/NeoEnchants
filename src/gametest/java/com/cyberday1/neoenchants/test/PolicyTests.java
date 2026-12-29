package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.ENDER_PULL;
import static com.cyberday1.neoenchants.common.ModEnchantments.SMELTER;
import static com.cyberday1.neoenchants.common.ModEnchantments.VEIN_MINE;
import static com.cyberday1.neoenchants.common.ModEnchantments.WAYBACK;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakArea;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.combine;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.holder;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.api.NeoEnchantsApi;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.EnchantmentRule;
import com.cyberday1.neoenchants.common.ModCommand;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

/** The restricted pass uses a real startup config plus two mod integrations in NeoEnchantsTestMod. */
final class PolicyTests {
    private static final boolean RESTRICTED = GameTestCatalog.restrictedPolicy();

    private PolicyTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("policy_registry", "empty", PolicyTests::registry);
        catalog.add("policy_anvil", "empty", PolicyTests::anvil);
        catalog.add("policy_commands", "empty", PolicyTests::commands);
        catalog.add("policy_gameplay", "mid", PolicyTests::gameplay);
        catalog.add("policy_saved_gear", "empty", PolicyTests::savedGear);
    }

    static void registry(GameTestHelper h) {
        var rules = NeoEnchantsApi.rules();
        PackConfigTests.invalidFiles(h);
        h.assertTrue(NeoEnchantsApi.rules().equals(rules), "loading invalid files changed the live policy");
        h.assertTrue(rules.size() == com.cyberday1.neoenchants.common.ModEnchantments.ALL.size(), "policy count");
        for (var key : com.cyberday1.neoenchants.common.ModEnchantments.ALL) {
            String name = RegistryIds.path(key);
            h.assertTrue(key.equals(RegistryIds.enchantmentKey(name)) && key.equals(EnchantmentLimits.key("neoenchants:" + name)),
                "registry id failed round trip for " + key);
            var rule = rules.get(name);
            var enchantment = holder(h, key);
            EnchantmentRule synced = EnchantmentLimits.rule(enchantment);
            h.assertTrue(synced.equals(EnchantmentLimits.rules().get(name)), "local and synced policy differ for " + name);
            h.assertTrue(rule.normalMax() == synced.normalMax() && rule.supportedMax() == synced.supportedMax()
                && rule.maxLevel() == synced.maxLevel(), "API snapshot changed limits for " + name);
            int expected = RESTRICTED ? switch (name) {
                case "smelter", "harvester", "wayback", "retreat", "cavesight" -> 0;
                case "vein_mine" -> 7;
                case "intuition", "cultivator" -> rule.normalMax();
                default -> rule.supportedMax();
            } : rule.supportedMax();
            h.assertTrue(enchantment.value().getMaxLevel() == rule.normalMax(), "changed survival max " + name);
            h.assertTrue(rule.maxLevel() == expected && rule.effectiveLevel(255) == expected
                && rule.effectiveLevel(-1) == 0, "wrong limits " + name + " " + rule);
            h.assertTrue(NeoEnchantsApi.rule(h.getLevel(), "neoenchants:" + name).orElseThrow().equals(rule),
                "API disagrees with server " + name);
            for (int cap = 0; cap <= 10; cap++) {
                h.assertTrue(enchantment.is(RegistryIds.tag(Registries.ENCHANTMENT, "neoenchants", "limit/" + cap)) == (cap == expected),
                    "wrong synced tag " + name + " at " + cap);
            }
            for (var pool : List.of(EnchantmentTags.IN_ENCHANTING_TABLE, EnchantmentTags.TRADEABLE, EnchantmentTags.ON_RANDOM_LOOT)) {
                h.assertTrue(enchantment.is(pool) == rule.enabled(), "availability mismatch " + name + " in " + pool);
            }
        }
        h.assertTrue(NeoEnchantsApi.rule(h.getLevel(), "other:vein_mine").isEmpty(), "unknown id resolved");
        try {
            NeoEnchantsApi.setLimit("late_mod", "vein_mine", 0);
            h.fail("late API mutation allowed");
        } catch (IllegalStateException expected) {
            com.mojang.logging.LogUtils.getLogger().info("NEOENCHANTS_POLICY_PASS restricted={}", RESTRICTED);
            h.succeed();
        }
    }

    private static int raw(GameTestHelper h, ItemStack stack) {
        return EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(holder(h, VEIN_MINE));
    }

    static void anvil(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
            var ordinary = tool(h, Items.ENCHANTED_BOOK, VEIN_MINE, 5);
            h.assertTrue(raw(h, combine(p, ordinary, ordinary)) == 5, "ordinary books unlocked an overlevel");
            var top = tool(h, Items.ENCHANTED_BOOK, VEIN_MINE, 10);
            h.assertTrue(raw(h, combine(p, pick, top)) == (RESTRICTED ? 7 : 10), "lost or exceeded book overlevel");
            h.assertTrue(raw(h, combine(p, tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10), ordinary)) == 10,
                "anvil downgraded existing gear");
            var fire = tool(h, Items.ENCHANTED_BOOK, SMELTER, 1);
            h.assertTrue(combine(p, pick, fire).isEmpty() == RESTRICTED, "disabled book changed item");
            if (RESTRICTED) {
                var menu = new net.minecraft.world.inventory.AnvilMenu(1, p.getInventory());
                menu.getSlot(0).set(pick.copy());
                var cost = net.minecraft.core.component.DataComponents.REPAIR_COST;
                fire.set(cost, 7);
                menu.getSlot(1).set(fire.copy());
                menu.setItemName("Miner");
                h.assertTrue(menu.getSlot(2).getItem().isEmpty() && menu.getCost() == 0,
                    "disabled book charged for a rename or produced an item");
                h.assertTrue(ItemStack.matches(menu.getSlot(0).getItem(), pick) && ItemStack.matches(menu.getSlot(1).getItem(), fire),
                    "rename altered the original inputs");
                menu.getSlot(1).set(ItemStack.EMPTY);
                h.assertTrue(!menu.getSlot(2).getItem().isEmpty() && menu.getCost() == 1
                    && menu.getSlot(2).getItem().getOrDefault(cost, 0) == 0, "rename inherited the book penalty");
            }
            var mixed = combine(p, pick, tool(h, Items.ENCHANTED_BOOK, SMELTER, 1, Enchantments.EFFICIENCY, 3));
            var content = EnchantmentHelper.getEnchantmentsForCrafting(mixed);
            h.assertTrue(content.getLevel(holder(h, Enchantments.EFFICIENCY)) == 3
                && content.getLevel(holder(h, SMELTER)) == (RESTRICTED ? 0 : 1), "mixed book applied incorrectly");
        });
    }

    private static String run(GameTestHelper h, ServerPlayer p, String command) {
        return CommandTests.run(h, p.createCommandSourceStack(), 2, "neoenchants " + command);
    }

    static void commands(GameTestHelper h) {
        // Check the full suggestion tree, including disabled enchantments on saved equipment.
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        ModCommand.register(dispatcher);
        var root = dispatcher.getRoot().getChild("neoenchants");
        h.assertTrue(root != null, "missing server command");
        h.assertTrue(dispatcher.getRoot().getChildren().size() == 1, "unexpected server command alias");
        NeoEnchantsApi.rules().forEach((id, rule) -> {
            boolean apply = root.getChild("apply").getChild(id) != null;
            boolean overlevel = root.getChild("overlevel") != null && root.getChild("overlevel").getChild(id) != null;
            h.assertTrue(root.getChild("status").getChild(id) != null, "missing status for " + id);
            h.assertTrue(apply == rule.enabled(), "apply suggestion for " + id);
            h.assertTrue(overlevel == rule.allowsOverlevels(), "overlevel suggestion for " + id);
            h.assertTrue(root.getChild("remove").getChild(id) != null, "missing removal command for " + id);
        });
        withPlayer(h, p -> {
            int max = RESTRICTED ? 7 : 10;
            ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
            p.setItemInHand(InteractionHand.MAIN_HAND, pick);
            CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants overlevel vein_mine 6");
            h.assertTrue(raw(h, pick) == 0, "non-op overlevel");
            run(h, p, "overlevel vein_mine " + (max + 1));
            h.assertTrue(raw(h, pick) == 0, "overlevel ignored configured cap");
            String applied = run(h, p, "overlevel vein_mine " + max);
            h.assertTrue(raw(h, pick) == max, "allowed overlevel rejected " + applied);
            run(h, p, "apply all");
            run(h, p, "apply vein_mine");
            h.assertTrue(raw(h, pick) == max, "apply downgraded overlevel");
            run(h, p, "overlevel intuition 5");
            h.assertTrue(NeoEnchantsApi.level(h.getLevel(), pick, "intuition") == (RESTRICTED ? 4 : 5), "Intuition policy");
            if (RESTRICTED) {
                var saved = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 10);
                p.setItemInHand(InteractionHand.MAIN_HAND, saved);
                h.assertTrue(run(h, p, "status smelter").contains("Smelter is disabled"), "missing disabled reason");
                h.assertTrue(run(h, p, "status vein_mine").contains("effective cap 7"), "missing policy cap");
                String kept = run(h, p, "apply vein_mine");
                h.assertTrue(raw(h, saved) == 10 && kept.contains("stored 10, effective 7"), "unclear saved level " + kept);
                p.setItemInHand(InteractionHand.MAIN_HAND, pick);
                run(h, p, "apply smelter");
                CommandTests.run(h, p.createCommandSourceStack(), 2, "enchant @s neoenchants:smelter");
                h.assertTrue(EnchantmentHelper.getEnchantmentsForCrafting(pick).getLevel(holder(h, SMELTER)) == 0,
                    "disabled command applied");
                pick.enchant(holder(h, SMELTER), 1);
                h.assertTrue(run(h, p, "remove smelter").contains("Removed Smelter"), "disabled enchantment stuck");
            }
        });
    }

    static void gameplay(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack pick = tool(h, Items.DIAMOND_PICKAXE, VEIN_MINE, 255, SMELTER, 1, ENDER_PULL, 1);
            for (int x = 1; x <= 12; x++) {
                for (int z = 1; z <= 12; z++) {
                    h.setBlock(AT.offset(x - 1, 0, z - 1), Blocks.IRON_ORE);
                }
            }
            Result result = breakArea(h, p, AT, pick);
            int count = RESTRICTED ? 96 : 144;
            h.assertTrue(result.broke() && result.post().extra().size() + 1 == count, "wrong actual vein size");
            h.assertTrue(inv(p, RESTRICTED ? Items.RAW_IRON : Items.IRON_INGOT) == count, "wrong smelting result");
            h.assertTrue(raw(h, pick) == 255, "effective limit rewrote stored gear");
        });
    }

    static void savedGear(GameTestHelper h) {
        withPlayer(h, p -> {
            var tracker = new LodestoneTracker(Optional.of(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT))), false);
            var compass = tool(h, Items.COMPASS, WAYBACK, 1);
            compass.set(DataComponents.LODESTONE_TRACKER, tracker);
            CustomData.update(DataComponents.CUSTOM_DATA, compass, data -> data.put("neoenchants:wayback",
                LodestoneTracker.CODEC.encodeStart(NbtOps.INSTANCE, tracker).getOrThrow()));
            var other = new ItemStack(Items.COMPASS);
            other.set(DataComponents.LODESTONE_TRACKER, tracker);
            p.getInventory().setItem(4, compass);
            p.getInventory().setItem(5, other);
            p.doTick();
            h.assertTrue(compass.has(DataComponents.LODESTONE_TRACKER) != RESTRICTED
                && other.has(DataComponents.LODESTONE_TRACKER), "stale or unrelated pointer");
            h.assertTrue(EnchantmentHelper.getEnchantmentsForCrafting(compass).getLevel(holder(h, WAYBACK)) == 1,
                "removed stored Wayback");
        });
    }
}
