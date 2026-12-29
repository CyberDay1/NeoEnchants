package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.mixin.ItemEntityAccessor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jetbrains.annotations.Nullable;

/** Session lifecycle: wrapped around destroyBlock by the shared mixin, fed by the loader capture hooks. */
public final class Sessions {
    /** Separate the session's rewards from one destroyBlock call's removal result and tool cost. */
    private static final class Attempt {
        final BreakSession session;
        final BlockPos pos;
        final boolean free;
        final @Nullable BlockState expected;
        boolean removed;

        Attempt(BreakSession session, BlockPos pos, boolean free, @Nullable BlockState expected) {
            this.session = session;
            this.pos = pos.immutable();
            this.free = free;
            this.expected = expected;
        }

        boolean valid(boolean beforeWear) {
            if (expected == null) { return true; }
            if (beforeWear && !free && (!session.level.isLoaded(pos)
                || expected.getDestroySpeed(session.level, pos) > 0 && !Areas.toolOk(session))) { return false; }
            return session.job.validTarget(pos, expected);
        }
    }

    private static final ThreadLocal<Attempt> ACTIVE = new ThreadLocal<>();
    /** Test hook: sees each session as it closes, before any stage runs. */
    public static @Nullable Consumer<BreakSession> observer;
    /** Test hook: runs after the area enchantments, still inside the session. */
    public static @Nullable Consumer<BreakSession> extraBreaks;
    private Sessions() {}

    public static @Nullable BreakSession current() {
        Attempt a = ACTIVE.get();
        return a == null ? null : a.session;
    }

    /** Only calls by the same player in the same level share rewards. Suspend capture for fake players. */
    public static boolean wrapBreak(ServerPlayer player, BlockPos pos, BooleanSupplier original) {
        Attempt parent = ACTIVE.get();
        if (parent != null && parent.expected != null && parent.session.player == player && parent.pos.equals(pos)) {
            // An invalidated extra must never turn into a new manual break in another dimension.
            return parent.valid(true) && original.getAsBoolean();
        }
        ServerLevel level = Mc.serverLevel(player);
        if (parent != null && parent.session.player == player && parent.session.level == level) {
            return original.getAsBoolean();
        }
        try {
            if (!LoaderHooks.isRealPlayer(player)) {
                ACTIVE.remove();
                return original.getAsBoolean();
            }
            return run(player, level, pos, original);
        } finally {
            if (parent != null) {
                ACTIVE.set(parent);
            }
        }
    }

    private static boolean run(ServerPlayer player, ServerLevel level, BlockPos pos, BooleanSupplier original) {
        BreakSession s = new BreakSession(player, level, pos, level.getBlockState(pos), player.getMainHandItem());
        Attempt origin = new Attempt(s, pos, false, null);
        ACTIVE.set(origin);
        try {
            boolean accepted = original.getAsBoolean();
            s.broke = accepted && origin.removed;
            if (s.broke && s.playerPresent()) {
                Areas.run(s);
            }
            if (s.broke && extraBreaks != null) {
                extraBreaks.accept(s);
            }
            return accepted;
        } finally {
            ACTIVE.remove();
            close(s);
        }
    }

    /** A callback can disconnect or move the player. Release unmodified loot in the original level. */
    static void close(BreakSession s) {
        if (observer != null) {
            observer.accept(s);
        }
        if (s.broke && s.playerPresent()) {
            Pipeline.finish(s);
        } else {
            Pipeline.discard(s);
        }
    }

    /** NeoForge can accept a destroyBlock request even when the block declines removal. */
    public static void removalResult(ServerPlayer player, BlockPos pos, boolean removed) {
        Attempt a = ACTIVE.get();
        if (a != null && a.session.player == player && a.pos.equals(pos)) {
            a.removed = removed;
        }
    }

    public static boolean freeBreak(ServerPlayer player, BlockPos pos) {
        Attempt a = ACTIVE.get();
        return a != null && a.free && a.session.player == player && a.pos.equals(pos);
    }

    /** Guard only this job's own extra break. Ordinary and unrelated nested breaks keep vanilla semantics. */
    public static boolean allowExtra(ServerPlayer player, BlockPos pos, boolean canHarvest, boolean beforeWear) {
        Attempt a = ACTIVE.get();
        return a == null || a.expected == null || a.session.player != player || !a.pos.equals(pos)
            || canHarvest && a.valid(beforeWear);
    }

    static boolean breakAt(BreakSession s, BlockPos pos, BlockState state, boolean free) {
        Attempt parent = ACTIVE.get();
        Attempt next = new Attempt(s, pos, free, state);
        if (!next.valid(true)) { return false; }
        ACTIVE.set(next);
        try {
            return s.player.gameMode.destroyBlock(pos) && next.removed;
        } finally {
            if (parent == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(parent);
            }
        }
    }

    /** A listener may already have spawned or collected the drop without removing it from the event. */
    static boolean settled(ItemEntity drop) {
        return drop.isRemoved() || drop.isAddedToLevel() || drop.getItem().isEmpty();
    }

    /** Only a fresh, ordinary entity can safely be replaced by a stack or offered for immediate pickup. */
    static boolean transferable(ItemEntity drop) {
        int delay = ((ItemEntityAccessor) drop).neoenchants$pickupDelay();
        return (delay == 0 || delay == 10) && drop.getClass() == ItemEntity.class
            && drop.getTarget() == null && ((ItemEntityAccessor) drop).neoenchants$thrower() == null
            && drop.getAge() == 0 && drop.lifespan == drop.getItem().getEntityLifespan(drop.level())
            && !drop.hasCustomName() && !drop.isNoGravity() && !drop.isInvulnerable() && !drop.isCurrentlyGlowing()
            //? if >=1.21.11 {
            /*&& drop.entityTags().isEmpty()
            *///?} else {
            && drop.getTags().isEmpty()
            //?}
            && !drop.hasAttachments() && drop.getPersistentData().isEmpty();
    }

    /** Called after the last drop listener, before NeoForge spawns accepted drops and experience. */
    public static void captureDrops(BlockDropsEvent event) {
        BreakSession s = current();
        if (s == null || s.level != event.getLevel()) { return; }
        if (event.getBreaker() != null && event.getBreaker() != s.player) { return; }
        Pipeline.Effects effects = Pipeline.effects(s);
        event.getDrops().removeIf(drop -> {
            if (settled(drop)) { return true; }
            if (!effects.collectItems() || drop.level() != s.level || !transferable(drop)) { return false; }
            if (!captureItem(s.level, event.getPos(), event.getState(), drop.getItem())) { return false; }
            // A callback can leave more than one reference to the same entity in the list.
            drop.discard();
            return true;
        });
        if ((effects.collectItems() || effects.intuition() > 0) && event.getDroppedExperience() > 0) {
            s.blockXp += event.getDroppedExperience();
            event.setDroppedExperience(0);
        }
    }

    public static boolean captureItem(LevelAccessor level, BlockPos pos, BlockState state, ItemStack stack) {
        BreakSession s = current();
        if (s == null || s.level != level || stack.isEmpty()) { return false; }
        s.drops.add(new BreakSession.Drop(pos.immutable(), state, stack.copy()));
        return true;
    }
}
