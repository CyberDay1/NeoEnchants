package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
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

    private final BreakSession s;
    private final ResourceKey<Enchantment> enchantment;
    private final int rank;
    private final boolean brokenAtOrigin;

    private Replant(BreakSession s) {
        this.s = s;
        Plan first = s.replants.getFirst();
        // A manual cocoa cut can spend the hoe's last point. Never grant this exception to
        // a hand emptied by a placement listener, an extra cut or a sapling.
        brokenAtOrigin = s.held.isEmpty() && s.tool.isDamageableItem() && s.extra.isEmpty()
            && s.replants.size() == 1 && first.ownSource() && first.pos().equals(s.origin);
        enchantment = first.ownSource() ? ModEnchantments.HARVESTER : ModEnchantments.LUMBERJACK;
        rank = EnchantmentLimits.itemLevel(s.level, enchantment, s.tool);
    }

    private boolean ready() {
        return s.player.getAbilities().mayBuild && (brokenAtOrigin
            ? s.canAct() && s.held.isEmpty() && s.player.getMainHandItem().isEmpty()
            : s.canWork());
    }

    /** Protection and dynamic enchantment hooks can themselves change the player or tool. */
    private boolean permitted(BlockPos pos) {
        return ready() && s.level.isLoaded(pos) && Mc.mayInteract(s.level, s.player, pos)
            && rank > 0 && (brokenAtOrigin || EnchantmentLimits.itemLevel(s.level, enchantment, s.held) == rank)
            && ready();
    }

    static void apply(BreakSession s) {
        if (s.replants.isEmpty()) { return; }
        Replant batch = new Replant(s);
        Map<BlockPos, List<BreakSession.Drop>> bySource = null;
        for (Plan p : s.replants) {
            if (!batch.ready()) { return; }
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
            if (batch.plantFirstAvailable(p) && !payment.isEmpty()) {
                payment.shrink(1);
            }
        }
    }

    /** A giant stump has one payment and one sapling, even when the preferred spot is blocked or vetoed. */
    private boolean plantFirstAvailable(Plan plan) {
        if (plant(plan.pos(), plan.state())) { return true; }
        for (BlockPos base : plan.alternatives()) {
            if (!ready()) { return false; }
            if (plant(base, plan.state())) { return true; }
        }
        return false;
    }

    /** Mirror NeoForge item placement: hold notifications until the player's placement event is accepted. */
    private boolean plant(BlockPos pos, BlockState state) {
        ServerLevel level = s.level;
        if (level.captureBlockSnapshots || level.restoringBlockSnapshots) { return false; }
        if (!permitted(pos) || !level.getBlockState(pos).canBeReplaced()) { return false; }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).isSourceOfType(Fluids.WATER));
        }
        if (!state.canSurvive(level, pos) || !ready()) { return false; }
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
            if (placed && ready()) {
                boolean vetoed = changes.size() == 1
                    ? EventHooks.onBlockPlace(s.player, changes.getFirst(), face)
                    : EventHooks.onMultiBlockPlace(s.player, changes, face);
                // A listener may have moved or replaced the player without vetoing the event.
                // Roll back while snapshots are still private and before charging the seed.
                accepted = !vetoed && permitted(pos);
            }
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
