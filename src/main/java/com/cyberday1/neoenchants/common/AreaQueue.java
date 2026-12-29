package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SequencedMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

/** One round-robin queue per server for large tree, mining and harvest operations. */
public final class AreaQueue {
    /** Server-thread only. Players take turns under one count and time budget, across all dimensions. */
    private static final Map<MinecraftServer, SequencedMap<ServerPlayer, AreaJob>> QUEUES = new HashMap<>();

    private AreaQueue() {}

    public static int blocksPerTick() {
        return EnchantmentLimits.blocksPerTick();
    }

    public static long timeBudgetNanos() {
        return EnchantmentLimits.timeBudgetNanos();
    }

    static void enqueue(AreaJob job) {
        QUEUES.computeIfAbsent(job.cut.level.getServer(), key -> new LinkedHashMap<>()).put(job.cut.player, job);
        ShapeSetting.busy(job.cut.player, true);
    }

    /** A new manual cut may follow a tool change before the next scheduled turn. */
    static boolean keepOrCancelExistingJob(ServerPlayer player) {
        var jobs = QUEUES.get(Mc.serverLevel(player).getServer());
        if (jobs == null) { return false; }
        AreaJob job = jobs.get(player);
        if (job == null) { return false; }
        if (job.canContinue()) { return true; }
        cancel(player);
        return false;
    }

    public static boolean pending(ServerPlayer player) {
        var jobs = QUEUES.get(Mc.serverLevel(player).getServer());
        return jobs != null && jobs.containsKey(player);
    }

    /** State equality cannot distinguish a player's newly placed ore from the ore in an earlier plan. */
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.isCanceled()) { return; }
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var change : multi.getReplacedBlockSnapshots()) {
                invalidate(level, change.getPos());
            }
        } else {
            invalidate(level, event.getPos());
        }
    }

    private static void invalidate(ServerLevel level, BlockPos pos) {
        var jobs = QUEUES.get(level.getServer());
        if (jobs != null) {
            for (AreaJob job : jobs.values()) {
                if (job.cut.level == level) { job.invalidate(pos); }
            }
        }
        // An instant cut can also trigger a placement from a callback.
        BreakSession active = Sessions.current();
        if (active != null && active.level == level && active.job != null) { active.job.invalidate(pos); }
    }

    public static void tick(MinecraftServer server) {
        var jobs = QUEUES.get(server);
        if (jobs == null) { return; }
        // Pre runs immediately before TickRateManager.tick(), including when stepping a frozen server.
        var rate = server.tickRateManager();
        if (rate.isFrozen() && !rate.isSteppingForward()) { return; }
        long deadline = System.nanoTime() + timeBudgetNanos();
        int remaining = blocksPerTick();
        for (int turns = jobs.size(); turns > 0 && remaining > 0 && !jobs.isEmpty(); turns--) {
            var entry = jobs.firstEntry();
            AreaJob job = entry.getValue();
            int quota = Math.ceilDiv(remaining, turns);
            // Divide the remaining time too. A slow first player should not take every turn.
            long now = System.nanoTime();
            long share = (deadline - now) / turns;
            remaining -= job.advance(quota, now + share);
            // A mod callback may have logged the player out during a break or pickup.
            if (jobs.remove(entry.getKey(), job)) {
                if (job.cancelled()) {
                    ShapeSetting.stopped(entry.getKey());
                } else if (job.done()) {
                    ShapeSetting.busy(entry.getKey(), false);
                } else {
                    jobs.putLast(entry.getKey(), job);
                }
            }
            if (System.nanoTime() - deadline >= 0) { break; }
        }
        if (jobs.isEmpty()) {
            QUEUES.remove(server, jobs);
        }
    }

    public static void cancel(ServerPlayer player) {
        BreakSession active = Sessions.current();
        if (active != null && active.player == player && active.job != null) { active.job.cancel(); }
        var jobs = QUEUES.get(Mc.serverLevel(player).getServer());
        if (jobs == null) { return; }
        var job = jobs.remove(player);
        if (jobs.isEmpty()) {
            QUEUES.remove(Mc.serverLevel(player).getServer());
        }
        if (job != null) {
            job.cancel();
            ShapeSetting.stopped(player);
        }
    }

    public static void stop(MinecraftServer server) {
        var jobs = QUEUES.remove(server);
        if (jobs != null) {
            jobs.values().forEach(AreaJob::cancel);
        }
    }
}
