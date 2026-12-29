package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.hold;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.holder;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** /neoenchants, run through the server's real dispatcher. */
final class CommandTests {
    private CommandTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("cmd_apply_one", "empty", CommandTests::applyOne);
        catalog.add("cmd_stack_compatibility", "empty", CommandTests::stackCompatibility);
        catalog.add("cmd_apply_all_pickaxe", "empty", CommandTests::applyAllPickaxe);
        catalog.add("cmd_apply_overlevel_preserved", "empty", CommandTests::preserveOverlevel);
        catalog.add("cmd_utilities", "empty", CommandTests::utilities);
        catalog.add("cmd_weapons", "empty", CommandTests::weapons);
        catalog.add("cmd_gear", "empty", CommandTests::gear);
        catalog.add("cmd_unsupported_item", "empty", CommandTests::unsupportedItem);
        catalog.add("cmd_no_enchantments_component", "empty", CommandTests::noEnchantmentsComponent);
        catalog.add("cmd_level_over_max", "empty", CommandTests::levelOverMax);
        catalog.add("cmd_remove_keeps_others", "empty", CommandTests::removeKeepsOthers);
        catalog.add("cmd_permission_denied", "empty", CommandTests::permissionDenied);
        catalog.add("cmd_empty_hand_and_console", "empty", CommandTests::emptyHandAndConsole);
    }

    private static CommandSourceStack withLevel(CommandSourceStack s, int level) {
        //? if >=1.21.11 {
        /*return s.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.forLevel(
            net.minecraft.server.permissions.PermissionLevel.values()[level]));
        *///?} else {
        return s.withPermission(level);
        //?}
    }

    /** Runs the command and returns everything it said, one line per message. */
    static String run(GameTestHelper h, CommandSourceStack base, int level, String command) {
        List<String> out = new ArrayList<>();
        CommandSource capture = new CommandSource() {
            @Override public void sendSystemMessage(Component message) { out.add(message.getString()); }
            @Override public boolean acceptsSuccess() { return true; }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        };
        h.getLevel().getServer().getCommands().performPrefixedCommand(withLevel(base.withSource(capture), level), command);
        return String.join("\n", out);
    }

    private static String run(GameTestHelper h, ServerPlayer p, String command) {
        return run(h, p.createCommandSourceStack(), 2, command);
    }

    private static int level(GameTestHelper h, ServerPlayer p, ResourceKey<Enchantment> key) {
        return EnchantmentHelper.getEnchantmentsForCrafting(p.getMainHandItem()).getLevel(holder(h, key));
    }

    private static int count(ServerPlayer p) {
        return EnchantmentHelper.getEnchantmentsForCrafting(p.getMainHandItem()).size();
    }

    private static void says(GameTestHelper h, String out, String... parts) {
        for (String s : parts) {
            h.assertTrue(out.contains(s), "expected \"" + s + "\" in: " + out);
        }
    }

    static void applyOne(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, tool(h, Items.IRON_PICKAXE));
            says(h, run(h, p, "neoenchants apply vein_mine"), "Applied Vein Mine", "Iron Pickaxe");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 5, "default level is not the max");
            run(h, p, "neoenchants apply vein_mine 2");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 2, "lower level did not overwrite");
            run(h, p, "neoenchants apply vein_mine 4");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 4 && count(p) == 1, "higher level did not overwrite");
            var book = tool(h, Items.ENCHANTED_BOOK, Enchantments.EFFICIENCY, 1);
            hold(p, book);
            says(h, run(h, p, "neoenchants apply vein_mine 1"), "Applied Vein Mine");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 1 && count(p) == 2, "supported book rejected");
            says(h, run(h, p, "neoenchants overlevel vein_mine 7"), "Applied Vein Mine");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 7 && count(p) == 2, "book overlevel failed");
        });
    }

    /** Naming the same axe opts into Vein Mine and vetoes the normally supported Intuition. */
    static void stackCompatibility(GameTestHelper h) {
        withPlayer(h, p -> {
            var vein = holder(h, ModEnchantments.VEIN_MINE);
            var intuition = holder(h, ModEnchantments.INTUITION);
            for (boolean named : new boolean[] {false, true}) {
                var axe = CountingAxe.stack();
                if (named) { axe.set(DataComponents.CUSTOM_NAME, Component.literal("Prospector")); }
                h.assertTrue(!vein.value().isSupportedItem(axe) && intuition.value().isSupportedItem(axe),
                    "fixture must be an ordinary axe by tag");
                h.assertTrue(axe.supportsEnchantment(vein) == named && axe.supportsEnchantment(intuition) != named,
                    "fixture did not change support with its name");

                for (String command : List.of("enchant @s neoenchants:", "neoenchants apply ", "neoenchants overlevel ")) {
                    int rank = command.contains("overlevel") ? 7 : 2;
                    hold(p, axe.copy());
                    String mine = run(h, p, command + "vein_mine " + rank);
                    String xp = run(h, p, command + "intuition " + rank);
                    h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == (named ? rank : 0)
                        && level(h, p, ModEnchantments.INTUITION) == (named ? 0 : rank) && count(p) == 1,
                        command + "ignored stack support (named=" + named + "): " + mine + " / " + xp);
                }

                hold(p, axe.copy());
                String all = run(h, p, "neoenchants apply all");
                says(h, all, named ? "Intuition (wrong item)" : "Vein Mine (wrong item)");
                h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == (named ? 5 : 0)
                    && level(h, p, ModEnchantments.INTUITION) == (named ? 0 : 4)
                    && level(h, p, ModEnchantments.LUMBERJACK) == 2,
                    "apply all ignored stack support (named=" + named + "): " + all);
            }
        });
    }

    static void preserveOverlevel(GameTestHelper h) {
        withPlayer(h, p -> {
            for (String target : List.of("vein_mine", "all")) {
                hold(p, tool(h, Items.IRON_PICKAXE, ModEnchantments.VEIN_MINE, 8));
                String command = "neoenchants apply " + target;
                says(h, run(h, p, command), "Kept Vein Mine", "stored 8, effective 8");
                h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 8, target + " lowered an existing overlevel");
                run(h, p, command + " 6");
                h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 8, target + " allowed an overlevel");
                run(h, p, command + " 2");
                h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 2, target + " ignored an explicit level");
            }
        });
    }

    static void applyAllPickaxe(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, tool(h, Items.IRON_PICKAXE));
            String out = run(h, p, "neoenchants apply all");
            says(h, out, "Lumberjack (wrong item)", "Harvester (wrong item)");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 5 && level(h, p, ModEnchantments.SMELTER) == 1
                && level(h, p, ModEnchantments.ENDER_PULL) == 2 && level(h, p, ModEnchantments.INTUITION) == 4
                && level(h, p, ModEnchantments.PRESERVATION) == 1 && count(p) == 5,
                "wrong set applied: " + out);

            hold(p, tool(h, Items.IRON_PICKAXE));
            out = run(h, p, "neoenchants apply all 3");
            says(h, out, "Smelter (max level 1)", "Ender-Pull (max level 2)", "Preservation (max level 1)");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 3 && level(h, p, ModEnchantments.INTUITION) == 3 && count(p) == 2,
                "wrong set at level 3: " + out);

            hold(p, tool(h, Items.IRON_HELMET));
            out = run(h, p, "neoenchants apply all");
            h.assertTrue(level(h, p, ModEnchantments.CAVESIGHT) == 2 && count(p) == 1, "helmet: " + out);
            hold(p, tool(h, Items.IRON_BOOTS));
            out = run(h, p, "neoenchants apply all");
            h.assertTrue(level(h, p, ModEnchantments.SOFT_STEP) == 1 && count(p) == 1, "boots: " + out);
            hold(p, tool(h, Items.IRON_HOE));
            out = run(h, p, "neoenchants apply all");
            h.assertTrue(level(h, p, ModEnchantments.CULTIVATOR) == 2 && level(h, p, ModEnchantments.HARVESTER) == 2
                && level(h, p, ModEnchantments.ENDER_PULL) == 2 && level(h, p, ModEnchantments.INTUITION) == 4
                && level(h, p, ModEnchantments.PRESERVATION) == 1 && count(p) == 5, "hoe: " + out);
            hold(p, tool(h, Items.IRON_AXE));
            out = run(h, p, "neoenchants apply all");
            h.assertTrue(level(h, p, ModEnchantments.LUMBERJACK) == 2, "axe: " + out);
        });
    }

    static void utilities(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, new ItemStack(Items.SHEARS));
            says(h, run(h, p, "neoenchants apply all"), "Flock II");
            h.assertTrue(level(h, p, ModEnchantments.FLOCK) == 2 && count(p) == 1, "wrong shears enchants");
            hold(p, new ItemStack(Items.RECOVERY_COMPASS));
            says(h, run(h, p, "neoenchants apply wayback"), "Wayback can't go on");
            hold(p, new ItemStack(Items.COMPASS));
            for (String remove : List.of("wayback", "all")) {
                says(h, run(h, p, "neoenchants apply wayback"), "Applied Wayback");
                h.assertTrue(level(h, p, ModEnchantments.WAYBACK) == 1 && count(p) == 1, "wrong compass enchants");
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(p, Level.NETHER, h.getLevel().dimension()));
                h.assertTrue(p.getMainHandItem().has(DataComponents.LODESTONE_TRACKER), "missing compass target");
                says(h, run(h, p, "neoenchants remove " + remove), "Wayback");
                h.assertTrue(count(p) == 0 && !p.getMainHandItem().has(DataComponents.LODESTONE_TRACKER),
                    "compass target survived removal of " + remove);
            }
        });
    }

    static void weapons(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, new ItemStack(Items.MACE));
            String mace = run(h, p, "neoenchants apply all");
            h.assertTrue(level(h, p, ModEnchantments.CONCUSSION) == 2 && count(p) == 4, "mace: " + mace);
            says(h, run(h, p, "neoenchants apply recall"), "Recall can't go on");
            hold(p, tool(h, Items.TRIDENT, Enchantments.LOYALTY, 3));
            says(h, run(h, p, "neoenchants apply recall"), "Applied Recall");
            h.assertTrue(level(h, p, ModEnchantments.RECALL) == 1 && level(h, p, Enchantments.LOYALTY) == 3, "Loyalty changed");
            hold(p, tool(h, Items.TRIDENT, Enchantments.RIPTIDE, 3));
            says(h, run(h, p, "neoenchants apply recall"), "Recall conflicts with Riptide");
            says(h, run(h, p, "neoenchants apply all"), "Recall (conflicts with Riptide)");
            h.assertTrue(level(h, p, ModEnchantments.RECALL) == 0 && level(h, p, Enchantments.RIPTIDE) == 3
                && level(h, p, ModEnchantments.PRESERVATION) == 1, "Riptide conflict affected other enchants");
            //? if >=1.21.11 {
            /*hold(p, new ItemStack(Items.IRON_SPEAR));
            String out = run(h, p, "neoenchants apply all");
            h.assertTrue(level(h, p, ModEnchantments.SHORT_GRIP) == 1 && level(h, p, ModEnchantments.BRACE) == 1
                && count(p) == 5, "spear: " + out);
            *///?} else {
            h.assertTrue(!mace.contains("Short Grip") && !mace.contains("Brace"), "spear enchantment offered on legacy");
            //?}
        });
    }

    static void gear(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, new ItemStack(Items.IRON_CHESTPLATE));
            String chest = run(h, p, "neoenchants apply all");
            h.assertTrue(level(h, p, ModEnchantments.SMOTHERING) == 1 && count(p) == 1, "chestplate: " + chest);
            says(h, run(h, p, "neoenchants remove smothering"), "Removed Smothering");
            //? if >=1.21.11 {
            /*var harnesses = h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ITEM)
                .get(net.minecraft.tags.ItemTags.HARNESSES).orElseThrow();
            hold(p, new ItemStack(harnesses.get(0).value()));
            says(h, run(h, p, "neoenchants apply mooring"), "Applied Mooring");
            h.assertTrue(level(h, p, ModEnchantments.MOORING) == 1 && count(p) == 1, "harness");
            says(h, run(h, p, "neoenchants remove all"), "Mooring");
            hold(p, new ItemStack(Items.IRON_NAUTILUS_ARMOR));
            says(h, run(h, p, "neoenchants apply air_reserves"), "Applied Air Reserves II");
            h.assertTrue(level(h, p, ModEnchantments.AIR_RESERVES) == 2 && count(p) == 1, "nautilus armor");
            says(h, run(h, p, "neoenchants remove air_reserves"), "Removed Air Reserves");
            *///?} else {
            h.assertTrue(!chest.contains("Mooring") && !chest.contains("Air Reserves"), "mount enchantment offered on legacy");
            //?}
            hold(p, new ItemStack(Items.IRON_LEGGINGS));
            says(h, run(h, p, "neoenchants apply all"), "Sure Grip");
            h.assertTrue(level(h, p, ModEnchantments.SURE_GRIP) == 1 && count(p) == 1, "leggings");
            hold(p, new ItemStack(Items.ELYTRA));
            says(h, run(h, p, "neoenchants apply airbrake"), "Airbrake II");
            h.assertTrue(level(h, p, ModEnchantments.AIRBRAKE) == 2, "elytra");
            hold(p, new ItemStack(Items.SHIELD));
            says(h, run(h, p, "neoenchants apply all"), "Bulwark II");
            h.assertTrue(level(h, p, ModEnchantments.BULWARK) == 2 && count(p) == 1, "shield");
            hold(p, new ItemStack(Items.WOLF_ARMOR));
            says(h, run(h, p, "neoenchants apply all"), "Heel", "Retreat");
            h.assertTrue(level(h, p, ModEnchantments.HEEL) == 1 && level(h, p, ModEnchantments.RETREAT) == 1
                && count(p) == 2, "wolf armor");
            says(h, run(h, p, "neoenchants remove heel"), "Removed Heel");
            h.assertTrue(level(h, p, ModEnchantments.RETREAT) == 1 && count(p) == 1, "removing Heel changed Retreat");
        });
    }

    static void unsupportedItem(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, tool(h, Items.IRON_AXE));
            says(h, run(h, p, "neoenchants apply vein_mine"), "Vein Mine can't go on", "Iron Axe");
            h.assertTrue(count(p) == 0, "axe was enchanted");
            hold(p, new ItemStack(Items.STICK));
            says(h, run(h, p, "neoenchants apply all"), "Nothing applied to");
            h.assertTrue(count(p) == 0, "stick was enchanted");
        });
    }

    static void noEnchantmentsComponent(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack pick = tool(h, Items.IRON_PICKAXE);
            pick.remove(DataComponents.ENCHANTMENTS);
            hold(p, pick);
            says(h, run(h, p, "neoenchants apply vein_mine"), "Vein Mine couldn't be applied to", "Iron Pickaxe");
            says(h, run(h, p, "neoenchants apply all"), "Nothing applied", "Vein Mine (couldn't apply)");
            h.assertTrue(!pick.has(DataComponents.ENCHANTMENTS) && count(p) == 0, "enchantments component restored");
        });
    }

    static void levelOverMax(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, tool(h, Items.IRON_PICKAXE, ModEnchantments.VEIN_MINE, 1));
            says(h, run(h, p, "neoenchants apply vein_mine 6"), "only goes up to level 5", "/neoenchants overlevel vein_mine 6");
            run(h, p, "neoenchants apply vein_mine 0");
            h.assertTrue(level(h, p, ModEnchantments.VEIN_MINE) == 1, "rejected level changed the item");
        });
    }

    static void removeKeepsOthers(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, tool(h, Items.IRON_PICKAXE, Enchantments.EFFICIENCY, 3, ModEnchantments.VEIN_MINE, 5,
                ModEnchantments.SMELTER, 1, ModEnchantments.INTUITION, 2));
            says(h, run(h, p, "neoenchants remove smelter"), "Removed Smelter");
            h.assertTrue(level(h, p, ModEnchantments.SMELTER) == 0 && count(p) == 3, "remove one");
            says(h, run(h, p, "neoenchants remove smelter"), "doesn't have Smelter");
            says(h, run(h, p, "neoenchants remove all"), "Vein Mine", "Intuition");
            h.assertTrue(level(h, p, Enchantments.EFFICIENCY) == 3 && count(p) == 1, "remove all touched Efficiency");
            says(h, run(h, p, "neoenchants remove all"), "has no NeoEnchants enchantments");
        });
    }

    static void permissionDenied(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, tool(h, Items.IRON_PICKAXE));
            for (int level = 0; level < 2; level++) {
                String out = run(h, p.createCommandSourceStack(), level, "neoenchants apply vein_mine");
                h.assertTrue(count(p) == 0 && !out.isEmpty() && !out.contains("Applied"),
                    "allowed level " + level + ": " + out);
            }
        });
    }

    static void emptyHandAndConsole(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, ItemStack.EMPTY);
            says(h, run(h, p, "neoenchants apply vein_mine"), "Hold an item");
            says(h, run(h, p, "neoenchants remove all"), "Hold an item");
            says(h, run(h, h.getLevel().getServer().createCommandSourceStack(), 4, "neoenchants apply all"), "player is required");
        });
    }
}
