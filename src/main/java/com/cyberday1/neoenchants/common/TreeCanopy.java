package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.common.Lumberjack.Fell;
import com.cyberday1.neoenchants.common.Lumberjack.Scan;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/** Finds loose branches and the natural leaves that lose their last support when this tree falls. */
final class TreeCanopy {
    private TreeCanopy() {}

    /** Carries leaf distance the way vanilla decay does (any leaves, persistent or not). */
    private static boolean carriesDistance(BlockState st) {
        return st.hasProperty(BlockStateProperties.DISTANCE);
    }

    /**
     * Collect natural leaves that would decay after the cut. Any other log within
     * {@link Tuning#LJ_LEAF_REACH} leaf steps can keep them alive, including the stump below the cut.
     */
    static @Nullable String collectLeaves(Scan scan, Fell tree) {
        Map<BlockPos, Integer> depth = new LinkedHashMap<>();
        Set<BlockPos> foreign = new LinkedHashSet<>();
        Set<BlockPos> nearby = new LinkedHashSet<>();
        // Loose branch ends can hang in the leaves of giant trees without touching the trunk.
        Set<BlockPos> checked = new HashSet<>();
        Set<BlockPos> hanging = new HashSet<>();
        // Only big trees can gain branches. Compare those branches against the original trunk and crown.
        Collection<BlockPos> own = tree.big ? List.copyOf(tree.logs) : tree.logs;
        BlockPos origin = tree.logs.getFirst();
        Predicate<BlockPos> near = p -> GiantTree.radius(origin, p) <= Tuning.LJ_BIG_RADIUS;
        Collection<BlockPos> added = own;
        while (!added.isEmpty()) {
            nearby.clear();
            if (!traceDistances(scan, tree, added, depth, foreign, nearby)) {
                return "canopy too large to scan";
            }
            if (scan.incomplete) {
                return "canopy reaches unloaded chunks";
            }
            if (!tree.big) {
                break;
            }
            List<Set<BlockPos>> loose = new ArrayList<>();
            for (BlockPos p : nearby) {
                if (p.getY() < origin.getY() || !near.test(p) || checked.contains(p) || !tree.wood.test(scan.state(p))) {
                    continue;
                }
                Set<BlockPos> branch = new LinkedHashSet<>();
                boolean small = Lumberjack.flood(p, n -> near.test(n) && tree.wood.test(scan.state(n)),
                    Tuning.LJ_LOOSE_BRANCH, branch);
                checked.addAll(branch);
                if (checked.size() > Tuning.LJ_BIG_SCAN) {
                    return "too much loose wood to scan";
                }
                // Leave a clipped branch whole. It could be part of another tree or build.
                if (small && branch.stream().allMatch(b -> GiantTree.radius(origin, b) < Tuning.LJ_BIG_RADIUS
                    && b.getY() >= origin.getY() && !tree.logs.contains(b) && unsupported(scan, b, branch))) {
                    loose.add(branch);
                    hanging.addAll(branch);
                }
            }
            if (loose.isEmpty()) {
                break;
            }
            List<BlockPos> others = foreign.stream().filter(p -> !hanging.contains(p)).toList();
            added = new ArrayList<>();
            for (Set<BlockPos> branch : loose) { // unless another tree is nearer
                BlockPos p = branch.iterator().next();
                if (nearerOtherTree(p, own, others)) {
                    continue;
                }
                if (tree.logs.size() + branch.size() > tree.maxLogs()) {
                    return "over the log cap";
                }
                tree.logs.addAll(branch);
                foreign.removeAll(branch);
                added.addAll(branch);
            }
        }
        selectLeaves(scan, tree, depth, foreign);
        return null;
    }

    /** Find the exact minimum on the smaller side, then stop at the first decisive log. Ties go to this tree. */
    private static boolean nearerOtherTree(BlockPos p, Collection<BlockPos> own, Collection<BlockPos> others) {
        if (others.isEmpty()) {
            return false;
        }
        if (others.size() < own.size()) {
            double rival = nearest(p, others);
            for (BlockPos log : own) {
                if (log.distSqr(p) <= rival) {
                    return false;
                }
            }
            return true;
        }
        double ours = nearest(p, own);
        for (BlockPos log : others) {
            if (log.distSqr(p) < ours) {
                return true;
            }
        }
        return false;
    }

    private static double nearest(BlockPos p, Collection<BlockPos> logs) {
        double min = Double.MAX_VALUE;
        for (BlockPos log : logs) {
            min = Math.min(min, log.distSqr(p));
        }
        return min;
    }

    /** Touches only air, leaves and plants, so nothing was built onto it and it rests on nothing. */
    private static boolean unsupported(Scan scan, BlockPos p, Set<BlockPos> branch) {
        for (BlockPos d : Areas.N6) {
            BlockPos n = p.offset(d);
            if (branch.contains(n)) {
                continue;
            }
            BlockState st = scan.state(n);
            if (!Lumberjack.treeNeighbour(scan, n, st) || st.is(BlockTags.LOGS)) {
                return false;
            }
        }
        return true;
    }

    /** Start from newly admitted wood only. Revisit a leaf only when its nearest-log distance improves. */
    private static boolean traceDistances(Scan scan, Fell tree, Collection<BlockPos> added, Map<BlockPos, Integer> depth,
                                          Set<BlockPos> foreign, Set<BlockPos> nearby) {
        Deque<BlockPos> open = new ArrayDeque<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (BlockPos p : added) {
            for (BlockPos d : Areas.N6) {
                cursor.setWithOffset(p, d);
                if (tree.logs.contains(cursor) || depth.getOrDefault(cursor, 0) == 1 || !carriesDistance(scan.state(cursor))) {
                    continue;
                }
                BlockPos n = cursor.immutable();
                depth.put(n, 1);
                if (depth.size() > tree.maxScan()) {
                    return false;
                }
                open.add(n);
            }
        }
        // Two logs can share a leaf across at most 6 + 6 - 1 leaves. Keep loose-branch discovery local.
        int max = 2 * Tuning.LJ_LEAF_REACH - 1;
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            int distance = depth.get(p);
            for (BlockPos d : Areas.N6) {
                cursor.setWithOffset(p, d);
                if (tree.logs.contains(cursor)) {
                    continue;
                }
                Integer known = depth.get(cursor);
                if (known != null && known <= distance + 1) {
                    continue;
                }
                BlockState st = scan.state(cursor);
                if (LeavesBlock.getOptionalDistanceAt(st).orElse(7) == 0) {
                    BlockPos n = cursor.immutable();
                    foreign.add(n);
                    if (tree.big && distance <= Tuning.LJ_LEAF_REACH + 2) {
                        nearby.add(n);
                    }
                } else if (distance < max && carriesDistance(st)) {
                    BlockPos n = cursor.immutable();
                    depth.put(n, distance + 1);
                    open.add(n);
                    if (depth.size() > tree.maxScan()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Only positions in the already bounded depth map can be supported by foreign logs. */
    private static void selectLeaves(Scan scan, Fell tree, Map<BlockPos, Integer> depth, Set<BlockPos> foreign) {
        int reach = Tuning.LJ_LEAF_REACH;
        // Walk one layer at a time from all foreign logs. Only membership is needed after this pass.
        Deque<BlockPos> open = new ArrayDeque<>(foreign);
        LongOpenHashSet alive = new LongOpenHashSet();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int distance = 1; distance <= reach && !open.isEmpty(); distance++) {
            for (int count = open.size(); count > 0; count--) {
                BlockPos p = open.poll();
                for (BlockPos d : Areas.N6) {
                    cursor.setWithOffset(p, d);
                    if (!depth.containsKey(cursor) || !alive.add(cursor.asLong())) {
                        continue;
                    }
                    if (distance < reach) {
                        open.add(cursor.immutable());
                    }
                }
            }
        }
        Map<Block, Integer> kinds = new HashMap<>();
        for (Map.Entry<BlockPos, Integer> e : depth.entrySet()) {
            if (e.getValue() > reach) {
                continue;
            }
            BlockState st = scan.state(e.getKey());
            if (!Lumberjack.natural(st)) {
                continue;
            }
            tree.natural++;
            if (alive.contains(e.getKey().asLong())) {
                tree.kept++;
                continue;
            }
            tree.leaves.add(e.getKey());
            kinds.merge(st.getBlock(), 1, Integer::sum);
        }
        tree.leafBlock = kinds.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
