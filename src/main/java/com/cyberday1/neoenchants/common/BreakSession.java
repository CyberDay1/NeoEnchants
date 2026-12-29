package com.cyberday1.neoenchants.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Drops and XP captured while one player break is in progress. */
public final class BreakSession {
    /** One buffered stack and the exact block it came from. */
    public record Drop(BlockPos source, BlockState state, ItemStack stack) {}

    public final ServerPlayer player;
    public final ServerLevel level;
    public final BlockPos origin;
    public final BlockState originState;
    /** Frozen before vanilla applies wear, used for rank and reward calculations. */
    public final ItemStack tool;
    /** Resolve effects once, on the first reward event in this batch. */
    Pipeline.Effects effects;
    /** Live stack identity prevents callbacks from substituting another tool of the same material. */
    final ItemStack held;
    private final GameType mode;
    private final Vec3 start;
    /** Present only while an area job is executing in this session. */
    AreaJob job;
    public List<Drop> drops = new ArrayList<>();
    /** Block XP as captured (before Intuition). */
    public int blockXp;
    /** XP to spawn, set by the pipeline (Intuition-scaled block XP + Smelter recipe XP). */
    public int xp;
    public boolean broke;
    /** Positions broken by an area enchantment (origin excluded). */
    public final List<BlockPos> extra = new ArrayList<>();
    /** Replanting requests, paid before any drops are smelted. */
    public final List<Replant.Plan> replants = new ArrayList<>();

    boolean playerPresent() {
        return playerPresent(level, player);
    }

    /** A closed channel can remain on the server player list until the next tick. */
    static boolean playerPresent(ServerLevel level, ServerPlayer player) {
        return player.level() == level && player.isAlive() && !player.isRemoved()
            && player.connection != null && player.connection.getConnection().isConnected()
            && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }

    /** Keep the reach of the original cut. A callback may have moved the player before planning began. */
    boolean canAct() {
        return playerPresent() && !player.isSpectator() && player.gameMode.getGameModeForPlayer() == mode
            && (start.equals(player.position()) || origin.closerToCenterThan(player.position(), Tuning.AREA_WORK_RADIUS))
            && level.isLoaded(origin);
    }

    boolean canWork() {
        return canAct() && player.getMainHandItem() == held && !held.isEmpty() && held.is(tool.getItem());
    }

    BreakSession(ServerPlayer player, ServerLevel level, BlockPos origin, BlockState originState, ItemStack held) {
        this.player = player;
        this.level = level;
        this.origin = origin.immutable();
        this.originState = originState;
        this.held = held;
        this.mode = player.gameMode.getGameModeForPlayer();
        this.start = player.position();
        this.tool = held.copy();
    }
}
