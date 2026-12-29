package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A break may finish inside the packet handler or in a later game-mode tick. */
public interface MiningHit {
    record Target(ServerLevel level, BlockPos pos, Direction face, BlockState state, ItemStack tool, GameType mode) {
        public static @Nullable Target capture(ServerPlayer player, BlockPos pos, Direction reported) {
            ServerLevel level = Mc.serverLevel(player);
            if (!level.isLoaded(pos)) { return null; }
            // Check the reported side while the player is still aiming at it. A delayed tick
            // can run after a strafe, a fall, or an unrelated change of camera angle.
            var axis = reported.getAxis();
            double distance = player.getEyePosition().get(axis) - (pos.get(axis) + 0.5);
            Direction face = distance * reported.getAxisDirection().getStep() >= 0.5 - 1.0e-5
                ? reported : Tunnels.face(player, pos);
            return new Target(level, pos.immutable(), face, level.getBlockState(pos),
                player.getMainHandItem(), player.gameMode.getGameModeForPlayer());
        }

        public boolean matches(ServerPlayer player, BlockPos origin) {
            return level == player.level() && pos.equals(origin);
        }

        public boolean staleAreaCut(ServerPlayer player, BlockPos origin) {
            if (matches(player, origin) && level.isLoaded(pos) && level.getBlockState(pos) == state
                && player.getMainHandItem() == tool && player.gameMode.getGameModeForPlayer() == mode) {
                return false;
            }
            // Keep ordinary vanilla breaks outside our guard, including a swap between plain tools.
            return areaTool(level, tool) || areaTool(Mc.serverLevel(player), player.getMainHandItem());
        }

        private static boolean areaTool(ServerLevel level, ItemStack stack) {
            return EnchantmentLimits.itemLevel(level, ModEnchantments.VEIN_MINE, stack) > 0
                || EnchantmentLimits.itemLevel(level, ModEnchantments.LUMBERJACK, stack) > 0
                || EnchantmentLimits.itemLevel(level, ModEnchantments.HARVESTER, stack) > 0;
        }
    }

    @Nullable Direction neoenchants$face(BlockPos pos);
}
