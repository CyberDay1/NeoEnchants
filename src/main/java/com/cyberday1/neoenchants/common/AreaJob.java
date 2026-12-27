package com.cyberday1.neoenchants.common;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.GameType;

/** Runs small plans in the original break session and large ones in independently paid server turns. */
abstract class AreaJob {
    final BreakSession cut;
    private final ResourceKey<Enchantment> enchantment;
    private final ItemStack held;
    private final GameType mode;
    private final int rank;
    private boolean cancelled;
    private long rewardNanosPerBlock;

    AreaJob(BreakSession cut, ResourceKey<Enchantment> enchantment) {
        this.cut = cut;
        this.enchantment = enchantment;
        held = cut.held;
        mode = cut.player.gameMode.getGameModeForPlayer();
        rank = EnchantmentLimits.itemLevel(cut.level, enchantment, cut.tool);
    }

    abstract boolean complete();

    /** Attempt one target. Return false to stop the job. Skips and vetoes also consume budget. */
    abstract boolean step(BreakSession batch);

    void onQueue() {
        // Only jobs that read targets lazily need to snapshot them before yielding.
    }

    void afterBatch(BreakSession batch) {
        // Most jobs leave all rewards in the batch for Pipeline.finish.
    }

    void onCancel() {
        // Jobs that reserve drops across ticks must return them here.
    }

    void onTurn(long elapsedNanos) {
        // Only profiled jobs collect time spent across turns.
    }

    enum StartResult { COMPLETE, INTERRUPTED, QUEUED }

    final StartResult start(int plannedExtras) {
        // Include the original break in the threshold. Queued turns charge only the remaining work.
        if (!validCut()) { return StartResult.INTERRUPTED; }
        int budget = AreaQueue.blocksPerTick();
        if (plannedExtras < budget) {
            // Preserve a modded tool's extended reach unless a callback moves its user out of range.
            var startPos = cut.player.position();
            // A vetoed crop may require a spare. Bound those attempts even on the instant path.
            for (int attempts = 1; !complete() && attempts < budget; attempts++) {
                if (!step(cut) || !validCut()) { return StartResult.INTERRUPTED; }
                var current = cut.player.position();
                if (!current.equals(startPos) && !cut.origin.closerToCenterThan(current, Tuning.AREA_WORK_RADIUS)) {
                    return StartResult.INTERRUPTED;
                }
            }
            if (complete()) {
                afterBatch(cut);
                return StartResult.COMPLETE;
            }
        }
        onQueue();
        AreaQueue.enqueue(this);
        return StartResult.QUEUED;
    }

    private boolean validCut() {
        ServerPlayer p = cut.player;
        return !cancelled && p.getMainHandItem() == held && !held.isEmpty() && cut.playerPresent()
            && !p.isSpectator() && p.gameMode.getGameModeForPlayer() == mode
            && cut.level.isLoaded(cut.origin) && rank > 0 && EnchantmentLimits.itemLevel(cut.level, enchantment, held) == rank;
    }

    final boolean canContinue() {
        ServerPlayer p = cut.player;
        return validCut() && cut.level.getServer().getPlayerList().getPlayer(p.getUUID()) == p
            && cut.origin.closerToCenterThan(p.position(), Tuning.AREA_WORK_RADIUS);
    }

    final boolean done() {
        return cancelled || complete();
    }

    final void cancel() {
        if (cancelled) { return; }
        cancelled = true;
        onCancel();
    }

    /** Leave time for the next break and for settlement of the whole batch. */
    private boolean timeForAnother(BreakSession batch, int attempts, long start, long deadline) {
        long now = System.nanoTime();
        if (now - deadline >= 0) { return false; }
        // A single attempt includes all turn startup costs. Multiplying it (or the cost of
        // closing a one-block batch) by the next batch size can keep a cold server at one
        // block per tick. Sample a second target if at least a third of this share remains.
        if (attempts == 1) { return deadline - now > (deadline - start) / 3; }
        long next = (now - start) / attempts;
        long reward = rewardNanosPerBlock;
        if (reward == 0) {
            reward = batch.replants.isEmpty() ? next / 2 : next;
        }
        return deadline - now > next + reward * (batch.extra.size() + 1);
    }

    /** Capture is active only during each individual destroyBlock call, never between turns. */
    final int advance(int quota, long deadline) {
        long start = System.nanoTime();
        if (!canContinue()) {
            cancel();
            return 0;
        }
        BreakSession s = new BreakSession(cut.player, cut.level, cut.origin, cut.originState, held);
        s.broke = true;
        int attempts = 0;
        long settling;
        try {
            do {
                attempts++;
                if (!step(s)) {
                    cancel();
                }
                // A claim or drop callback may teleport the player, change mode or strip an enchantment.
                if (!cancelled && !canContinue()) { cancel(); }
            } while (!done() && attempts < quota && timeForAnother(s, attempts, start, deadline));
            settling = System.nanoTime();
            if (!cancelled) {
                afterBatch(s);
            }
        } finally {
            Sessions.close(s);
        }
        if (!cancelled) {
            long end = System.nanoTime();
            if (s.extra.size() > 1) {
                long measured = (end - settling) / s.extra.size();
                // React immediately to slow callbacks, then ease back as cheaper batches finish.
                rewardNanosPerBlock = Math.max(measured, rewardNanosPerBlock / 2);
            }
            onTurn(end - start);
        }
        return attempts;
    }
}
