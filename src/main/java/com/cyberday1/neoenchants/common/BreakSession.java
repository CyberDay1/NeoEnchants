package com.cyberday1.neoenchants.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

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
    /** Live stack identity prevents callbacks from substituting another tool of the same material. */
    final ItemStack held;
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
        return player.level() == level && player.isAlive() && !player.isRemoved();
    }

    BreakSession(ServerPlayer player, ServerLevel level, BlockPos origin, BlockState originState, ItemStack held) {
        this.player = player;
        this.level = level;
        this.origin = origin.immutable();
        this.originState = originState;
        this.held = held;
        this.tool = held.copy();
    }
}
