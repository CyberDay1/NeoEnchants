package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;

/** Extinguish a lingering burn after 30 uninterrupted ticks crouched in one safe spot. */
public final class Smothering {
    private static final int HOLD_TICKS = 30;
    private static final Map<ServerPlayer, Hold> HOLDS = new WeakHashMap<>();

    private static final class Hold {
        final ResourceKey<Level> dimension;
        final Vec3 origin;
        int ticks;

        Hold(ServerPlayer player) {
            dimension = player.level().dimension();
            origin = player.position();
        }
    }

    private Smothering() {}

    public static void tick(ServerPlayer player) {
        if (!player.isOnFire() || !player.isShiftKeyDown() || !player.isCrouching() || !player.onGround()
            || player.isPassenger() || !player.isAlive() || player.isSpectator() || !LoaderHooks.isRealPlayer(player)
            || EnchantmentLimits.itemLevel(player.level(), ModEnchantments.SMOTHERING, player.getItemBySlot(EquipmentSlot.CHEST)) < 1
            || touchingHeat(player)) {
            if (!HOLDS.isEmpty()) {
                HOLDS.remove(player);
            }
            return;
        }
        // A remote player's velocity can be zero while walking. Compare positions against a fixed anchor.
        Hold hold = HOLDS.get(player);
        if (hold == null) {
            hold = new Hold(player);
            HOLDS.put(player, hold);
        } else if (hold.dimension != player.level().dimension() || player.distanceToSqr(hold.origin) > 1.0E-8) {
            HOLDS.put(player, new Hold(player));
            return;
        }
        hold.ticks++;
        if (hold.ticks == HOLD_TICKS) {
            HOLDS.remove(player);
            player.extinguishFire();
        }
    }

    /** Check the whole body, including a newly placed hazard before the fluid cache updates. */
    private static boolean touchingHeat(ServerPlayer player) {
        if (player.isInLava()) { return true; }
        var box = player.getBoundingBox().deflate(1.0E-6);
        var min = BlockPos.containing(box.minX, box.minY, box.minZ);
        var max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!player.level().isLoaded(pos)) { return true; }
            var state = player.level().getBlockState(pos);
            if (state.is(BlockTags.FIRE) || state.getFluidState().is(FluidTags.LAVA)
                || state.is(Blocks.LAVA_CAULDRON) || CampfireBlock.isLitCampfire(state)) {
                return true;
            }
        }
        return false;
    }
}
