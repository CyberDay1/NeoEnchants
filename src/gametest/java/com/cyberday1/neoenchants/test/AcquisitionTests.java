package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.combine;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.holder;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
//? if >=1.21.11 {
/*import net.minecraft.server.level.ServerPlayer;
*///?}
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Enchanting table, book compatibility, loot and ore tags. */
final class AcquisitionTests {
    private AcquisitionTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("table_selection", "empty", AcquisitionTests::tableSelection);
        catalog.add("utility_books", "empty", AcquisitionTests::utilityBooks);
        catalog.add("weapon_books", "empty", AcquisitionTests::weaponBooks);
        catalog.add("gear_books", "empty", AcquisitionTests::gearBooks);
        catalog.add("acquisition_tags", "empty", AcquisitionTests::acquisitionTags);
        catalog.add("ore_tag_coverage", "empty", AcquisitionTests::oreTagCoverage);
    }

    /** Right tool rolls it at some table cost; wrong tool never does. */
    private static void tableSelection(GameTestHelper h) {
        HolderSet.Named<Enchantment> table = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
            .get(EnchantmentTags.IN_ENCHANTING_TABLE).orElseThrow();
        Object[][] cases = {
            {ModEnchantments.VEIN_MINE, Items.IRON_PICKAXE, Items.IRON_AXE},
            {ModEnchantments.VEIN_MINE, Items.IRON_SHOVEL, Items.IRON_HOE},
            {ModEnchantments.LUMBERJACK, Items.IRON_AXE, Items.IRON_PICKAXE},
            {ModEnchantments.SMELTER, Items.IRON_SHOVEL, Items.IRON_HOE},
            {ModEnchantments.ENDER_PULL, Items.IRON_HOE, Items.FISHING_ROD},
            {ModEnchantments.HARVESTER, Items.IRON_HOE, Items.IRON_SHOVEL},
            {ModEnchantments.INTUITION, Items.IRON_SHOVEL, Items.FISHING_ROD},
            {ModEnchantments.ENDER_PULL, Items.IRON_SWORD, Items.SHIELD},
            {ModEnchantments.INTUITION, Items.BOW, Items.SHIELD},
            {ModEnchantments.CAVESIGHT, Items.IRON_HELMET, Items.IRON_CHESTPLATE},
            {ModEnchantments.SOFT_STEP, Items.IRON_BOOTS, Items.IRON_LEGGINGS},
            {ModEnchantments.CULTIVATOR, Items.IRON_HOE, Items.IRON_SHOVEL},
            {ModEnchantments.PRESERVATION, Items.IRON_SWORD, Items.IRON_HELMET},
            {ModEnchantments.PRESERVATION, Items.IRON_PICKAXE, Items.FISHING_ROD},
            {ModEnchantments.WAYBACK, Items.BOOK, Items.RECOVERY_COMPASS},
            {ModEnchantments.FLOCK, Items.BOOK, Items.IRON_HOE},
            {ModEnchantments.SURE_GRIP, Items.IRON_LEGGINGS, Items.IRON_BOOTS},
            {ModEnchantments.SMOTHERING, Items.IRON_CHESTPLATE, Items.ELYTRA},
            {ModEnchantments.AIRBRAKE, Items.BOOK, Items.IRON_CHESTPLATE},
            {ModEnchantments.BULWARK, Items.BOOK, Items.IRON_SWORD},
            {ModEnchantments.HEEL, Items.BOOK, Items.IRON_CHESTPLATE},
            {ModEnchantments.RETREAT, Items.BOOK, Items.IRON_LEGGINGS},
            {ModEnchantments.RECALL, Items.TRIDENT, Items.MACE},
            {ModEnchantments.CONCUSSION, Items.MACE, Items.IRON_AXE},
            //? if >=1.21.11 {
            /*{ModEnchantments.SHORT_GRIP, Items.IRON_SPEAR, Items.TRIDENT},
            {ModEnchantments.BRACE, Items.IRON_SPEAR, Items.IRON_SWORD},
            {ModEnchantments.MOORING, Items.BOOK, Items.SADDLE},
            {ModEnchantments.AIR_RESERVES, Items.BOOK, Items.IRON_HORSE_ARMOR},
            *///?}
        };
        for (Object[] c : cases) {
            @SuppressWarnings("unchecked") ResourceKey<Enchantment> key = (ResourceKey<Enchantment>) c[0];
            Holder<Enchantment> ench = holder(h, key);
            h.assertTrue(rolls(table, new ItemStack((Item) c[1]), ench), key + " never offered on " + c[1]);
            h.assertTrue(!rolls(table, new ItemStack((Item) c[2]), ench), key + " offered on wrong tool " + c[2]);
        }
        h.succeed();
    }

    /** The table can roll these on books. Check the actual survival anvil output for each target. */
    private static void utilityBooks(GameTestHelper h) {
        withPlayer(h, p -> {
            var wayback = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.WAYBACK, 1);
            var flock = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.FLOCK, 1);
            var compass = combine(p, new ItemStack(Items.COMPASS), wayback);
            h.assertTrue(compass.is(Items.COMPASS) && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.WAYBACK, compass) == 1,
                "Wayback book did not enchant a compass");
            h.assertTrue(combine(p, new ItemStack(Items.RECOVERY_COMPASS), wayback).isEmpty(), "Wayback on a recovery compass");
            var shears = combine(p, new ItemStack(Items.SHEARS), flock);
            h.assertTrue(shears.is(Items.SHEARS) && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.FLOCK, shears) == 1,
                "Flock book did not enchant shears");
            var upgraded = combine(p, shears, flock);
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.FLOCK, upgraded) == 2, "Flock I + I failed");
            h.assertTrue(combine(p, new ItemStack(Items.IRON_HOE), flock).isEmpty(), "Flock on a hoe");
        });
    }

    private static void weaponBooks(GameTestHelper h) {
        withPlayer(h, p -> {
            var recall = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.RECALL, 1);
            ItemStack loyalty = tool(h, Items.TRIDENT, Enchantments.LOYALTY, 3);
            var trident = combine(p, loyalty, recall);
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.RECALL, trident) == 1
                && EnchantmentLimits.itemLevel(h.getLevel(), Enchantments.LOYALTY, trident) == 3, "Recall and Loyalty");
            h.assertTrue(combine(p, tool(h, Items.TRIDENT, Enchantments.RIPTIDE, 1), recall).isEmpty(), "Recall on Riptide");
            var mace = combine(p, tool(h, Items.MACE, Enchantments.DENSITY, 3, Enchantments.WIND_BURST, 1),
                tool(h, Items.ENCHANTED_BOOK, ModEnchantments.CONCUSSION, 2));
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.CONCUSSION, mace) == 2, "Concussion on a smash build");
            //? if >=1.21.11 {
            /*var spear = tool(h, Items.IRON_SPEAR, Enchantments.LUNGE, 1);
            spear = combine(p, spear, tool(h, Items.ENCHANTED_BOOK, ModEnchantments.BRACE, 1));
            spear = combine(p, spear, tool(h, Items.ENCHANTED_BOOK, ModEnchantments.SHORT_GRIP, 1));
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.SHORT_GRIP, spear) == 1
                && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.BRACE, spear) == 1
                && EnchantmentLimits.itemLevel(h.getLevel(), Enchantments.LUNGE, spear) == 1, "combined spear");
            *///?} else {
            for (String id : List.of("short_grip", "brace")) {
                h.assertTrue(Mc.enchantment(h.getLevel(), RegistryIds.enchantmentKey(id)).isEmpty(), "unexpected legacy enchantment " + id);
            }
            //?}
        });
    }

    private static void gearBooks(GameTestHelper h) {
        withPlayer(h, p -> {
            var smothering = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.SMOTHERING, 1);
            var chest = combine(p, tool(h, Items.IRON_CHESTPLATE, Enchantments.FIRE_PROTECTION, 4), smothering);
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.SMOTHERING, chest) == 1
                && EnchantmentLimits.itemLevel(h.getLevel(), Enchantments.FIRE_PROTECTION, chest) == 4, "Smothering with Fire Protection");
            h.assertTrue(combine(p, new ItemStack(Items.ELYTRA), smothering).isEmpty(), "Smothering on elytra");
            var grip = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.SURE_GRIP, 1);
            var leggings = combine(p, tool(h, Items.IRON_LEGGINGS, Enchantments.SWIFT_SNEAK, 3), grip);
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.SURE_GRIP, leggings) == 1
                && EnchantmentLimits.itemLevel(h.getLevel(), Enchantments.SWIFT_SNEAK, leggings) == 3, "Sure Grip with Swift Sneak");
            var brake = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.AIRBRAKE, 1);
            var wings = combine(p, tool(h, Items.ELYTRA, Enchantments.MENDING, 1), brake);
            wings = combine(p, wings, brake);
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.AIRBRAKE, wings) == 2
                && EnchantmentLimits.itemLevel(h.getLevel(), Enchantments.MENDING, wings) == 1, "Airbrake II with Mending");
            var ward = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.BULWARK, 2);
            var shield = combine(p, tool(h, Items.SHIELD, Enchantments.UNBREAKING, 3), ward);
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.BULWARK, shield) == 2
                && EnchantmentLimits.itemLevel(h.getLevel(), Enchantments.UNBREAKING, shield) == 3, "Bulwark II with Unbreaking");
            var heel = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.HEEL, 1);
            var retreat = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.RETREAT, 1);
            var wolf = combine(p, combine(p, new ItemStack(Items.WOLF_ARMOR), heel), retreat);
            h.assertTrue(EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.HEEL, wolf) == 1
                && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.RETREAT, wolf) == 1, "wolf armor pair");
            h.assertTrue(combine(p, new ItemStack(Items.IRON_CHESTPLATE), brake).isEmpty()
                && combine(p, new ItemStack(Items.IRON_BOOTS), grip).isEmpty()
                && combine(p, new ItemStack(Items.WOLF_ARMOR), ward).isEmpty()
                && combine(p, new ItemStack(Items.SHIELD), heel).isEmpty()
                && combine(p, new ItemStack(Items.ELYTRA), retreat).isEmpty(), "gear book on wrong item");
            //? if >=1.21.11 {
            /*mountBooks(h, p);
            *///?} else {
            for (String id : List.of("mooring", "air_reserves")) {
                h.assertTrue(Mc.enchantment(h.getLevel(), RegistryIds.enchantmentKey(id)).isEmpty(), "unexpected legacy enchantment " + id);
            }
            //?}
        });
    }

    //? if >=1.21.11 {
    /*private static void mountBooks(GameTestHelper h, ServerPlayer p) {
        var mooring = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.MOORING, 1);
        var reserve = tool(h, Items.ENCHANTED_BOOK, ModEnchantments.AIR_RESERVES, 1);
        var harnesses = h.getLevel().registryAccess().lookupOrThrow(Registries.ITEM).get(net.minecraft.tags.ItemTags.HARNESSES).orElseThrow();
        h.assertTrue(harnesses.size() >= 16, "Missing harness colors");
        for (var harness : harnesses) {
            var result = combine(p, new ItemStack(harness.value()), mooring);
            h.assertTrue(result.is(harness.value()) && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.MOORING, result) == 1,
                "Mooring book failed on " + harness);
        }
        for (var armor : List.of(Items.COPPER_NAUTILUS_ARMOR, Items.IRON_NAUTILUS_ARMOR, Items.GOLDEN_NAUTILUS_ARMOR,
                Items.DIAMOND_NAUTILUS_ARMOR, Items.NETHERITE_NAUTILUS_ARMOR)) {
            var enchanted = combine(p, new ItemStack(armor), reserve);
            var upgraded = combine(p, enchanted, reserve);
            h.assertTrue(enchanted.is(armor) && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.AIR_RESERVES, enchanted) == 1
                && upgraded.is(armor) && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.AIR_RESERVES, upgraded) == 2,
                "Air Reserves upgrade failed on " + armor);
        }
        h.assertTrue(combine(p, new ItemStack(Items.SADDLE), mooring).isEmpty()
            && combine(p, new ItemStack(Items.IRON_NAUTILUS_ARMOR), mooring).isEmpty()
            && combine(p, new ItemStack(Items.IRON_HORSE_ARMOR), reserve).isEmpty()
            && combine(p, new ItemStack(harnesses.get(0).value()), reserve).isEmpty(), "mount book on wrong gear");
    }
    *///?}

    private static boolean rolls(HolderSet.Named<Enchantment> table, ItemStack stack, Holder<Enchantment> ench) {
        for (int cost = 1; cost <= 60; cost++) {
            for (EnchantmentInstance inst : EnchantmentHelper.getAvailableEnchantmentResults(cost, stack, table.stream())) {
                //? if >=1.21.5 {
                /*if (inst.enchantment().equals(ench)) return true;
                *///?} else {
                if (inst.enchantment.equals(ench)) { return true; }
                //?}
            }
        }
        return false;
    }

    private static void acquisitionTags(GameTestHelper h) {
        for (ResourceKey<Enchantment> key : ModEnchantments.ALL) {
            Holder<Enchantment> e = holder(h, key);
            h.assertTrue(e.is(EnchantmentTags.IN_ENCHANTING_TABLE), key + " not in in_enchanting_table");
            h.assertTrue(e.is(EnchantmentTags.TRADEABLE), key + " not tradeable");
            h.assertTrue(e.is(EnchantmentTags.ON_RANDOM_LOOT), key + " not on_random_loot");
            h.assertTrue(!e.is(EnchantmentTags.NON_TREASURE), key + " in non_treasure");
            h.assertTrue(!e.is(EnchantmentTags.ON_MOB_SPAWN_EQUIPMENT), key + " in on_mob_spawn_equipment");
            h.assertTrue(!e.is(EnchantmentTags.ON_TRADED_EQUIPMENT), key + " in on_traded_equipment");
        }
        h.succeed();
    }

    private static void oreTagCoverage(GameTestHelper h) {
        TagKey<Block> vein = RegistryIds.tag(Registries.BLOCK, "neoenchants", "vein_mineable");
        TagKey<Block> ironOres = RegistryIds.tag(Registries.BLOCK, "c", "ores/iron");
        for (Block b : List.of(Blocks.COAL_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE,
                Blocks.ANCIENT_DEBRIS, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.COPPER_ORE, Blocks.LAPIS_ORE, Blocks.REDSTONE_ORE, Blocks.EMERALD_ORE)) {
            h.assertTrue(b.defaultBlockState().is(vein), b + " not vein_mineable");
        }
        h.assertTrue(!Blocks.STONE.defaultBlockState().is(vein), "stone is vein_mineable");
        h.assertTrue(Blocks.IRON_ORE.defaultBlockState().is(ironOres) && Blocks.DEEPSLATE_IRON_ORE.defaultBlockState().is(ironOres),
            "c:ores/iron misses a variant");
        h.succeed();
    }
}
