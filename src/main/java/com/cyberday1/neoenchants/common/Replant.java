package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Stage 5a: Lumberjack sapling / Harvester seed replant, paid from the buffered drops. */
public final class Replant {
    /**
     * Place {@code state} at {@code pos}, paying one {@code seed} from the buffer: only from drops of this exact
     * position if {@code ownSource}. If nothing could be paid, replant anyway unless {@code seedRequired}.
     */
    public record Plan(BlockPos pos, BlockState state, Item seed, boolean ownSource, boolean seedRequired,
                       List<BlockPos> alternatives) {
        public Plan(BlockPos pos, BlockState state, Item seed, boolean ownSource, boolean seedRequired) {
            this(pos, state, seed, ownSource, seedRequired, List.of());
        }
    }

    private Replant() {}

    static void apply(BreakSession s) {
        Map<BlockPos, List<BreakSession.Drop>> bySource = null;
        for (Plan p : s.replants) {
            List<BreakSession.Drop> candidates = s.drops;
            if (p.ownSource()) {
                // Index once per field. Keep the original stack references and drop order for each crop.
                if (bySource == null) {
                    bySource = HashMap.newHashMap(s.replants.size());
                    for (BreakSession.Drop d : s.drops) {
                        bySource.computeIfAbsent(d.source(), key -> new ArrayList<>(2)).add(d);
                    }
                }
                candidates = bySource.getOrDefault(p.pos(), List.of());
            }
            ItemStack payment = seed(candidates, p.seed());
            if (payment.isEmpty() && p.seedRequired()) { continue; }
            if (plantFirstAvailable(s, p) && !payment.isEmpty()) {
                payment.shrink(1);
            }
        }
    }

    /** A giant stump has one payment and one sapling, even when the preferred spot is blocked or vetoed. */
    private static boolean plantFirstAvailable(BreakSession s, Plan plan) {
        if (plant(s, plan.pos(), plan.state())) { return true; }
        for (BlockPos base : plan.alternatives()) {
            if (plant(s, base, plan.state())) { return true; }
        }
        return false;
    }

    /** Mirror NeoForge item placement: hold notifications until the player's placement event is accepted. */
    private static boolean plant(BreakSession s, BlockPos pos, BlockState state) {
        ServerLevel level = s.level;
        if (level.captureBlockSnapshots || level.restoringBlockSnapshots) { return false; }
        if (!level.isLoaded(pos) || !s.player.getAbilities().mayBuild || !Mc.mayInteract(level, s.player, pos)
            || !level.getBlockState(pos).canBeReplaced()) { return false; }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).isSourceOfType(Fluids.WATER));
        }
        if (!state.canSurvive(level, pos)) { return false; }
        int start = level.capturedBlockSnapshots.size();
        List<BlockSnapshot> changes;
        boolean placed;
        level.captureBlockSnapshots = true;
        try {
            placed = level.setBlock(pos, state, Block.UPDATE_ALL);
        } finally {
            level.captureBlockSnapshots = false;
            List<BlockSnapshot> captured = level.capturedBlockSnapshots.subList(start, level.capturedBlockSnapshots.size());
            changes = List.copyOf(captured);
            captured.clear();
        }
        if (changes.isEmpty()) { return false; }
        Direction face = state.getBlock() instanceof CocoaBlock ? state.getValue(CocoaBlock.FACING).getOpposite() : Direction.UP;
        boolean accepted = false;
        try {
            accepted = placed && !(changes.size() == 1
                ? EventHooks.onBlockPlace(s.player, changes.getFirst(), face)
                : EventHooks.onMultiBlockPlace(s.player, changes, face));
        } finally {
            if (!accepted) {
                level.restoringBlockSnapshots = true;
                try {
                    for (BlockSnapshot change : changes.reversed()) {
                        change.restore();
                    }
                } finally {
                    level.restoringBlockSnapshots = false;
                }
            }
        }
        if (!accepted) { return false; }
        for (BlockSnapshot change : changes) {
            BlockPos at = change.getPos();
            BlockState current = level.getBlockState(at);
            current.onPlace(level, at, change.getState(), false);
            level.markAndNotifyBlock(at, level.getChunkAt(at), change.getState(), current, change.getFlags(), 512);
        }
        return level.getBlockState(pos).is(state.getBlock());
    }

    private static ItemStack seed(List<BreakSession.Drop> drops, Item item) {
        for (BreakSession.Drop d : drops) {
            if (!d.stack().isEmpty() && d.stack().is(item)) { return d.stack(); }
        }
        return ItemStack.EMPTY;
    }
}
