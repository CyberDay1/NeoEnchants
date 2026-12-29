package com.cyberday1.neoenchants.common;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** One validated tree. Only the cursor, wear parity and replant payments need to outlive a batch. */
final class TreeFelling extends AreaJob {
    private final Lumberjack.Fell tree;
    private final List<BlockPos> targets;
    private final int logEnd;
    private final int rootEnd;
    private final Map<Item, Integer> dropped = new HashMap<>();
    private final Map<Item, Integer> fromLeaves = new HashMap<>();
    private final List<BreakSession.Drop> reserved = new ArrayList<>();
    private int next;
    private int broken = 1; // The original cut always costs wear.
    private final long planNanos;
    private long workNanos;

    TreeFelling(BreakSession cut, Lumberjack.Fell tree, long planNanos) {
        super(cut, ModEnchantments.LUMBERJACK);
        this.tree = tree;
        this.planNanos = planNanos;
        targets = new ArrayList<>(tree.logs.size() + tree.roots.size() + tree.leaves.size() - 1);
        for (BlockPos log : tree.logs) {
            if (!log.equals(cut.origin)) {
                targets.add(log);
            }
        }
        targets.sort(Comparator.comparingDouble(p -> p.distSqr(cut.origin)));
        logEnd = targets.size();
        targets.addAll(tree.roots);
        rootEnd = targets.size();
        targets.addAll(tree.leaves);
        snapshot(targets);
    }

    void fell(long startedAt) {
        StartResult result = start(targets.size());
        workNanos = System.nanoTime() - startedAt;
        if (result == StartResult.INTERRUPTED) {
            cancel();
        } else if (result == StartResult.COMPLETE) {
            Lumberjack.report(tree, "felled", planNanos, workNanos);
        }
    }

    @Override
    void onQueue() {
        collectSaplings(cut, true);
    }

    @Override
    boolean complete() {
        return next == targets.size();
    }

    @Override
    void afterBatch(BreakSession s) {
        collectSaplings(s, !complete());
        if (!complete()) { return; }
        s.drops.addAll(reserved);
        reserved.clear();
        TreeSaplings.replant(s, tree, dropped, fromLeaves);
    }

    @Override
    void onTurn(long elapsedNanos) {
        workNanos += elapsedNanos;
        if (complete()) {
            Lumberjack.report(tree, "felled", planNanos, workNanos);
        }
    }

    @Override
    boolean step(BreakSession s) {
        int i = next;
        next++;
        boolean leaf = i >= rootEnd;
        boolean free = leaf || tree.levelTwo && broken % 2 == 1;
        if (free ? Areas.toolLeft(s) < 1 : !Areas.toolOk(s)) { return false; }
        BlockPos pos = targets.get(i);
        BlockState planned = expected(pos);
        if (planned == null) { return true; }
        boolean removed = Areas.breakAt(s, pos, state -> {
            // Leaves naturally change distance after a log is removed.
            boolean matches = leaf ? state.is(planned.getBlock()) && Lumberjack.natural(state)
                : state == planned && (i < logEnd ? tree.wood.test(state) : state.is(Lumberjack.ROOTS));
            return matches && Areas.harvestable(s, pos, state);
        }, free);
        if (removed) {
            if (leaf) { tree.cutLeaves++; }
            else { broken++; }
        }
        return true;
    }

    /** Hold at most one payment per stump per candidate species. All other loot goes through the pipeline now. */
    private void collectSaplings(BreakSession s, boolean save) {
        if (tree.bases.isEmpty()) { return; }
        int limit = tree.big ? 1 : tree.bases.size();
        for (BreakSession.Drop d : s.drops) {
            ItemStack stack = d.stack();
            if (!stack.is(ItemTags.SAPLINGS)) { continue; }
            Item item = stack.getItem();
            int previous = dropped.getOrDefault(item, 0);
            dropped.put(item, previous + stack.getCount());
            if (tree.leafBlock != null && d.state().is(tree.leafBlock)) {
                fromLeaves.merge(item, stack.getCount(), Integer::sum);
            }
            if (save && previous < limit) {
                reserved.add(new BreakSession.Drop(d.source(), d.state(), stack.split(limit - previous)));
            }
        }
        if (save) {
            s.drops.removeIf(d -> d.stack().isEmpty());
        }
    }

    @Override
    void onCancel() {
        for (var d : reserved) {
            Block.popResource(cut.level, cut.origin, d.stack());
        }
        reserved.clear();
        Lumberjack.report(tree, "cancelled", planNanos, workNanos);
    }
}
