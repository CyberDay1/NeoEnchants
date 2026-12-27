package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.EnchantmentFixtures.measureArea;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.Lumberjack;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Tuning;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.BatchRun;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Shared tree layouts, growth, leaf support and observations of felling jobs. */
final class TreeFixtures {
    static final int SX = 32;
    static final int SY = 48;
    static final int SZ = 32;

    private TreeFixtures() {}

    static ItemStack axe(GameTestHelper h, Object... more) {
        Object[] ench = new Object[more.length + 2];
        ench[0] = ModEnchantments.LUMBERJACK;
        ench[1] = 1;
        System.arraycopy(more, 0, ench, 2, more.length);
        return tool(h, Items.DIAMOND_AXE, ench);
    }

    static void floor(GameTestHelper h, Block soil) {
        for (int x = 0; x < SX; x++) {
            for (int z = 0; z < SZ; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 1, z), soil);
            }
        }
    }

    /** Places the vanilla configured tree {@code id} with its sapling corner at {@code rel}; tries seeds until it grows. */
    static void grow(GameTestHelper h, String id, BlockPos rel, long firstSeed) {
        ServerLevel level = h.getLevel();
        //? if >=26.3 {
        /*var feature = level.registryAccess().lookupOrThrow(Registries.FEATURE)
            .getOrThrow(ResourceKey.create(Registries.FEATURE, net.minecraft.resources.Identifier.withDefaultNamespace(id))).value();
        *///?} else if >=1.21.11 {
        /*var feature = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE)
            .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, net.minecraft.resources.Identifier.withDefaultNamespace(id))).value();
        *///?} else {
        var feature = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE)
            .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, net.minecraft.resources.ResourceLocation.withDefaultNamespace(id))).value();
        //?}
        for (long seed = firstSeed; seed < firstSeed + 20; seed++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), h.absolutePos(rel))) {
                return;
            }
        }
        throw new IllegalStateException("tree " + id + " would not grow at " + rel);
    }

    static List<BlockPos> scan(GameTestHelper h, Predicate<BlockState> what) {
        List<BlockPos> out = new ArrayList<>();
        for (int y = 0; y < SY; y++) {
            for (int x = 0; x < SX; x++) {
                for (int z = 0; z < SZ; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (what.test(h.getBlockState(p))) {
                        out.add(p);
                    }
                }
            }
        }
        return out;
    }

    static List<BlockPos> scanBox(GameTestHelper h, BlockPos a, BlockPos b, Predicate<BlockState> what) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(a, b)) {
            if (what.test(h.getBlockState(p))) {
                out.add(p.immutable());
            }
        }
        return out;
    }

    static boolean naturalLeaf(BlockState st) {
        return st.hasProperty(BlockStateProperties.PERSISTENT) && !st.getValue(BlockStateProperties.PERSISTENT);
    }

    static BlockState leaf(boolean persistent) {
        return Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, persistent).setValue(BlockStateProperties.DISTANCE, 1);
    }

    static BlockPos lowest(List<BlockPos> ps) {
        return ps.stream().min(Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ)).orElseThrow();
    }

    /** Leaves (rel) within 6 leaf steps of {@code logs}, through any leaves: an independent model of vanilla decay. */
    static Set<BlockPos> supported(GameTestHelper h, List<BlockPos> logs) {
        Map<BlockPos, Integer> d = new HashMap<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> logSet = new HashSet<>(logs);
        for (BlockPos l : logs) {
            for (Direction dir : Direction.values()) {
                BlockPos n = l.relative(dir);
                if (!logSet.contains(n) && naturalLeaf(h.getBlockState(n)) && d.putIfAbsent(n, 1) == null) {
                    open.add(n);
                }
            }
        }
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            if (d.get(p) >= Tuning.LJ_LEAF_REACH) { continue; }
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                if (!logSet.contains(n) && naturalLeaf(h.getBlockState(n)) && d.putIfAbsent(n, d.get(p) + 1) == null) {
                    open.add(n);
                }
            }
        }
        return d.keySet();
    }

    record Chop(BatchRun run, Lumberjack.Report report) {
        Result r() { return run.result(); }
    }

    static Chop chop(GameTestHelper h, ServerPlayer p, BlockPos rel, ItemStack tool) {
        Lumberjack.Report[] rep = new Lumberjack.Report[1];
        Lumberjack.reporter = x -> rep[0] = x;
        try {
            return new Chop(measureArea(h, p, rel, tool), rep[0]);
        } finally {
            Lumberjack.reporter = null;
        }
    }

    /** A 2x2 trunk {@code height} tall topped by a {@code plate}x{@code plate} log slab, natural leaves above and under it. */
    static int platform(GameTestHelper h, int x0, int z0, int height, int plate) {
        int tx = x0 + plate / 2 - 1;
        int tz = z0 + plate / 2 - 1;
        int top = 2 + height;
        int logs = 0;
        for (int y = 2; y < top; y++) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    h.setBlock(new BlockPos(tx + dx, y, tz + dz), Blocks.OAK_LOG);
                    logs++;
                }
            }
        }
        for (int x = x0; x < x0 + plate; x++) {
            for (int z = z0; z < z0 + plate; z++) {
                h.setBlock(new BlockPos(x, top, z), Blocks.OAK_LOG);
                logs++;
                for (int y = top + 1; y < SY && y <= top + 6; y++) {
                    h.setBlock(new BlockPos(x, y, z), leaf(false));
                }
                for (int y = top - 4; y < top; y++) {
                    if (!h.getBlockState(new BlockPos(x, y, z)).is(Blocks.OAK_LOG)) {
                        h.setBlock(new BlockPos(x, y, z), leaf(false));
                    }
                }
            }
        }
        return logs;
    }
}
