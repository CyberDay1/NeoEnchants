package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.SequencedSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * 4.2 Lumberjack. Plans the whole fell first, then breaks logs, the mangrove root column and leaves through the
 * player's own break path. A fell happens only if every build-safety rule passes; otherwise only the origin breaks.
 */
public final class Lumberjack {
    static final TagKey<Block> LOGS = tag("lumberjack_logs");
    static final TagKey<Block> LEAVES = tag("lumberjack_leaves");
    /** Explicit compatibility group for itemless worldgen trunks and their branch variants. */
    static final TagKey<Block> WILD_TRUNKS = tag("lumberjack_wild_trunks");
    /** Natural blocks a trunk may touch (bee nests, cocoa, mangrove roots, moss carpet). */
    static final TagKey<Block> TREE_PARTS = tag("lumberjack_tree_parts");
    /** Walked through below the trunk to find soil for the sapling (mangrove). */
    static final TagKey<Block> ROOTS = tag("lumberjack_roots");

    /** Trunks that grow thick, with root flare and thousands of leaves. Judged by {@link GiantTree} instead of the 2x2 rule. */
    static final TagKey<Block> BIG_TREES = tag("lumberjack_big_trees");
    /** Terrain a big tree's roots may touch; anything else touching them is a build. */
    static final TagKey<Block> GROUND = tag("lumberjack_ground");

    /** What one Lumberjack break decided; {@code verdict} is "felled" or why not. Test hook. */
    public record Report(String verdict, int logs, int leaves, int keptLeaves, int naturalLeaves, int bases, long planNanos, long nanos) {}

    public static @Nullable Consumer<Report> reporter;

    private Lumberjack() {}

    private static TagKey<Block> tag(String path) {
        return RegistryIds.tag(Registries.BLOCK, NeoEnchants.MOD_ID, path);
    }

    /** The planned fell. */
    static final class Fell {
        final SequencedSet<BlockPos> logs = new LinkedHashSet<>();
        final List<BlockPos> grounded = new ArrayList<>();
        final List<BlockPos> leaves = new ArrayList<>();
        final List<BlockPos> bases = new ArrayList<>();
        final List<BlockPos> roots = new ArrayList<>();
        int natural;
        int kept;
        /** Successful leaf removals across all turns. A shared or vetoed leaf cannot fund a free replacement. */
        int cutLeaves;
        @Nullable Block leafBlock;
        final Predicate<BlockState> wood;
        /** In {@link #BIG_TREES}. */
        final boolean big;
        /** Explicitly trusted, itemless trunk which can grow without a vanilla canopy. */
        final boolean wild;
        final boolean levelTwo;

        Fell(BlockState origin, boolean levelTwo) {
            this.levelTwo = levelTwo;
            big = origin.is(BIG_TREES);
            wild = wildLog(origin);
            Block block = origin.getBlock();
            wood = big ? st -> st.is(BIG_TREES) || wildLog(st) : wild ? Lumberjack::wildLog : st -> st.is(block);
        }

        int maxLogs() {
            return (big || wild ? Tuning.LJ_BIG_MAX_LOGS : Tuning.LJ_MAX_LOGS) * (levelTwo ? Tuning.LJ_LEVEL_TWO_SIZE : 1);
        }

        int maxLeaves() {
            return (big ? Tuning.LJ_BIG_MAX_LEAVES : Tuning.LJ_MAX_LEAVES) * (levelTwo ? Tuning.LJ_LEVEL_TWO_SIZE : 1);
        }

        int maxScan() {
            return big ? Tuning.LJ_BIG_LEAF_SCAN : Tuning.LJ_LEAF_SCAN;
        }
    }

    private static boolean wildLog(BlockState st) {
        return st.is(WILD_TRUNKS) && st.is(LOGS) && st.getBlock().asItem() == Items.AIR;
    }

    static void run(BreakSession s) {
        long t0 = System.nanoTime();
        Fell f = new Fell(s.originState, EnchantmentLimits.itemLevel(s.level, ModEnchantments.LUMBERJACK, s.tool) >= 2);
        String verdict = plan(s, f);
        if (verdict == null) {
            // The initial cut is paid. Reserve one point after all remaining logs and roots.
            int remaining = f.logs.size() - 1 + f.roots.size();
            int paid = f.levelTwo ? remaining / 2 : remaining;
            long required = 1L + (long) paid * Areas.wearCost(s);
            int available = Areas.toolLeft(s);
            if (available >= required) {
                long planned = System.nanoTime() - t0;
                new TreeFelling(s, f, planned).fell(t0);
                return;
            }
            verdict = "tool has " + available + " durability for " + remaining + " blocks";
            Mc.actionBar(s.player, Component.translatableWithFallback("neoenchants.lumberjack.durability",
                "This tree needs an axe with %s durability left", required));
        }
        long planned = System.nanoTime() - t0;
        report(f, verdict, planned, System.nanoTime() - t0);
    }

    static void report(Fell f, String verdict, long planned, long nanos) {
        if (reporter != null) {
            reporter.accept(new Report(verdict, f.logs.size(), f.leaves.size(),
                f.kept, f.natural, f.bases.size(), planned, nanos));
        }
    }

    // ---------------------------------------------------------------- planning

    /** Never load a chunk to inspect a tree. An incomplete view cannot establish that a fell is safe. */
    static final class Scan {
        final ServerLevel level;
        // The world is read-only during one plan. Never retain cached states across a break or tick.
        private final Long2ObjectOpenHashMap<BlockState> states = new Long2ObjectOpenHashMap<>(64);
        private final int cacheLimit;
        boolean incomplete;

        Scan(ServerLevel level, int cacheLimit) {
            this.level = level;
            this.cacheLimit = cacheLimit;
        }

        BlockState state(BlockPos pos) {
            long key = pos.asLong();
            BlockState cached = states.get(key);
            if (cached != null) { return cached; }
            if (!level.isLoaded(pos)) {
                incomplete = true;
                return Blocks.AIR.defaultBlockState();
            }
            BlockState state = level.getBlockState(pos);
            if (states.size() < cacheLimit) {
                states.put(key, state);
            }
            return state;
        }
    }

    /** Null if the fell may go ahead, else the reason it may not. Reads the world only. */
    private static @Nullable String plan(BreakSession s, Fell f) {
        Scan lv = new Scan(s.level, f.maxScan());
        BlockPos o = s.origin;

        // 1. Logs of the same wood connected to the cut, upward and sideways (26 neighbours, never below the cut).
        if (f.big) {
            String build = GiantTree.collectLogs(lv, o, f);
            if (build != null) { return build; }
        } else if (!connected(lv, o, f.wood, o.getY(), f.maxLogs(), f.logs)) {
            return "over the log cap";
        }

        // 2. The base may also touch natural terrain on a slope, but never building materials.
        for (BlockPos p : f.logs) {
            BlockPos below = p.below();
            if (!f.logs.contains(below) && supports(lv, below)) {
                f.grounded.add(p);
            }
            if (f.big) { continue; }
            boolean allowTerrain = f.wild || p.getY() - o.getY() < Tuning.LJ_GROUND_LAYERS;
            for (BlockPos d : Areas.N6) {
                BlockPos n = p.offset(d);
                if (f.logs.contains(n)) { continue; }
                BlockState st = lv.state(n);
                if (allowTerrain && st.is(GROUND)) { continue; }
                if (!treeNeighbour(lv, n, st)) {
                    return "log at " + p.toShortString() + " touches " + RegistryIds.id(st.getBlock());
                }
            }
        }
        if (lv.incomplete) { return "wood reaches unloaded chunks"; }
        if (!f.big && !f.wild) {
            String build = smallTrunk(o, f);
            if (build != null) { return build; }
        }

        // 3. Canopy: natural leaves within reach of these logs, minus those another log keeps alive.
        String canopy = TreeCanopy.collectLeaves(lv, f);
        if (canopy != null) { return canopy; }
        if (lv.incomplete) { return "canopy reaches unloaded chunks"; }
        if (!f.wild && f.natural < Tuning.LJ_MIN_LEAVES) { return "only " + f.natural + " natural leaves"; }
        if (f.big && f.leaves.size() < f.logs.size() * Tuning.LJ_BIG_LEAF_RATIO) {
            return "only " + f.leaves.size() + " leaves of its own for " + f.logs.size() + " logs";
        }
        if (f.leaves.size() > f.maxLeaves()) { return "over the leaf cap"; }

        // 4. Sapling spots: under each resting trunk log, walking down through roots (mangrove) and water/air gaps.
        for (BlockPos g : f.grounded) {
            baseBelow(lv, g, f);
        }
        if (lv.incomplete) { return "roots reach unloaded chunks"; }

        return null;
    }

    /** Adds the {@code wood} connected to {@code from} (26 neighbours) at or above {@code minY}; false if over {@code max}. */
    private static boolean connected(Scan lv, BlockPos from, Predicate<BlockState> wood, int minY, int max, Set<BlockPos> out) {
        return flood(from, n -> n.getY() >= minY && wood.test(lv.state(n)), max, out);
    }

    static boolean flood(BlockPos from, Predicate<BlockPos> in, int max, Set<BlockPos> out) {
        Deque<BlockPos> open = new ArrayDeque<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        out.add(from);
        open.add(from);
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            for (BlockPos d : Areas.N26) {
                cursor.setWithOffset(p, d);
                if (out.contains(cursor) || !in.test(cursor)) { continue; }
                BlockPos n = cursor.immutable();
                out.add(n);
                if (out.size() > max) { return false; }
                open.add(n);
            }
        }
        return true;
    }

    /** Resting logs must be one 2x2 trunk at the height of the cut. Null if so. */
    private static @Nullable String smallTrunk(BlockPos o, Fell f) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos g : f.grounded) {
            if (g.getY() != o.getY()) {
                return "log at " + g.toShortString() + " rests on something above the cut";
            }
            minX = Math.min(minX, g.getX());
            maxX = Math.max(maxX, g.getX());
            minZ = Math.min(minZ, g.getZ());
            maxZ = Math.max(maxZ, g.getZ());
        }
        if (!f.grounded.isEmpty() && (maxX - minX > 1 || maxZ - minZ > 1)) {
            return "resting logs wider than a 2x2 trunk";
        }
        return null;
    }

    /** Something a log can rest on: any other log, or a solid non-leaf block. */
    private static boolean supports(Scan lv, BlockPos pos) {
        BlockState st = lv.state(pos);
        if (st.is(BlockTags.LOGS) || st.is(LOGS)) { return true; }
        return !st.isAir() && !isLeaf(st) && !st.canBeReplaced() && !st.getCollisionShape(lv.level, pos).isEmpty();
    }

    /** What a natural trunk may touch on any layer. Player-placed (persistent) leaves are not allowed. */
    static boolean treeNeighbour(Scan lv, BlockPos pos, BlockState st) {
        if (st.isAir() || st.canBeReplaced() || st.is(BlockTags.LOGS) || st.is(LOGS) || st.is(TREE_PARTS)) {
            return true;
        }
        if (isLeaf(st)) { return !persistent(st); }
        return st.getCollisionShape(lv.level, pos).isEmpty();
    }

    private static boolean isLeaf(BlockState st) {
        return st.is(LEAVES) || st.is(BlockTags.LEAVES);
    }

    private static boolean persistent(BlockState st) {
        return st.hasProperty(BlockStateProperties.PERSISTENT) && st.getValue(BlockStateProperties.PERSISTENT);
    }

    /** Leaves we may fell: #lumberjack_leaves with persistent=false, or natural=true where the block has that state (BetterNether's willow). */
    static boolean natural(BlockState st) {
        if (!st.is(LEAVES)) { return false; }
        if (st.getBlock().getStateDefinition().getProperty("natural") instanceof BooleanProperty natural) {
            return st.getValue(natural);
        }
        return st.hasProperty(BlockStateProperties.PERSISTENT) && !st.getValue(BlockStateProperties.PERSISTENT);
    }

    /** Where the sapling for trunk log {@code g} goes, and which root blocks must be broken to put it there. */
    private static void baseBelow(Scan lv, BlockPos g, Fell f) {
        BlockPos q = g;
        List<BlockPos> col = new ArrayList<>();
        for (int i = 0; i <= Tuning.LJ_ROOT_DEPTH; i++) {
            BlockPos next = q.below();
            BlockState below = lv.state(next);
            boolean root = below.is(ROOTS);
            boolean gap = q != g && !below.is(BlockTags.LOGS) && (below.isAir() || below.canBeReplaced());
            if (!root && !gap) {
                f.bases.add(q);
                f.roots.addAll(col);
                return;
            }
            q = next;
            if (root) {
                col.add(q);
            }
        }
        // Roots or water deeper than the limit: no replant here, and no root broken.
    }
}
