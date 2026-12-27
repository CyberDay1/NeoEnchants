package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.Lumberjack.Fell;
import com.cyberday1.neoenchants.common.Lumberjack.Scan;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IntSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Separates overlapping giant trees and protects wood claimed by neighbouring builds. */
final class GiantTree {
    private GiantTree() {}

    static int radius(BlockPos origin, BlockPos p) {
        return Math.max(Math.abs(p.getX() - origin.getX()), Math.abs(p.getZ() - origin.getZ()));
    }

    /** Inspect the whole connected tree, including wood below the cut. Only logs at or above the cut can fall. */
    static @Nullable String collectLogs(Scan scan, BlockPos origin, Fell tree) {
        // Inspect one extra ring to detect clipped wood, including diagonal connections.
        Set<BlockPos> all = new LinkedHashSet<>();
        if (!Lumberjack.flood(origin, n -> radius(origin, n) <= Tuning.LJ_BIG_RADIUS + 1
            && tree.wood.test(scan.state(n)), Tuning.LJ_BIG_SCAN, all)) {
            return "too much wood to scan";
        }
        Map<BlockPos, Integer> resting = new LinkedHashMap<>();
        String obstruction = checkNeighbours(scan, origin, all, resting);
        if (obstruction != null) {
            return obstruction;
        }

        // Resting logs joined through wood just above the ground form a stump.
        Map<BlockPos, Integer> stumpOf = new HashMap<>();
        Map<Integer, String> builds = new HashMap<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        Deque<BlockPos> buildFrontier = new ArrayDeque<>();
        int stumpCount = 0;
        for (BlockPos g : resting.keySet()) {
            if (stumpOf.containsKey(g)) {
                continue;
            }
            Set<BlockPos> low = new LinkedHashSet<>();
            Lumberjack.flood(g, n -> n.getY() <= g.getY() + Tuning.LJ_STUMP_HEIGHT && all.contains(n), Integer.MAX_VALUE, low);
            // Many small stumps can share a crown. Intersect from the smaller side and preserve the
            // original resting-log order, which breaks ties when two stumps compete for the same wood.
            List<BlockPos> feet = low.size() < resting.size()
                ? low.stream().filter(resting::containsKey).sorted(Comparator.comparingInt(resting::get)).toList()
                : resting.keySet().stream().filter(low::contains).toList();
            List<List<BlockPos>> trunks = new ArrayList<>();
            String build = groupTrunks(scan, low, feet, all, trunks);
            if (build != null) {
                builds.put(stumpCount, build);
                trunks = List.of(feet);
            }
            for (List<BlockPos> trunk : trunks) {
                for (BlockPos p : trunk) {
                    stumpOf.put(p, stumpCount);
                }
                (build == null ? open : buildFrontier).addAll(trunk);
                stumpCount++;
            }
        }
        assignWood(open, buildFrontier, all, stumpOf);
        Integer cutStump = stumpOf.get(origin); // No stump if nothing rests on the ground.
        if (builds.containsKey(cutStump)) {
            return builds.get(cutStump);
        }
        boolean fits = Lumberjack.flood(origin, n -> n.getY() >= origin.getY() && all.contains(n)
            && Objects.equals(stumpOf.get(n), cutStump), tree.maxLogs(), tree.logs);
        return fits ? null : "over the log cap";
    }

    /** Give possible builds first claim. Then each log goes to the nearest stump along the wood. */
    private static void assignWood(Deque<BlockPos> open, Deque<BlockPos> buildFrontier,
                                   Set<BlockPos> all, Map<BlockPos, Integer> stumpOf) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < Tuning.LJ_BUILD_CLAIM && !buildFrontier.isEmpty(); i++) {
            for (int n = buildFrontier.size(); n > 0; n--) {
                spread(buildFrontier, all, stumpOf, cursor);
            }
        }
        open.addAll(buildFrontier);
        while (!open.isEmpty()) {
            spread(open, all, stumpOf, cursor);
        }
    }

    /** Reject building materials against the wood and record ground contacts in traversal order. */
    private static @Nullable String checkNeighbours(Scan scan, BlockPos origin, Set<BlockPos> all,
                                                    Map<BlockPos, Integer> resting) {
        for (BlockPos p : all) {
            if (radius(origin, p) > Tuning.LJ_BIG_RADIUS) {
                return "wood extends beyond the scan radius";
            }
            for (BlockPos d : Areas.N6) {
                BlockPos n = p.offset(d);
                if (all.contains(n)) {
                    continue;
                }
                BlockState st = scan.state(n);
                if (st.is(Lumberjack.GROUND)) {
                    continue;
                }
                if (!Lumberjack.treeNeighbour(scan, n, st) || st.is(BlockTags.LOGS)) {
                    return "log at " + p.toShortString() + " touches " + RegistryIds.id(st.getBlock());
                }
            }
            if (scan.state(p.below()).is(Lumberjack.GROUND)) {
                resting.put(p, resting.size());
            }
        }
        return null;
    }

    /**
     * Sorts {@code feet} by trunk into {@code out}, or says why they aren't roots. A trunk is a compact group of tall
     * columns, or the middle of {@code low} if none is tall. Everything further out has to be low.
     */
    private static @Nullable String groupTrunks(Scan scan, Set<BlockPos> low, List<BlockPos> feet,
                                                 Set<BlockPos> all, List<List<BlockPos>> out) {
        Map<BlockPos, Integer> heights = new LinkedHashMap<>();
        Set<BlockPos> tall = new LinkedHashSet<>(); // at y 0
        for (BlockPos g : feet) {
            int height = 0;
            for (BlockPos p = g; all.contains(p); p = p.above()) {
                if (!buried(scan, p)) {
                    height++;
                }
            }
            heights.put(g, height);
            if (height >= Tuning.LJ_TRUNK_HEIGHT) {
                tall.add(g.atY(0));
            }
        }
        List<double[]> centres = new ArrayList<>();
        Set<BlockPos> seen = new LinkedHashSet<>();
        for (BlockPos t : tall) {
            if (seen.contains(t)) {
                continue;
            }
            Set<BlockPos> trunk = new LinkedHashSet<>();
            Lumberjack.flood(t, tall::contains, Integer.MAX_VALUE, trunk);
            seen.addAll(trunk);
            int widthInBlocks = Math.max(width(trunk, BlockPos::getX), width(trunk, BlockPos::getZ));
            if (widthInBlocks > 2 * Tuning.LJ_TRUNK_RADIUS - 1) {
                return "trunk " + widthInBlocks + " wide";
            }
            centres.add(centre(trunk));
        }
        if (centres.isEmpty()) {
            int floor = feet.stream().mapToInt(BlockPos::getY).sorted().skip(feet.size() / 2).findFirst().getAsInt();
            List<BlockPos> trunk = low.stream().filter(p -> p.getY() >= floor + 3).toList();
            centres.add(centre(trunk.isEmpty() ? low : trunk));
        }
        return assignRoots(heights, centres, out);
    }

    /** Each resting log belongs to the closest trunk. Roots must taper with distance. */
    private static @Nullable String assignRoots(Map<BlockPos, Integer> heights, List<double[]> centres,
                                                List<List<BlockPos>> out) {
        for (double[] ignored : centres) {
            out.add(new ArrayList<>());
        }
        for (Map.Entry<BlockPos, Integer> e : heights.entrySet()) {
            BlockPos g = e.getKey();
            int best = 0;
            double dist = Double.MAX_VALUE;
            for (int i = 0; i < centres.size(); i++) {
                double d = Math.max(Math.abs(g.getX() - centres.get(i)[0]), Math.abs(g.getZ() - centres.get(i)[1]));
                if (d < dist) {
                    dist = d;
                    best = i;
                }
            }
            int away = (int) Math.round(dist);
            if (away >= Tuning.LJ_TRUNK_RADIUS && e.getValue() > rootHeight(away)) {
                return "log at " + g.toShortString() + " is " + e.getValue() + " high " + away + " from the trunk";
            }
            out.get(best).add(g);
        }
        return null;
    }

    private static void spread(Deque<BlockPos> open, Set<BlockPos> all, Map<BlockPos, Integer> stumpOf,
                               BlockPos.MutableBlockPos cursor) {
        BlockPos p = open.poll();
        Integer stump = stumpOf.get(p);
        for (BlockPos d : Areas.N26) {
            cursor.setWithOffset(p, d);
            if (!all.contains(cursor) || stumpOf.containsKey(cursor)) {
                continue;
            }
            BlockPos n = cursor.immutable();
            stumpOf.put(n, stump);
            open.add(n);
        }
    }

    private static int rootHeight(int away) {
        int[] max = Tuning.LJ_ROOT_HEIGHTS;
        return max[Math.min(away - Tuning.LJ_TRUNK_RADIUS, max.length - 1)];
    }

    private static double[] centre(Collection<BlockPos> positions) {
        return new double[] {
            positions.stream().mapToInt(BlockPos::getX).average().orElse(0),
            positions.stream().mapToInt(BlockPos::getZ).average().orElse(0)
        };
    }

    private static int width(Set<BlockPos> positions, ToIntFunction<BlockPos> axis) {
        IntSummaryStatistics s = positions.stream().mapToInt(axis).summaryStatistics();
        return s.getMax() - s.getMin() + 1;
    }

    /** Beside terrain, so not counted in the height of a root. */
    private static boolean buried(Scan scan, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (scan.state(p.relative(d)).is(Lumberjack.GROUND)) {
                return true;
            }
        }
        return false;
    }
}
