package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.BlockFixtures.countIs;
import static com.cyberday1.neoenchants.test.BlockFixtures.damage;
import static com.cyberday1.neoenchants.test.BlockFixtures.fill;
import static com.cyberday1.neoenchants.test.BlockFixtures.withWear;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.holder;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.Tunnels;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
//? if >=26.2 {
/*import net.minecraft.advancements.predicates.BlockPredicate;
*///?} else if >=1.21.11 {
/*import net.minecraft.advancements.criterion.BlockPredicate;
*///?} else {
import net.minecraft.advancements.critereon.BlockPredicate;
//?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Vein Mine on stone. Expected cells are written out by coordinate, never taken from the code under test. */
final class ShapeTests {
    private static final float SOUTH = 0;
    private static final float WEST = 90;
    private static final float NORTH = 180;
    private static final float EAST = -90;
    /** Stone the south-facing tests dig into; the player stands at z 0. */
    private static final List<BlockPos> ROCK = box(4, 1, 1, 12, 14, 15);

    private ShapeTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("shape_default_tunnel", "mid", ShapeTests::defaultTunnel);
        catalog.add("shape_multi_tool", "mid", ShapeTests::multiTool);
        catalog.add("shape_adventure_wear", "mid", ShapeTests::adventureWear);
        catalog.add("shape_delayed_stale", "mid", ShapeControlTests::stale);
        catalog.add("shape_overlevels", "big", ShapeTests::overlevels);
        catalog.add("shape_narrow", "mid", ShapeTests::narrow);
        catalog.add("shape_stairs", "mid", ShapeTests::stairs);
        catalog.add("shape_directions", "mid", ShapeTests::directions);
        catalog.add("shape_floor_and_ceiling", "mid", ShapeTests::floorAndCeiling);
        catalog.add("shape_feet_level", "mid", ShapeTests::feetLevel);
        catalog.add("shape_leaves_ores", "mid", ShapeTests::leavesOres);
        catalog.add("shape_ore_origin_veins", "mid", ShapeTests::oreOriginVeins);
        catalog.add("shape_untagged_blocks", "mid", ShapeTests::untaggedBlocks);
        catalog.add("shape_off", "mid", ShapeTests::off);
        catalog.add("shape_sneak", "mid", ShapeTests::sneaking);
        catalog.add("shape_durability_stop", "mid", ShapeTests::durability);
        catalog.add("shape_protected_block", "mid", ShapeTests::guarded);
        catalog.add("shape_hardness", "mid", ShapeTests::hardness);
        catalog.add("shape_smelter_pull", "mid", ShapeTests::smelterAndPull);
        catalog.add("shape_hit_face", "mid", h -> ShapeControlTests.boundary(h, false));
        catalog.add("shape_delayed_hit_face", "mid", h -> ShapeControlTests.boundary(h, true));
        catalog.add("shape_correlated", "empty", ShapeControlTests::correlated);
        catalog.add("shape_throttled", "mid", ShapeControlTests::throttled);
        catalog.add("shape_persistence", "empty", ShapeControlTests::persistence);
        catalog.add("shape_command", "empty", ShapeControlTests::command);
        catalog.add("shape_scroll_input", "empty", ShapeControlTests::scrollInput);
        catalog.add("shape_scroll_channel", "empty", ShapeControlTests::scrollChannel);
        catalog.add("shape_scroll_and_packets", "empty", ShapeControlTests::scrollAndPackets);
        catalog.add("shape_outline", "empty", ShapeTests::outline);
    }

    // ---------------------------------------------------------------- helpers

    /** Puts the player's feet in the middle of {@code feet}, looking along yaw/pitch. */
    private static void stand(GameTestHelper h, ServerPlayer p, BlockPos feet, float yaw, float pitch) {
        BlockPos a = h.absolutePos(feet);
        p.setPos(a.getX() + 0.5, a.getY(), a.getZ() + 0.5);
        p.setYRot(yaw);
        p.setXRot(pitch);
    }

    private static ItemStack vein(GameTestHelper h, int level) {
        return tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, level);
    }

    private static Set<BlockPos> gone(GameTestHelper h, List<BlockPos> area) {
        Set<BlockPos> out = new HashSet<>();
        for (BlockPos p : area) {
            if (h.getBlockState(p).isAir()) {
                out.add(p);
            }
        }
        return out;
    }

    /** Breaks {@code origin}, checks exactly {@code expected} is gone from {@code area} at 1 durability each, then refills. */
    private static Result dig(GameTestHelper h, ServerPlayer p, List<BlockPos> area, BlockPos origin, int level, List<BlockPos> expected, String what) {
        clearWorld(h);
        Result r = breakExisting(h, p, origin, vein(h, level), null);
        Set<BlockPos> gone = gone(h, area);
        Set<BlockPos> want = new HashSet<>(expected);
        if (!gone.equals(want)) {
            Set<BlockPos> extra = new HashSet<>(gone);
            Set<BlockPos> missing = new HashSet<>(want);
            extra.removeAll(want);
            missing.removeAll(gone);
            h.fail(what + ": unexpected " + extra + ", missing " + missing);
        }
        h.assertTrue(damage(p) == want.size(), what + ": damage " + damage(p) + " for " + want.size());
        h.assertTrue(r.sessions() == 1 && r.pre().extra().size() == want.size() - 1, what + ": extra " + r.pre().extra().size());
        fill(h, List.copyOf(gone), Blocks.STONE);
        clearWorld(h);
        return r;
    }

    // ---------------------------------------------------------------- shapes

    /** Denied blocks cannot spend the last available extra break in a mixed Adventure preview. */
    static void adventureWear(GameTestHelper h) {
        withPlayer(h, p -> {
            var at = new BlockPos(8, 6, 1);
            var origin = h.absolutePos(at);
            h.setBlock(at, Blocks.STONE);
            h.setBlock(at.east(), Blocks.ANDESITE);
            h.setBlock(at.west(), Blocks.STONE);
            p.setGameMode(GameType.ADVENTURE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            var pick = vein(h, 1);
            pick.setDamageValue(pick.getMaxDamage() - 3);
            //? if >=1.21.11 {
            /*var stone = BlockPredicate.Builder.block().of(BuiltInRegistries.BLOCK, Blocks.STONE).build();
            var permission = new AdventureModePredicate(List.of(stone));
            *///?} else {
            var stone = BlockPredicate.Builder.block().of(Blocks.STONE).build();
            var permission = new AdventureModePredicate(List.of(stone), true);
            //?}
            pick.set(DataComponents.CAN_BREAK, permission);
            PlayerFixtures.hold(p, pick);
            var plan = Tunnels.plan(p, h.getLevel(), origin, h.getBlockState(at), StoneShape.TUNNEL, 1, Direction.NORTH);
            h.assertTrue(plan.equals(List.of(origin.west())), "permission consumed preview wear: " + plan);
            h.assertTrue(p.gameMode.destroyBlock(origin) && h.getBlockState(at.west()).isAir()
                && h.getBlockState(at.east()).is(Blocks.ANDESITE) && pick.getMaxDamage() - pick.getDamageValue() == 1,
                "Adventure cut differed from preview");
            clearWorld(h);
        });
    }

    /** The fixture gives the golden pick both tool tags and makes diorite shovel-mineable. */
    static void multiTool(GameTestHelper h) {
        withPlayer(h, p -> {
            var line = box(6, 6, 1, 10, 6, 1);
            fill(h, line, Blocks.DIORITE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            var eye = new BlockPos(8, 6, 1);
            var pos = h.absolutePos(eye);
            var state = h.getBlockState(eye);
            PlayerFixtures.hold(p, tool(h, Items.IRON_PICKAXE, ModEnchantments.VEIN_MINE, 1));
            h.assertTrue(Tunnels.plan(p, h.getLevel(), pos, state, StoneShape.TUNNEL, 1).size() == 2, "control shape");
            ItemStack both = tool(h, Items.GOLDEN_PICKAXE, ModEnchantments.VEIN_MINE, 1);
            PlayerFixtures.hold(p, both);
            h.assertTrue(Tunnels.plan(p, h.getLevel(), pos, state, StoneShape.TUNNEL, 1).isEmpty(), "drew a tunnel for a soil chain");
            breakExisting(h, p, eye, both, null);
            h.assertTrue(gone(h, line).size() == line.size(), "did not use the shovel chain");
            clearWorld(h);
        });
    }

    /** A player who never chose a shape gets the 3x3, one block deeper per level, floor at their feet. Control: no Vein Mine breaks 1. */
    static void defaultTunnel(GameTestHelper h) {
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            BlockPos eye = new BlockPos(8, 6, 1);
            for (int lvl = 1; lvl <= 5; lvl++) {
                Result r = dig(h, p, ROCK, eye, lvl, box(7, 5, 1, 9, 7, lvl), "level " + lvl);
                h.assertTrue(r.pre().count(Items.COBBLESTONE) == 9 * lvl, "level " + lvl + ": cobble " + r.pre().count(Items.COBBLESTONE));
            }
            breakExisting(h, p, eye, tool(h, Items.DIAMOND_PICKAXE), null);
            h.assertTrue(gone(h, ROCK).equals(Set.of(eye)), "control: plain pick dug " + gone(h, ROCK));
            clearWorld(h);
        });
    }

    /** The preview and server must agree at the limit and with an oversized externally supplied level. */
    static void overlevels(GameTestHelper h) {
        withPlayer(h, p -> {
            BlockPos eye = new BlockPos(8, 23, 1);
            stand(h, p, new BlockPos(8, 22, 0), SOUTH, 0);
            for (StoneShape shape : List.of(StoneShape.TUNNEL, StoneShape.NARROW, StoneShape.STAIRS_UP, StoneShape.STAIRS_DOWN)) {
                ShapeSetting.set(p, shape);
                List<BlockPos> expected = new ArrayList<>();
                BlockPos beyond;
                if (shape == StoneShape.TUNNEL) {
                    expected.addAll(box(7, 22, 1, 9, 24, 10));
                    beyond = new BlockPos(8, 23, 11);
                } else if (shape == StoneShape.NARROW) {
                    expected.addAll(box(8, 22, 1, 8, 23, 30));
                    beyond = new BlockPos(8, 23, 31);
                } else {
                    int sign = shape == StoneShape.STAIRS_UP ? 1 : -1;
                    for (int z = 1; z <= 20; z++) {
                        int floor = 22 + z * sign;
                        expected.addAll(box(8, floor, z, 8, floor + 2, z));
                    }
                    beyond = new BlockPos(8, 23 + 20 * sign, 21);
                }
                List<BlockPos> area = new ArrayList<>(expected);
                area.add(beyond);
                fill(h, area, Blocks.STONE);
                for (int rank : new int[] {10, 255}) {
                    String what = shape + " rank " + rank;
                    List<BlockPos> cells = Tunnels.cells(shape, rank, eye, Direction.NORTH, Direction.SOUTH, 22);
                    h.assertTrue(cells.size() == expected.size() && new HashSet<>(cells).containsAll(expected), what + " unbounded geometry");
                    p.setItemInHand(InteractionHand.MAIN_HAND, vein(h, rank));
                    List<BlockPos> preview = Tunnels.plan(p, h.getLevel(), h.absolutePos(eye), h.getBlockState(eye), shape, rank);
                    Result actual = dig(h, p, area, eye, rank, expected, what);
                    h.assertTrue(preview.equals(actual.pre().extra()), what + " preview mismatch");
                }
                fill(h, area, Blocks.AIR);
            }
        });
    }

    static void narrow(GameTestHelper h) {
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            ShapeSetting.set(p, StoneShape.NARROW);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            for (int lvl = 1; lvl <= 5; lvl++) {
                dig(h, p, ROCK, new BlockPos(8, 6, 1), lvl, box(8, 5, 1, 8, 6, 3 * lvl), "level " + lvl);
            }
        });
    }

    /** Up: the first floor is one above the feet and climbs. Down: one below and descends. Always 3 high, 2 steps per level. */
    static void stairs(GameTestHelper h) {
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            for (int lvl = 1; lvl <= 5; lvl++) {
                List<BlockPos> up = new ArrayList<>();
                List<BlockPos> down = new ArrayList<>();
                for (int i = 0; i < 2 * lvl; i++) {
                    up.addAll(box(8, 3 + i, 1 + i, 8, 5 + i, 1 + i));
                    down.addAll(box(8, 11 - i, 1 + i, 8, 13 - i, 1 + i));
                }
                ShapeSetting.set(p, StoneShape.STAIRS_UP);
                stand(h, p, new BlockPos(8, 2, 0), SOUTH, 0);
                dig(h, p, ROCK, new BlockPos(8, 3, 1), lvl, up, "up " + lvl);
                ShapeSetting.set(p, StoneShape.STAIRS_DOWN);
                stand(h, p, new BlockPos(8, 12, 0), SOUTH, 0);
                dig(h, p, ROCK, new BlockPos(8, 13, 1), lvl, down, "down " + lvl);
            }
        });
    }

    /** Level II 3x3 into each side of a cube goes away from the player. */
    static void directions(GameTestHelper h) {
        List<BlockPos> cube = box(4, 4, 4, 12, 12, 12);
        withPlayer(h, p -> {
            fill(h, cube, Blocks.STONE);
            stand(h, p, new BlockPos(8, 7, 3), SOUTH, 0);
            dig(h, p, cube, new BlockPos(8, 8, 4), 2, box(7, 7, 4, 9, 9, 5), "south");
            stand(h, p, new BlockPos(8, 7, 13), NORTH, 0);
            dig(h, p, cube, new BlockPos(8, 8, 12), 2, box(7, 7, 11, 9, 9, 12), "north");
            stand(h, p, new BlockPos(3, 7, 8), EAST, 0);
            dig(h, p, cube, new BlockPos(4, 8, 8), 2, box(4, 7, 7, 5, 9, 9), "east");
            stand(h, p, new BlockPos(13, 7, 8), WEST, 0);
            dig(h, p, cube, new BlockPos(12, 8, 8), 2, box(11, 7, 7, 12, 9, 9), "west");
            // The face hit counts, not the yaw: looking mostly east, but at the north face.
            stand(h, p, new BlockPos(7, 7, 3), -50, 0);
            dig(h, p, cube, new BlockPos(8, 8, 4), 1, box(7, 7, 4, 9, 9, 4), "oblique");
        });
    }

    /** Tunnels become shafts; stairs run the way the player faces. */
    static void floorAndCeiling(GameTestHelper h) {
        List<BlockPos> cube = box(4, 4, 4, 12, 12, 12);
        BlockPos floor = new BlockPos(8, 12, 8);
        BlockPos ceiling = new BlockPos(8, 4, 8);
        withPlayer(h, p -> {
            fill(h, cube, Blocks.STONE);
            stand(h, p, new BlockPos(8, 13, 8), SOUTH, 90);
            dig(h, p, cube, floor, 2, box(7, 11, 7, 9, 12, 9), "3x3 down");
            ShapeSetting.set(p, StoneShape.NARROW);
            dig(h, p, cube, floor, 1, box(8, 10, 8, 8, 12, 9), "narrow down");
            ShapeSetting.set(p, StoneShape.STAIRS_DOWN);
            dig(h, p, cube, floor, 1, List.of(floor, new BlockPos(8, 11, 9), new BlockPos(8, 12, 9)), "stairs down from floor");
            stand(h, p, new BlockPos(8, 1, 8), SOUTH, -90);
            ShapeSetting.set(p, StoneShape.TUNNEL);
            dig(h, p, cube, ceiling, 2, box(7, 4, 7, 9, 5, 9), "3x3 up");
            ShapeSetting.set(p, StoneShape.STAIRS_UP);
            dig(h, p, cube, ceiling, 1, List.of(ceiling, new BlockPos(8, 4, 9), new BlockPos(8, 5, 9)), "stairs up from ceiling");
        });
    }

    /** Any origin within reach of the floor gives the same tunnel; one below or far above moves it just enough to include the origin. */
    static void feetLevel(GameTestHelper h) {
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            BlockPos feet = new BlockPos(8, 6, -2); // far enough back to see side faces only
            int[][] cases = {{6, 6}, {7, 6}, {8, 6}, {9, 7}, {5, 5}}; // {origin y, floor y}
            for (int[] c : cases) {
                BlockPos origin = new BlockPos(8, c[0], 1);
                stand(h, p, feet, SOUTH, 0);
                Vec3 to = Vec3.atCenterOf(h.absolutePos(origin)).subtract(p.getEyePosition());
                p.setXRot((float) -Math.toDegrees(Math.atan2(to.y, to.z)));
                dig(h, p, ROCK, origin, 1, box(7, c[1], 1, 9, c[1] + 2, 1), "origin y " + c[0]);
            }
            // 15/16 of a block down (path, soul sand) still counts as the same floor.
            stand(h, p, feet, SOUTH, 0);
            p.setPos(p.getX(), p.getY() - 0.0625, p.getZ());
            dig(h, p, ROCK, new BlockPos(8, 7, 1), 1, box(7, 6, 1, 9, 8, 1), "on a path block");
        });
    }

    // ---------------------------------------------------------------- what it may take

    static void leavesOres(GameTestHelper h) {
        List<BlockPos> ores = List.of(new BlockPos(7, 5, 1), new BlockPos(8, 6, 2), new BlockPos(9, 7, 3));
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            fill(h, ores, Blocks.IRON_ORE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            List<BlockPos> want = new ArrayList<>(box(7, 5, 1, 9, 7, 3));
            want.removeAll(ores);
            Result r = dig(h, p, ROCK, new BlockPos(8, 6, 1), 3, want, "ores in the way");
            h.assertTrue(countIs(h, ores, Blocks.IRON_ORE) == 3 && r.pre().count(Items.RAW_IRON) == 0, "ore taken");
        });
    }

    /** With any shape selected an ore origin takes its vein and no stone. */
    static void oreOriginVeins(GameTestHelper h) {
        List<BlockPos> vein = box(8, 6, 1, 9, 7, 3);
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            for (StoneShape shape : StoneShape.values()) {
                ShapeSetting.set(p, shape);
                fill(h, vein, Blocks.IRON_ORE);
                Result r = dig(h, p, ROCK, new BlockPos(8, 6, 1), 5, vein, "ore with " + shape);
                h.assertTrue(r.pre().count(Items.RAW_IRON) == 12, "ore with " + shape + ": raw iron " + r.pre().count(Items.RAW_IRON));
            }
        });
    }

    /** Crafted blocks stay, shield what is behind them, and never start a shape. */
    static void untaggedBlocks(GameTestHelper h) {
        BlockPos eye = new BlockPos(8, 6, 1);
        BlockPos cobble = new BlockPos(7, 5, 1);
        List<BlockPos> wall = box(4, 1, 3, 12, 14, 3);
        withPlayer(h, p -> {
            for (Block b : List.of(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_BRICKS,
                    Blocks.SANDSTONE, Blocks.OBSIDIAN, Blocks.IRON_ORE)) {
                h.assertTrue(!b.defaultBlockState().is(Tunnels.TAG), b + " is tunnelable");
            }
            for (Block b : List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRANITE, Blocks.TUFF, Blocks.NETHERRACK, Blocks.BLACKSTONE, Blocks.END_STONE)) {
                h.assertTrue(b.defaultBlockState().is(Tunnels.TAG), b + " is not tunnelable");
            }
            fill(h, ROCK, Blocks.STONE);
            fill(h, wall, Blocks.STONE_BRICKS);
            h.setBlock(cobble, Blocks.COBBLESTONE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            List<BlockPos> want = new ArrayList<>(box(7, 5, 1, 9, 7, 2));
            want.remove(cobble);
            dig(h, p, ROCK, eye, 5, want, "brick wall");
            h.assertTrue(countIs(h, wall, Blocks.STONE_BRICKS) == wall.size(), "bricks broken");
            h.setBlock(eye, Blocks.COBBLESTONE);
            dig(h, p, ROCK, eye, 5, List.of(eye), "cobblestone origin");
        });
    }

    static void off(GameTestHelper h) {
        BlockPos eye = new BlockPos(8, 6, 1);
        List<BlockPos> vein = box(8, 6, 1, 8, 6, 5);
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            ShapeSetting.set(p, StoneShape.OFF);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            dig(h, p, ROCK, eye, 5, List.of(eye), "stone while off");
            fill(h, vein, Blocks.IRON_ORE);
            dig(h, p, ROCK, eye, 5, vein, "ore while off");
        });
    }

    static void sneaking(GameTestHelper h) {
        BlockPos eye = new BlockPos(8, 6, 1);
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            p.setShiftKeyDown(true);
            dig(h, p, ROCK, eye, 5, List.of(eye), "sneaking");
            p.setShiftKeyDown(false);
            dig(h, p, ROCK, eye, 1, box(7, 5, 1, 9, 7, 1), "control: standing");
        });
    }

    /** Compare the pre-break outline positions with actual extras for two wear costs. */
    static void durability(GameTestHelper h) {
        BlockPos eye = new BlockPos(8, 6, 1);
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            BlockPos origin = h.absolutePos(eye);
            for (int cost : new int[] {1, 2}) {
                ItemStack worn = withWear(vein(h, 5), cost);
                worn.setDamageValue(worn.getMaxDamage() - 5);
                p.setItemInHand(InteractionHand.MAIN_HAND, worn);
                List<BlockPos> preview = Tunnels.plan(p, h.getLevel(), origin, h.getBlockState(eye), StoneShape.TUNNEL, 5);
                Result r = breakExisting(h, p, eye, worn, null);
                ItemStack held = p.getMainHandItem();
                Set<BlockPos> gone = gone(h, ROCK);
                int remaining = held.getMaxDamage() - held.getDamageValue();
                h.assertTrue(held.is(Items.DIAMOND_PICKAXE) && remaining == 1, "durability left " + remaining);
                h.assertTrue(gone.size() == 4 / cost && gone.stream().allMatch(b -> b.distManhattan(eye) <= 1), "worn pick dug " + gone);
                h.assertTrue(preview.equals(r.pre().extra()), "preview " + preview + " vs actual " + r.pre().extra());
                fill(h, List.copyOf(gone), Blocks.STONE);
                clearWorld(h);
            }
            ItemStack pick = vein(h, 5);
            pick.setDamageValue(pick.getMaxDamage() - 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, pick);
            h.assertTrue(Tunnels.plan(p, h.getLevel(), origin, h.getBlockState(eye), StoneShape.TUNNEL, 5).isEmpty(), "one break drawn as a tunnel");
            pick.enchant(holder(h, Enchantments.UNBREAKING), 3);
            h.assertTrue(Tunnels.plan(p, h.getLevel(), origin, h.getBlockState(eye), StoneShape.TUNNEL, 5).size() == 44, "Unbreaking preview omitted possible extras");
        });
    }

    static void guarded(GameTestHelper h) {
        BlockPos kept = new BlockPos(9, 5, 1);
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            List<BlockPos> want = new ArrayList<>(box(7, 5, 1, 9, 7, 2));
            want.remove(kept);
            try (var claim = new BlockClaim(h, kept)) {
                dig(h, p, ROCK, new BlockPos(8, 6, 1), 2, want, "claimed block");
                h.assertTrue(claim.vetoed(), "claimed block never reached the break event");
            }
        });
    }

    /** Up to twice as hard as the origin: stone takes deepslate, netherrack leaves blackstone. */
    static void hardness(GameTestHelper h) {
        BlockPos eye = new BlockPos(8, 6, 1);
        BlockPos other = new BlockPos(8, 5, 1);
        List<BlockPos> all = box(7, 5, 1, 9, 7, 1);
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            h.setBlock(other, Blocks.DEEPSLATE);
            dig(h, p, ROCK, eye, 1, all, "stone + deepslate");
            fill(h, all, Blocks.NETHERRACK);
            h.setBlock(other, Blocks.BLACKSTONE);
            List<BlockPos> want = new ArrayList<>(all);
            want.remove(other);
            dig(h, p, ROCK, eye, 1, want, "netherrack + blackstone");
        });
    }

    static void smelterAndPull(GameTestHelper h) {
        withPlayer(h, p -> {
            fill(h, ROCK, Blocks.STONE);
            clearWorld(h);
            stand(h, p, new BlockPos(8, 5, 0), SOUTH, 0);
            breakExisting(h, p, new BlockPos(8, 6, 1),
                tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 5, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1), null);
            h.assertTrue(inv(p, Items.STONE) == 45 && inv(p, Items.COBBLESTONE) == 0 && worldItems(h) == 0,
                "stone pulled " + inv(p, Items.STONE) + ", world " + worldItems(h));
        });
    }

    /** Preview edges: 12 for a block, 28 for a flat 3x3, and 22 for an L of three (the inner corner is drawn). */
    static void outline(GameTestHelper h) {
        h.assertTrue(Tunnels.outline(Set.of(BlockPos.ZERO)).size() == 12, "single block");
        h.assertTrue(Tunnels.outline(new HashSet<>(box(0, 0, 0, 2, 2, 0))).size() == 28, "3x3");
        Set<Tunnels.Edge> l = Tunnels.outline(Set.of(BlockPos.ZERO, new BlockPos(1, 0, 0), new BlockPos(0, 1, 0)));
        h.assertTrue(l.size() == 22 && l.contains(new Tunnels.Edge(new BlockPos(1, 1, 0), Direction.Axis.Z)), "L shape " + l.size());
        h.assertTrue(Tunnels.outline(new HashSet<>(box(0, 0, 0, 2, 2, 9))).size() == 64, "3x3x10 outline");
        // Every arrangement of the four blocks touching a Z edge. Opposite pairs meet only at the edge.
        for (int mask = 0; mask < 16; mask++) {
            Set<BlockPos> around = new HashSet<>();
            for (int i = 0; i < 4; i++) {
                if ((mask & (1 << i)) != 0) {
                    around.add(new BlockPos(i & 1, i >> 1, 0));
                }
            }
            boolean visible = Integer.bitCount(mask) % 2 == 1 || mask == 6 || mask == 9;
            h.assertTrue(Tunnels.outline(around).contains(new Tunnels.Edge(new BlockPos(1, 1, 0), Direction.Axis.Z)) == visible,
                "edge with neighbours " + mask);
        }
        h.succeed();
    }
}
