package com.cyberday1.neoenchants.common;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Bounded searches from an already broken block. Neither traversal loads chunks. */
public final class BlockSearch {
    private BlockSearch() {}

    /** Up to {@code max} matching positions connected to {@code origin} (26 neighbours), nearest first; origin excluded. */
    public static List<BlockPos> nearest(Level level, BlockPos origin, int max, BiPredicate<BlockPos, BlockState> match) {
        max = Math.min(max, Tuning.VEIN_CAPS[Tuning.VEIN_CAPS.length - 1] - 1);
        if (max <= 0) { return List.of(); }
        Comparator<BlockPos> nearest = Comparator.comparingDouble((BlockPos p) -> p.distSqr(origin))
            .thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ);
        Queue<BlockPos> open = new PriorityQueue<>(nearest);
        LongOpenHashSet seen = new LongOpenHashSet(max);
        seen.add(origin.asLong());
        List<BlockPos> out = new ArrayList<>(max);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos p = origin;
        while (out.size() < max) {
            for (BlockPos d : Areas.N26) {
                cursor.setWithOffset(p, d);
                if (!seen.add(cursor.asLong()) || !level.isLoaded(cursor)) { continue; }
                // Only retain distinct positions. Harvest hooks may keep the position passed to them.
                BlockPos n = cursor.immutable();
                if (match.test(n, level.getBlockState(n))) {
                    open.add(n);
                }
            }
            if (open.isEmpty()) { break; }
            p = open.poll();
            out.add(p);
        }
        return out;
    }

    /** Walk a field in breadth-first order. The visitor returns whether to continue through a matching cell. */
    public static void field(Level level, BlockPos origin, Predicate<BlockState> matches, BiPredicate<BlockPos, BlockState> visit) {
        Deque<BlockPos> open = new ArrayDeque<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        seen.add(origin.asLong());
        open.add(origin);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (!open.isEmpty()) {
            BlockPos pos = open.removeFirst();
            if (pos != origin) {
                if (!level.isLoaded(pos)) { continue; }
                BlockState state = level.getBlockState(pos);
                if (!matches.test(state) || !visit.test(pos, state)) { continue; }
            }
            for (BlockPos offset : Areas.N8) {
                if (seen.size() >= Tuning.HARVEST_SCAN) { break; }
                cursor.setWithOffset(pos, offset);
                if (seen.add(cursor.asLong()) && level.isLoaded(cursor) && matches.test(level.getBlockState(cursor))) {
                    open.addLast(cursor.immutable());
                }
            }
        }
    }
}
