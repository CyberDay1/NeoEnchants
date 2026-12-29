package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.TreeFixtures.SY;
import static com.cyberday1.neoenchants.test.TreeFixtures.axe;
import static com.cyberday1.neoenchants.test.TreeFixtures.chop;
import static com.cyberday1.neoenchants.test.TreeFixtures.floor;
import static com.cyberday1.neoenchants.test.TreeFixtures.grow;
import static com.cyberday1.neoenchants.test.TreeFixtures.leaf;
import static com.cyberday1.neoenchants.test.TreeFixtures.scanBox;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.test.TreeFixtures.Chop;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;

/** Lumberjack protection around buildings, plus controls for natural slopes and worldgen-only trunks. */
final class LumberjackBuildSafetyTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    private LumberjackBuildSafetyTests() {}

    /** 5x5 oak-log walls, 4 high. */
    private static List<BlockPos> house(GameTestHelper h, int x0, int z0, boolean persistentRoof) {
        List<BlockPos> walls = new ArrayList<>();
        for (int y = 2; y <= 5; y++) {
            for (int x = x0; x < x0 + 5; x++) {
                for (int z = z0; z < z0 + 5; z++) {
                    if (x == x0 || x == x0 + 4 || z == z0 || z == z0 + 4) {
                        h.setBlock(new BlockPos(x, y, z), Blocks.OAK_LOG);
                        walls.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        for (int x = x0; x < x0 + 5; x++) {
            for (int z = z0; z < z0 + 5; z++) {
                h.setBlock(new BlockPos(x, 6, z), leaf(persistentRoof));
            }
        }
        return walls;
    }

    /**
     * A log house with a player-placed (persistent) leaf roof doesn't fell, nor does the same house under natural
     * leaves (it rests on the ground everywhere). Controls: a one-column "tree" with natural leaves fells; the same
     * column under persistent leaves doesn't.
     */
    static void logHouse(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        List<BlockPos> houseA = house(h, 3, 3, true);
        List<BlockPos> houseB = house(h, 18, 3, false);
        withPlayer(h, p -> {
            for (List<BlockPos> house : List.of(houseA, houseB)) {
                for (BlockPos origin : List.of(house.get(2), house.get(house.size() / 2))) {
                    if (!h.getBlockState(origin).is(Blocks.OAK_LOG)) { continue; }
                    Chop c = chop(h, p, origin, axe(h));
                    h.assertTrue(!"felled".equals(c.report().verdict()) && c.r().pre().extra().isEmpty(), "house felled from " + origin + ": " + c.report().verdict());
                    for (BlockPos w : house) {
                        h.assertTrue(w.equals(origin) || h.getBlockState(w).is(Blocks.OAK_LOG), "wall log gone at " + w);
                    }
                    h.setBlock(origin, Blocks.OAK_LOG);
                }
            }
            // Persistent leaves at the bottom layers also signal a build.
            for (boolean persistent : new boolean[] {true, false}) {
                int x = persistent ? 5 : 20;
                for (int y = 2; y <= 3; y++) {
                    h.setBlock(new BlockPos(x, y, 22), Blocks.OAK_LOG);
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        h.setBlock(new BlockPos(x + dx, 4, 22 + dz), leaf(persistent));
                    }
                }
                Chop c = chop(h, p, new BlockPos(x, 2, 22), axe(h));
                boolean felled = "felled".equals(c.report().verdict());
                h.assertTrue(felled == !persistent, (persistent ? "persistent" : "natural") + " column: " + c.report().verdict());
                h.assertTrue(persistent ? c.report().verdict().contains("touches") : c.report().leaves() == 9, "column verdict " + c.report().verdict());
                h.assertTrue(h.getBlockState(new BlockPos(x, 3, 22)).is(Blocks.OAK_LOG) == persistent, "column top after chop");
            }
            clearWorld(h);
        });
    }

    /**
     * Same oak (same seed) grown four times: (A) an oak-log wall resting on the ground against the trunk, (B) a
     * stone-brick pillar touching the trunk, (C) a spruce-log wall against the trunk, (D) nothing. A and B must not
     * fell anything but the cut log; C fells the oak and leaves the spruce wall; D fells (control).
     */
    static void touchingBuild(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        BlockPos[] at = {new BlockPos(6, 2, 6), new BlockPos(22, 2, 6), new BlockPos(6, 2, 22), new BlockPos(22, 2, 22)};
        for (BlockPos t : at) {
            grow(h, "oak", t, 11);
        }
        List<List<BlockPos>> builds = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            List<BlockPos> build = new ArrayList<>();
            Block mat = i == 0 ? Blocks.OAK_LOG : i == 1 ? Blocks.STONE_BRICKS : Blocks.SPRUCE_LOG;
            int width = i == 1 ? 1 : 4;
            for (int dx = 1; dx <= width; dx++) {
                for (int y = 2; y <= 5; y++) {
                    BlockPos w = at[i].offset(dx, y - 2, 0);
                    h.setBlock(w, mat);
                    build.add(w);
                }
            }
            builds.add(build);
        }
        withPlayer(h, p -> {
            for (int i = 0; i < 4; i++) {
                List<BlockPos> trunk = scanBox(h, at[i], at[i].above(SY - 3), st -> st.is(Blocks.OAK_LOG));
                Chop c = chop(h, p, at[i], axe(h));
                String v = c.report().verdict();
                if (i < 2) {
                    h.assertTrue(!"felled".equals(v) && c.r().pre().extra().isEmpty(), "build " + i + " let the tree fell: " + v);
                    for (BlockPos t : trunk) {
                        h.assertTrue(t.equals(at[i]) || h.getBlockState(t).is(Blocks.OAK_LOG), "build " + i + ": trunk log gone at " + t);
                    }
                } else {
                    h.assertTrue("felled".equals(v), "tree " + i + " not felled: " + v);
                    for (BlockPos t : trunk) {
                        h.assertTrue(!h.getBlockState(t).is(Blocks.OAK_LOG), "tree " + i + ": log left at " + t);
                    }
                }
                if (i < 3) {
                    Block mat = i == 0 ? Blocks.OAK_LOG : i == 1 ? Blocks.STONE_BRICKS : Blocks.SPRUCE_LOG;
                    for (BlockPos w : builds.get(i)) {
                        h.assertTrue(h.getBlockState(w).is(mat), "build " + i + " damaged at " + w);
                    }
                }
                if (LOGGER.isInfoEnabled()) {
                    LOGGER.info("NeoEnchants lumberjack touching build {}: {}", i, v);
                }
            }
            clearWorld(h);
        });
    }

    static void groundedPost(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        BlockPos cut = new BlockPos(15, 2, 15);
        BlockPos post = cut.east();
        grow(h, "oak", cut, 11);
        withPlayer(h, p -> {
            for (int y = 0; y < 2; y++) {
                h.setBlock(post.above(y), Blocks.OAK_LOG);
                h.setBlock(post.east().above(y), Blocks.OAK_PLANKS);
            }
            Chop c = chop(h, p, cut, axe(h));
            h.assertTrue(c.r().pre().extra().isEmpty() && h.getBlockState(cut).isAir(), "chained into the post");
            h.assertTrue(h.getBlockState(post).is(Blocks.OAK_LOG) && h.getBlockState(post.above()).is(Blocks.OAK_LOG), "post damaged");
            clearWorld(h);
            h.setBlock(cut, Blocks.OAK_LOG);
            c = chop(h, p, cut, tool(h, Items.DIAMOND_AXE, ModEnchantments.LUMBERJACK, 2));
            h.assertTrue(c.r().pre().extra().isEmpty() && h.getBlockState(post).is(Blocks.OAK_LOG), "level II damaged post");
            clearWorld(h);
            h.setBlock(cut, Blocks.OAK_LOG);
            for (int y = 0; y < 2; y++) {
                h.setBlock(post.above(y), Blocks.DIRT);
                h.setBlock(post.east().above(y), Blocks.AIR);
            }
            c = chop(h, p, cut, axe(h));
            h.assertTrue("felled".equals(c.report().verdict()), "natural slope refused: " + c.report().verdict());
            clearWorld(h);
        });
    }

    /**
     * Residual risk, pinned down: an oak-log beam built out from the trunk that rests on nothing and touches only air
     * and leaves is indistinguishable from a branch, so it IS felled with the tree.
     */
    static void floatingBeam(GameTestHelper h) {
        floor(h, Blocks.GRASS_BLOCK);
        BlockPos at = new BlockPos(15, 2, 15);
        grow(h, "oak", at, 11);
        List<BlockPos> trunk = scanBox(h, at, at.above(SY - 3), st -> st.is(Blocks.OAK_LOG));
        BlockPos top = trunk.stream().max(Comparator.comparingInt((BlockPos p) -> p.getY())).orElseThrow();
        List<BlockPos> beam = new ArrayList<>();
        for (int dx = 1; dx <= 3; dx++) {
            BlockPos b = top.below(2).offset(dx, 0, 0);
            h.setBlock(b, Blocks.OAK_LOG);
            beam.add(b);
        }
        withPlayer(h, p -> {
            Chop c = chop(h, p, at, axe(h));
            h.assertTrue("felled".equals(c.report().verdict()), "tree not felled: " + c.report().verdict());
            for (BlockPos b : beam) {
                h.assertTrue(!h.getBlockState(b).is(Blocks.OAK_LOG), "beam survived at " + b + " (residual risk no longer applies: update the report)");
            }
            clearWorld(h);
        });
    }

    /** Only explicitly tagged wild trunks can grow without leaves against a cave ceiling. */
    static void worldgenOnly(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        for (BlockPos b : box(2, 12, 2, 12, 12, 8)) {
            h.setBlock(b, Blocks.STONE);
        }
        withPlayer(h, p -> {
            for (Block b : new Block[] {Blocks.FROSTED_ICE, Blocks.OAK_LOG}) {
                List<BlockPos> column = b == Blocks.OAK_LOG ? box(10, 2, 5, 10, 11, 5) : box(4, 2, 5, 4, 11, 5);
                for (BlockPos c : column) {
                    h.setBlock(c, b);
                }
                Chop c = chop(h, p, column.get(0), axe(h));
                int left = scanBox(h, column.get(0), column.get(9), st -> st.is(b)).size();
                h.assertTrue(left == (b == Blocks.OAK_LOG ? 9 : 0), b + ": " + left + " left, " + c.report().verdict());
            }
            BlockPos wild = new BlockPos(15, 2, 15);
            h.setBlock(wild, Blocks.FROSTED_ICE);
            // A lone frosted-ice block melts from a vanilla neighbour update when the base goes away.
            for (BlockPos support : box(14, 3, 14, 15, 3, 15)) {
                h.setBlock(support, Blocks.FROSTED_ICE);
            }
            h.setBlock(wild.above().east(), Blocks.OAK_PLANKS);
            Chop blocked = chop(h, p, wild, axe(h));
            h.assertTrue(blocked.r().pre().extra().isEmpty() && blocked.report().verdict().contains("oak_planks")
                && h.getBlockState(wild.above()).is(Blocks.FROSTED_ICE), "trusted trunk ignored a build: " + blocked.report().verdict());
            clearWorld(h);
        });
    }

    /** Potted flowers have no corresponding block item. The fixture tags both as ordinary logs. */
    static void itemlessSpecies(GameTestHelper h) {
        floor(h, Blocks.DIRT);
        BlockPos cut = new BlockPos(15, 2, 15);
        Block other = Blocks.POTTED_POPPY;
        Block trunk = Blocks.POTTED_DANDELION;
        h.assertTrue(trunk.asItem() == Items.AIR && other.asItem() == Items.AIR, "fixture needs two itemless blocks");
        h.setBlock(cut.east(), other);
        h.setBlock(cut.east(2), Blocks.OAK_PLANKS);
        withPlayer(h, p -> {
            h.setBlock(cut, trunk);
            h.setBlock(cut.south(), trunk);
            Chop bare = chop(h, p, cut, axe(h));
            h.assertTrue(bare.r().pre().extra().isEmpty() && h.getBlockState(cut.south()).is(trunk),
                "ordinary itemless trunk bypassed the leaf minimum");
            for (BlockPos pos : box(14, 3, 14, 16, 3, 16)) {
                h.setBlock(pos, leaf(false));
            }
            h.setBlock(cut, trunk);
            h.setBlock(cut.west(), Blocks.OAK_PLANKS);
            Chop blocked = chop(h, p, cut, axe(h));
            h.assertTrue(blocked.r().pre().extra().isEmpty() && h.getBlockState(cut.south()).is(trunk),
                "itemless trunk against planks lost its build protection");
            h.setBlock(cut, trunk);
            h.setBlock(cut.west(), Blocks.AIR);
            Chop safe = chop(h, p, cut, axe(h));
            h.assertTrue("felled".equals(safe.report().verdict()) && safe.report().logs() == 2
                && !h.getBlockState(cut.south()).is(trunk) && h.getBlockState(cut.east()).is(other),
                "joined adjacent itemless species " + safe.report());
            clearWorld(h);
        });
    }
}
