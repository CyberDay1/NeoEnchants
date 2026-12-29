package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.BlockFixtures.countIs;
import static com.cyberday1.neoenchants.test.BlockFixtures.damage;
import static com.cyberday1.neoenchants.test.BlockFixtures.fill;
import static com.cyberday1.neoenchants.test.BlockFixtures.withWear;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakArea;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.AreaQueue;
import com.cyberday1.neoenchants.common.BlockSearch;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.Tuning;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Vein Mine (4.1). Every test runs a control that the same assertion would fail on if the feature misbehaved. */
final class VeinMineTests {
    private VeinMineTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("vein_cap_per_level", "mid", VeinMineTests::capPerLevel);
        catalog.add("vein_overlevels", "mid", VeinMineTests::overlevels);
        catalog.add("vein_ore_variants", "mid", VeinMineTests::oreVariants);
        catalog.add("vein_mixed_tiers", "mid", VeinMineTests::mixedTiers);
        catalog.add("vein_unbreakable_ore", "mid", VeinMineTests::unbreakableOre);
        catalog.add("vein_unloaded_boundary", "empty", VeinMineTests::unloadedBoundary);
        catalog.add("vein_obsidian", "mid", VeinMineTests::obsidian);
        catalog.add("vein_shovel", "mid", VeinMineTests::shovel);
        catalog.add("vein_shovel_loose", "mid", VeinMineTests::shovelLoose);
        catalog.add("vein_fortune_silk", "mid", VeinMineTests::fortuneSilk);
        catalog.add("vein_durability_stop", "mid", VeinMineTests::durabilityStop);
        catalog.add("vein_custom_wear", "mid", VeinMineTests::customWear);
        catalog.add("vein_sneak", "mid", VeinMineTests::sneak);
        catalog.add("vein_protected_block", "mid", VeinMineTests::protectedBlock);
        catalog.add("vein_smelter_pull", "mid", VeinMineTests::smelterPull);
        catalog.add("vein_dupe_containers_plants", "mid", VeinMineTests::dupeContainersPlants);
    }

    // ---------------------------------------------------------------- helpers

    static ItemStack pick(GameTestHelper h, Object... ench) {
        return tool(h, Items.IRON_PICKAXE, ench);
    }

    // ---------------------------------------------------------------- tests

    /**
     * 125-ore cube, origin in the centre: exactly the level's cap breaks (origin included), the broken set is the
     * nearest one, each block costs 1 durability. Control: no Vein Mine breaks 1.
     */
    static void capPerLevel(GameTestHelper h) {
        List<BlockPos> cube = box(2, 1, 2, 6, 5, 6);
        BlockPos centre = new BlockPos(4, 3, 4);
        withPlayer(h, p -> {
            for (int lvl = 0; lvl <= 5; lvl++) {
                clearWorld(h);
                fill(h, cube, Blocks.IRON_ORE);
                ItemStack tool = lvl == 0 ? pick(h) : pick(h, ModEnchantments.VEIN_MINE, lvl);
                Result r = breakExisting(h, p, centre, tool, null);
                int expect = lvl == 0 ? 1 : Tuning.VEIN_CAPS[lvl - 1];
                int broken = cube.size() - countIs(h, cube, Blocks.IRON_ORE);
                h.assertTrue(broken == expect, "level " + lvl + ": broke " + broken + ", expected " + expect);
                h.assertTrue(r.sessions() == 1 && r.pre().count(Items.RAW_IRON) == (lvl == 0 ? 0 : expect),
                    "level " + lvl + ": buffer " + r.pre().count(Items.RAW_IRON));
                h.assertTrue(world(h, Items.RAW_IRON) == expect && inv(p, Items.RAW_IRON) == 0, "level " + lvl + ": world " + world(h, Items.RAW_IRON));
                h.assertTrue(damage(p) == expect, "level " + lvl + ": damage " + damage(p));
                double maxBroken = 0;
                double minLeft = Double.MAX_VALUE;
                for (BlockPos c : cube) {
                    double d = c.distSqr(centre);
                    if (h.getBlockState(c).is(Blocks.IRON_ORE)) {
                        minLeft = Math.min(minLeft, d);
                    } else {
                        maxBroken = Math.max(maxBroken, d);
                    }
                }
                h.assertTrue(maxBroken <= minLeft, "level " + lvl + ": not nearest-first (" + maxBroken + " > " + minLeft + ")");
            }
            clearWorld(h);
        });
    }

    /** A dense 7x7x7 vein exceeds even the rank X limit. Check both routes with externally supplied levels. */
    static void overlevels(GameTestHelper h) {
        List<BlockPos> cube = box(2, 1, 2, 8, 7, 8);
        BlockPos centre = new BlockPos(5, 4, 5);
        withPlayer(h, p -> {
            ShapeSetting.set(p, StoneShape.OFF);
            for (int rank : new int[] {6, 7, 8, 9, 10, 255}) {
                int expect = 64 + 16 * (Math.min(rank, 10) - 5);
                fill(h, cube, Blocks.IRON_ORE);
                ItemStack pick = pick(h, ModEnchantments.VEIN_MINE, rank);
                Result result = breakArea(h, p, centre, pick);
                h.assertTrue((result.sessions() > 1) == (expect > AreaQueue.blocksPerTick()), "unexpected ore batching");
                h.assertTrue(result.pre().extra().size() == expect - 1 && damage(p) == expect,
                    "rank " + rank + " ore count or wear");
                h.assertTrue(countIs(h, cube, Blocks.IRON_ORE) == cube.size() - expect && world(h, Items.RAW_IRON) == expect,
                    "rank " + rank + " ore rewards");
                clearWorld(h);
                if (rank < 10) { continue; }
                fill(h, cube, Blocks.DIRT);
                breakArea(h, p, centre, spade(h, ModEnchantments.VEIN_MINE, rank));
                h.assertTrue(countIs(h, cube, Blocks.DIRT) == cube.size() - 144 && damage(p) == 144 && world(h, Items.DIRT) == 144,
                    "rank " + rank + " shovel count, wear or drops");
                clearWorld(h);
            }
        });
    }

    /**
     * Iron and deepslate iron chain together (shared c:ores/iron); coal and copper touching the vein stay; an iron ore
     * reachable only through coal stays. Control: starting on the coal breaks only the coal.
     */
    static void oreVariants(GameTestHelper h) {
        withPlayer(h, p -> {
            Block[] line = {Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.COAL_ORE, Blocks.IRON_ORE};
            for (int i = 0; i < line.length; i++) {
                h.setBlock(new BlockPos(2 + i, 1, 3), line[i]);
            }
            h.setBlock(new BlockPos(3, 2, 3), Blocks.COPPER_ORE);
            h.setBlock(new BlockPos(4, 1, 4), Blocks.DEEPSLATE_COPPER_ORE);
            Result r = breakExisting(h, p, new BlockPos(3, 1, 3), pick(h, ModEnchantments.VEIN_MINE, 5), null); // deepslate origin
            for (int i = 0; i < 4; i++) {
                h.assertTrue(h.getBlockState(new BlockPos(2 + i, 1, 3)).isAir(), "iron variant " + i + " not chained");
            }
            h.assertTrue(h.getBlockState(new BlockPos(6, 1, 3)).is(Blocks.COAL_ORE), "coal chained into iron vein");
            h.assertTrue(h.getBlockState(new BlockPos(7, 1, 3)).is(Blocks.IRON_ORE), "iron reached through coal");
            h.assertTrue(h.getBlockState(new BlockPos(3, 2, 3)).is(Blocks.COPPER_ORE), "copper chained into iron vein");
            h.assertTrue(h.getBlockState(new BlockPos(4, 1, 4)).is(Blocks.DEEPSLATE_COPPER_ORE), "deepslate copper chained");
            h.assertTrue(r.pre().count(Items.RAW_IRON) == 4 && r.pre().extra().size() == 3, "iron buffer " + r.pre().drops());
            clearWorld(h);
            Result c = breakExisting(h, p, new BlockPos(6, 1, 3), pick(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(c.pre().extra().isEmpty() && c.pre().count(Items.COAL) == 1, "coal vein " + c.pre().drops());
            h.assertTrue(h.getBlockState(new BlockPos(7, 1, 3)).is(Blocks.IRON_ORE) && h.getBlockState(new BlockPos(3, 2, 3)).is(Blocks.COPPER_ORE),
                "coal vein took another ore");
            clearWorld(h);
        });
    }

    /** All three share c:ores/gold. The stone pick must also stop at the gold between two Nether ores. */
    static void mixedTiers(GameTestHelper h) {
        withPlayer(h, p -> {
            BlockPos centre = new BlockPos(4, 1, 3);
            for (boolean iron : new boolean[] {false, true}) {
                h.setBlock(centre.west(), Blocks.DEEPSLATE_GOLD_ORE);
                h.setBlock(centre, Blocks.NETHER_GOLD_ORE);
                h.setBlock(centre.east(), Blocks.GOLD_ORE);
                h.setBlock(centre.east(2), Blocks.NETHER_GOLD_ORE);
                ItemStack pick = tool(h, iron ? Items.IRON_PICKAXE : Items.STONE_PICKAXE, ModEnchantments.VEIN_MINE, 1);
                Result result = breakExisting(h, p, centre, pick, null);
                h.assertTrue(h.getBlockState(centre).isAir(), "origin stayed");
                h.assertTrue(result.pre().count(Items.RAW_GOLD) == (iron ? 2 : 0), "gold drops " + result.pre().drops());
                h.assertTrue(damage(p) == (iron ? 4 : 1), "damage " + damage(p));
                if (iron) {
                    h.assertTrue(result.pre().extra().size() == 3, "iron pick skipped eligible gold");
                } else {
                    h.assertTrue(h.getBlockState(centre.west()).is(Blocks.DEEPSLATE_GOLD_ORE)
                        && h.getBlockState(centre.east()).is(Blocks.GOLD_ORE)
                        && h.getBlockState(centre.east(2)).is(Blocks.NETHER_GOLD_ORE), "stone pick crossed higher-tier gold");
                }
                clearWorld(h);
            }
        });
    }

    /** The test pack groups iron with an unbreakable block. Never take it or use it as a bridge. */
    static void unbreakableOre(GameTestHelper h) {
        var group = RegistryIds.tag(Registries.BLOCK, "c", "ores/neoenchants_test");
        BlockPos origin = new BlockPos(4, 2, 3);
        withPlayer(h, p -> {
            fill(h, List.of(origin.west(), origin, origin.east(2)), Blocks.IRON_ORE);
            h.setBlock(origin.east(), Blocks.BEDROCK);
            h.assertTrue(h.getBlockState(origin).is(group) && h.getBlockState(origin.east()).is(group), "missing mixed ore tag");
            Result result = breakExisting(h, p, origin, pick(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(result.pre().extra().size() == 1 && h.getBlockState(origin.west()).isAir()
                && h.getBlockState(origin.east()).is(Blocks.BEDROCK) && h.getBlockState(origin.east(2)).is(Blocks.IRON_ORE)
                && damage(p) == 2, "mined through indestructible ore");
            clearWorld(h);
        });
    }

    /** Both scans must stop at unloaded chunks without modifying the terrain. */
    static void unloadedBoundary(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos here = h.absolutePos(BlockPos.ZERO);
        BlockPos edge = new BlockPos(here.getX() | 15, here.getY(), (here.getZ() & ~15) + 8);
        for (int i = 0; i < 128 && level.isLoaded(edge.east()); i++) {
            edge = edge.east(16);
        }
        h.assertTrue(level.isLoaded(edge) && !level.isLoaded(edge.east()), "no loaded chunk boundary");
        BlockPos start = edge.west(10);
        List<BlockPos> vein = BlockSearch.nearest(level, start, 63,
            (p, st) -> p.getX() > start.getX() && p.getY() == start.getY() && p.getZ() == start.getZ());
        h.assertTrue(vein.size() == 10 && vein.getLast().equals(edge) && !level.isLoaded(edge.east()), "vein scan crossed the chunk boundary");

        int edgeZ = edge.getZ();
        Set<BlockPos> crops = new HashSet<>();
        BlockSearch.field(level, edge, st -> true, (pos, state) -> {
            h.assertTrue(crops.add(pos), "visited a field cell twice");
            return pos.getZ() == edgeZ;
        });
        h.assertTrue(crops.contains(edge.west()) && !crops.contains(edge.east()) && !level.isLoaded(edge.east()),
            "crop scan crossed the chunk boundary");
        h.succeed();
    }

    /** Obsidian and crying obsidian vein mine, each only with its own kind. A pickaxe that can't harvest the block breaks just the one. */
    static void obsidian(GameTestHelper h) {
        List<BlockPos> pool = box(2, 1, 2, 5, 1, 5);
        List<BlockPos> crying = box(6, 1, 2, 7, 1, 5);
        withPlayer(h, p -> {
            clearWorld(h);
            fill(h, pool, Blocks.OBSIDIAN);
            fill(h, crying, Blocks.CRYING_OBSIDIAN);
            breakExisting(h, p, pool.get(0), pick(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(countIs(h, pool, Blocks.OBSIDIAN) == pool.size() - 1 && worldItems(h) == 0, "iron pickaxe took the obsidian pool");
            h.setBlock(pool.get(0), Blocks.OBSIDIAN);
            breakExisting(h, p, pool.get(0), tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(countIs(h, pool, Blocks.OBSIDIAN) == 0 && world(h, Items.OBSIDIAN) == pool.size(), "obsidian " + world(h, Items.OBSIDIAN));
            h.assertTrue(countIs(h, crying, Blocks.CRYING_OBSIDIAN) == crying.size(), "crying obsidian chained");
            breakExisting(h, p, crying.get(0), tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(world(h, Items.CRYING_OBSIDIAN) == crying.size(), "crying obsidian " + world(h, Items.CRYING_OBSIDIAN));
            List<BlockPos> gems = box(2, 3, 2, 4, 3, 2);
            fill(h, gems, Blocks.DIAMOND_ORE);
            breakExisting(h, p, gems.get(0), tool(h, Items.STONE_PICKAXE, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(countIs(h, gems, Blocks.DIAMOND_ORE) == 2, "stone pickaxe took the diamond vein");
            clearWorld(h);
        });
    }

    static ItemStack spade(GameTestHelper h, Object... ench) {
        return tool(h, Items.IRON_SHOVEL, ench);
    }

    /** Shovels take connected blocks of one kind, whatever the shape setting. Pickaxes don't chain soil; shovels don't chain ore, stone or paths. */
    static void shovel(GameTestHelper h) {
        List<BlockPos> cube = box(2, 1, 2, 6, 5, 6);
        BlockPos centre = new BlockPos(4, 3, 4);
        withPlayer(h, p -> {
            ShapeSetting.set(p, StoneShape.OFF);
            for (int lvl : new int[] {0, 1, 5}) {
                clearWorld(h);
                fill(h, cube, Blocks.DIRT);
                breakExisting(h, p, centre, lvl == 0 ? spade(h) : spade(h, ModEnchantments.VEIN_MINE, lvl), null);
                int expect = lvl == 0 ? 1 : Tuning.VEIN_CAPS[lvl - 1];
                int broken = cube.size() - countIs(h, cube, Blocks.DIRT);
                h.assertTrue(broken == expect && world(h, Items.DIRT) == expect && damage(p) == expect, "level " + lvl + ": broke " + broken);
            }
            ShapeSetting.set(p, StoneShape.TUNNEL);
            fill(h, cube, Blocks.DIRT);
            p.setShiftKeyDown(true);
            breakExisting(h, p, centre, spade(h, ModEnchantments.VEIN_MINE, 5), null);
            p.setShiftKeyDown(false);
            h.assertTrue(countIs(h, cube, Blocks.DIRT) == cube.size() - 1, "sneaking still chained");
            fill(h, cube, Blocks.DIRT);
            breakExisting(h, p, centre, pick(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(countIs(h, cube, Blocks.DIRT) == cube.size() - 1, "pickaxe chained dirt");

            Block[] single = {Blocks.IRON_ORE, Blocks.STONE, Blocks.NETHERRACK, Blocks.FARMLAND, Blocks.DIRT_PATH, Blocks.SUSPICIOUS_SAND, Blocks.OAK_PLANKS};
            List<BlockPos> row = box(2, 2, 2, 5, 2, 2);
            for (Block b : single) {
                fill(h, cube, Blocks.AIR);
                fill(h, box(2, 1, 2, 5, 1, 2), Blocks.DIRT);
                fill(h, row, b);
                breakExisting(h, p, row.get(0), spade(h, ModEnchantments.VEIN_MINE, 5), null);
                h.assertTrue(countIs(h, row, b) == 3, "shovel chained " + b);
            }
            fill(h, row, Blocks.GRASS_BLOCK);
            breakExisting(h, p, row.get(0), spade(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(countIs(h, row, Blocks.GRASS_BLOCK) == 0 && countIs(h, box(2, 1, 2, 5, 1, 2), Blocks.DIRT) == 4, "grass took dirt with it");
            clearWorld(h);
        });
    }

    /** Falling blocks and layers: every block pays out once, nothing is falling or left in the vein. */
    static void shovelLoose(GameTestHelper h) {
        List<BlockPos> pile = box(2, 2, 2, 5, 4, 5);
        withPlayer(h, p -> {
            clearWorld(h);
            fill(h, box(2, 1, 2, 5, 1, 5), Blocks.STONE);
            for (Block b : new Block[] {Blocks.SAND, Blocks.RED_SAND}) {
                fill(h, pile, b);
                breakExisting(h, p, pile.get(0), spade(h, ModEnchantments.VEIN_MINE, 5), null); // from the bottom
                h.assertTrue(countIs(h, pile, Blocks.AIR) == pile.size() && world(h, b.asItem()) == pile.size(), b + ": " + world(h, b.asItem()));
                clearWorld(h);
            }
            int snow = 0;
            List<BlockPos> floor = box(2, 2, 2, 5, 2, 5);
            for (int i = 0; i < floor.size(); i++) {
                int layers = 1 + i % 8;
                snow += layers;
                h.setBlock(floor.get(i), Blocks.SNOW.defaultBlockState().setValue(BlockStateProperties.LAYERS, layers));
            }
            breakExisting(h, p, floor.get(0), spade(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(countIs(h, floor, Blocks.AIR) == floor.size() && world(h, Items.SNOWBALL) == snow, "snowballs " + world(h, Items.SNOWBALL) + " of " + snow);
            clearWorld(h);
        });
    }

    /**
     * Fortune III rolls per block (every source has its own stack, some above 1); Silk Touch gives one ore block per
     * block. Control: no Fortune gives exactly one raw iron per block.
     */
    static void fortuneSilk(GameTestHelper h) {
        List<BlockPos> slab = box(2, 1, 2, 5, 1, 5);
        withPlayer(h, p -> {
            int total = 0;
            int maxOne = 0;
            for (int run = 0; run < 3; run++) {
                clearWorld(h);
                fill(h, slab, Blocks.IRON_ORE);
                Result r = breakExisting(h, p, new BlockPos(2, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5, Enchantments.FORTUNE, 3), null);
                h.assertTrue(countIs(h, slab, Blocks.IRON_ORE) == 0, "fortune run: vein not cleared");
                for (BlockPos rel : slab) {
                    int n = r.pre().count(Items.RAW_IRON, h.absolutePos(rel));
                    h.assertTrue(n >= 1, "no drop recorded for " + rel);
                    maxOne = Math.max(maxOne, n);
                    total += n;
                }
                h.assertTrue(world(h, Items.RAW_IRON) == r.pre().count(Items.RAW_IRON), "world total != buffer");
            }
            // P(48 Fortune III rolls all give 1) = 0.4^48.
            h.assertTrue(total > 48 && maxOne >= 2, "Fortune not rolled per block: " + total);

            clearWorld(h);
            fill(h, slab, Blocks.IRON_ORE);
            Result silk = breakExisting(h, p, new BlockPos(2, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5, Enchantments.SILK_TOUCH, 1), null);
            h.assertTrue(silk.pre().count(Items.IRON_ORE) == 16 && silk.pre().count(Items.RAW_IRON) == 0, "silk buffer " + silk.pre().drops());
            h.assertTrue(world(h, Items.IRON_ORE) == 16 && worldItems(h) == 16, "silk world");

            clearWorld(h);
            fill(h, slab, Blocks.IRON_ORE);
            Result plain = breakExisting(h, p, new BlockPos(2, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(plain.pre().count(Items.RAW_IRON) == 16 && world(h, Items.RAW_IRON) == 16, "control: no Fortune gave " + plain.pre().count(Items.RAW_IRON));
            clearWorld(h);
        });
    }

    /** 5 durability left: origin + 3 chained, the tool stops at exactly 1 and survives. Control: a fresh pick takes all 20. */
    static void durabilityStop(GameTestHelper h) {
        List<BlockPos> line = box(2, 1, 2, 11, 1, 3);
        withPlayer(h, p -> {
            fill(h, line, Blocks.IRON_ORE);
            ItemStack worn = pick(h, ModEnchantments.VEIN_MINE, 5);
            worn.setDamageValue(worn.getMaxDamage() - 5);
            breakExisting(h, p, new BlockPos(2, 1, 2), worn, null);
            int broken = line.size() - countIs(h, line, Blocks.IRON_ORE);
            ItemStack held = p.getMainHandItem();
            h.assertTrue(held.is(Items.IRON_PICKAXE), "tool broke");
            int remaining = held.getMaxDamage() - held.getDamageValue();
            h.assertTrue(remaining == 1, "durability left " + remaining);
            h.assertTrue(broken == 4, "worn pick broke " + broken);
            clearWorld(h);
            fill(h, line, Blocks.IRON_ORE);
            breakExisting(h, p, new BlockPos(2, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(countIs(h, line, Blocks.IRON_ORE) == 0, "control: fresh pick left " + countIs(h, line, Blocks.IRON_ORE));
            clearWorld(h);
        });
    }

    static void customWear(GameTestHelper h) {
        List<BlockPos> line = box(2, 1, 2, 5, 1, 2);
        withPlayer(h, p -> {
            // damage per block, durability before mining, expected blocks
            for (int[] c : new int[][] {{2, 4, 1}, {2, 5, 2}, {0, 1, 4}}) {
                fill(h, line, Blocks.IRON_ORE);
                ItemStack pick = withWear(pick(h, ModEnchantments.VEIN_MINE, 1), c[0]);
                pick.setDamageValue(pick.getMaxDamage() - c[1]);
                breakExisting(h, p, line.get(0), pick, null);
                h.assertTrue(!pick.isEmpty() && pick.getMaxDamage() - pick.getDamageValue() == c[1] - c[0] * c[2],
                    "wrong durability for cost " + c[0] + ", starting durability " + c[1]);
                h.assertTrue(countIs(h, line, Blocks.AIR) == c[2] && world(h, Items.RAW_IRON) == c[2], "wrong break count at cost " + c[0]);
                clearWorld(h);
            }
        });
    }

    /** Sneaking: one block, Smelter still applies. Control: same break standing up takes the vein. */
    static void sneak(GameTestHelper h) {
        List<BlockPos> line = box(2, 1, 2, 7, 1, 2);
        withPlayer(h, p -> {
            fill(h, line, Blocks.IRON_ORE);
            p.setShiftKeyDown(true);
            Result r = breakExisting(h, p, new BlockPos(2, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5, ModEnchantments.SMELTER, 1), null);
            p.setShiftKeyDown(false);
            h.assertTrue(countIs(h, line, Blocks.IRON_ORE) == 5 && r.pre().extra().isEmpty(), "sneaking still chained");
            h.assertTrue(world(h, Items.IRON_INGOT) == 1 && world(h, Items.RAW_IRON) == 0, "Smelter off while sneaking");
            clearWorld(h);
            breakExisting(h, p, new BlockPos(3, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5, ModEnchantments.SMELTER, 1), null);
            h.assertTrue(countIs(h, line, Blocks.IRON_ORE) == 0 && world(h, Items.IRON_INGOT) == 5, "control: standing chain");
            clearWorld(h);
        });
    }

    /**
     * A claim veto on one block in the vein: it stays, costs no durability, everything else breaks once.
     * Control: no veto takes all 10.
     */
    static void protectedBlock(GameTestHelper h) {
        List<BlockPos> line = box(2, 1, 2, 11, 1, 2);
        BlockPos guarded = new BlockPos(5, 1, 2);
        withPlayer(h, p -> {
            fill(h, line, Blocks.IRON_ORE);
            Result r;
            try (var claim = new BlockClaim(h, guarded)) {
                r = breakExisting(h, p, new BlockPos(2, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5), null);
                h.assertTrue(claim.vetoed(), "claimed block never reached the break event");
            }
            h.assertTrue(h.getBlockState(guarded).is(Blocks.IRON_ORE), "protected block broken");
            h.assertTrue(countIs(h, line, Blocks.IRON_ORE) == 1, "rest of vein: " + countIs(h, line, Blocks.IRON_ORE) + " left");
            h.assertTrue(r.sessions() == 1 && r.pre().count(Items.RAW_IRON) == 9 && world(h, Items.RAW_IRON) == 9, "drops " + world(h, Items.RAW_IRON));
            h.assertTrue(r.pre().count(Items.RAW_IRON, h.absolutePos(guarded)) == 0, "protected block dropped");
            h.assertTrue(damage(p) == 9, "damage " + damage(p));
            clearWorld(h);
            breakExisting(h, p, guarded, pick(h, ModEnchantments.VEIN_MINE, 5), null);
            h.assertTrue(h.getBlockState(guarded).isAir() && world(h, Items.RAW_IRON) == 1, "control: guarded block breaks once unprotected");
            clearWorld(h);
        });
    }

    /** Vein + Fortune + Smelter + Ender-Pull: the whole vein lands in the inventory as ingots. Control: no Smelter pulls raw iron. */
    static void smelterPull(GameTestHelper h) {
        List<BlockPos> vein = box(2, 1, 2, 4, 2, 3);
        withPlayer(h, p -> {
            fill(h, vein, Blocks.IRON_ORE);
            Result r = breakExisting(h, p, new BlockPos(2, 1, 2),
                pick(h, ModEnchantments.VEIN_MINE, 5, Enchantments.FORTUNE, 3, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1), null);
            int raw = r.pre().count(Items.RAW_IRON);
            h.assertTrue(r.pre().extra().size() == 11 && raw >= 12, "vein " + r.pre().extra().size() + ", raw " + raw);
            h.assertTrue(inv(p, Items.IRON_INGOT) == raw && inv(p, Items.RAW_IRON) == 0, "inventory ingots " + inv(p, Items.IRON_INGOT) + " vs " + raw);
            h.assertTrue(worldItems(h) == 0, "items in world");
            fill(h, vein, Blocks.IRON_ORE);
            breakExisting(h, p, new BlockPos(2, 1, 2), pick(h, ModEnchantments.VEIN_MINE, 5, ModEnchantments.ENDER_PULL, 1), null);
            h.assertTrue(inv(p, Items.RAW_IRON) == 12 && worldItems(h) == 0, "control: raw iron pulled " + inv(p, Items.RAW_IRON));
            clearWorld(h);
        });
    }

    /**
     * Test datapack adds barrel and sunflower to vein_mineable. Two barrels with 5 diamonds each: 2 barrels + 10
     * diamonds, never more. Three sunflowers (two-block plants, both halves in the plan): 3 sunflowers.
     */
    static void dupeContainersPlants(GameTestHelper h) {
        withPlayer(h, p -> {
            for (boolean pull : new boolean[] {false, true}) {
                clearWorld(h);
                p.getInventory().clearContent();
                for (int x = 3; x <= 4; x++) {
                    BlockPos rel = new BlockPos(x, 1, 3);
                    h.setBlock(rel, Blocks.BARREL);
                    if (h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof Container c) {
                        c.setItem(0, new ItemStack(Items.DIAMOND, 5));
                    } else {
                        h.fail("barrel has no container");
                    }
                }
                ItemStack tool = pull ? pick(h, ModEnchantments.VEIN_MINE, 5, ModEnchantments.ENDER_PULL, 1) : pick(h, ModEnchantments.VEIN_MINE, 5);
                Result r = breakExisting(h, p, new BlockPos(3, 1, 3), tool, null);
                h.assertTrue(h.getBlockState(new BlockPos(4, 1, 3)).isAir() && r.pre().extra().size() == 1, "second barrel not chained");
                int barrels = world(h, Items.BARREL) + inv(p, Items.BARREL);
                int diamonds = world(h, Items.DIAMOND) + inv(p, Items.DIAMOND);
                h.assertTrue(barrels == 2 && diamonds == 10, (pull ? "pull: " : "") + "barrels " + barrels + ", diamonds " + diamonds);
                h.assertTrue(!pull || inv(p, Items.BARREL) == 2, "barrels not pulled");
            }
            clearWorld(h);
            for (int x = 3; x <= 5; x++) {
                h.setBlock(new BlockPos(x, 1, 6), Blocks.DIRT);
                h.setBlock(new BlockPos(x, 2, 6), Blocks.SUNFLOWER.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
                h.setBlock(new BlockPos(x, 3, 6), Blocks.SUNFLOWER.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            }
            breakExisting(h, p, new BlockPos(3, 2, 6), pick(h, ModEnchantments.VEIN_MINE, 5), null);
            for (int x = 3; x <= 5; x++) {
                h.assertTrue(h.getBlockState(new BlockPos(x, 2, 6)).isAir() && h.getBlockState(new BlockPos(x, 3, 6)).isAir(), "sunflower " + x + " left");
            }
            h.assertTrue(world(h, Items.SUNFLOWER) == 3 && worldItems(h) == 3, "sunflowers " + world(h, Items.SUNFLOWER) + ", items " + worldItems(h));
            clearWorld(h);
        });
    }
}
