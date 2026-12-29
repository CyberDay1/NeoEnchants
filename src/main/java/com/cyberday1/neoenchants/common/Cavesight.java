package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/** Night Vision from a helmet while underground. Server only; never shortens anyone else's Night Vision. */
public final class Cavesight {
    static final class State {
        int clock;
        int lastUnder = Integer.MIN_VALUE / 2;
        /** The instance we gave, or null. */
        @Nullable MobEffectInstance ours;
        /** Only this exact incoming instance is our renewal. Event listeners can add effects recursively. */
        @Nullable MobEffectInstance applying;
        /** Its duration at the last check. Ours only counts down in between, so more means someone extended it. */
        int seen;
    }

    private Cavesight() {}

    /** Every player tick. */
    public static void tick(ServerPlayer player) {
        if (!LoaderHooks.isRealPlayer(player)) { return; }
        State s = LoaderHooks.visionState(player);
        if (s.clock++ % Tuning.CAVE_CHECK_INTERVAL != 0) { return; }
        MobEffectInstance now = player.getEffect(MobEffects.NIGHT_VISION);
        reconcile(player, s, now);
        int rank = player.isAlive() && !player.isSpectator()
            ? EnchantmentLimits.itemLevel(player.level(), ModEnchantments.CAVESIGHT, player.getItemBySlot(EquipmentSlot.HEAD)) : 0;
        boolean under = rank > 0 && underground(Mc.serverLevel(player), BlockPos.containing(player.getEyePosition()), rank);
        if (under) {
            s.lastUnder = s.clock;
        }
        if (s.ours != null) {
            if (rank == 0 || s.clock - s.lastUnder > Tuning.CAVE_GRACE) {
                stop(player, s);
            } else if (s.seen < Tuning.CAVE_RENEW_BELOW) { give(player, s, null); }
        } else if (under && now == null) {
            give(player, s, null);
        } else if (under && now.getAmplifier() == 0 && !now.isInfiniteDuration() && now.getDuration() < Tuning.CAVE_RENEW_BELOW) {
            give(player, s, new MobEffectInstance(now));
        }
    }

    private static boolean looksOurs(MobEffectInstance e) {
        return e.getAmplifier() == 0 && e.isAmbient() && !e.isVisible() && !e.showIcon();
    }

    /** Rebind an explicitly saved grant once, including before the player's first tick. */
    private static void reconcile(ServerPlayer player, State s, @Nullable MobEffectInstance now) {
        if (!LoaderHooks.hasVision(player)) {
            s.ours = null;
        } else if (now != null && looksOurs(now) && !now.isInfiniteDuration()
            && (s.ours == null ? now.getDuration() <= Tuning.CAVE_EFFECT : now == s.ours && now.getDuration() <= s.seen)) {
            own(s, now);
        } else {
            LoaderHooks.takeVision(player);
            s.ours = null;
        }
    }

    /** A fresh effect or forced replacement cannot inherit a previous grant, even if saved before our next check. */
    public static void replaced(ServerPlayer player, MobEffectInstance effect) {
        if (effect.getEffect().equals(MobEffects.NIGHT_VISION) && LoaderHooks.hasVision(player)
            && player.getEffect(MobEffects.NIGHT_VISION) == effect) {
            LoaderHooks.takeVision(player);
            LoaderHooks.visionState(player).ours = null;
        }
    }

    /** Vanilla merges same-level grants by keeping the longer timer. Let it see only real potion time. */
    public static @Nullable MobEffectInstance beforeMerge(ServerPlayer player, MobEffectInstance active, MobEffectInstance incoming) {
        if (!active.getEffect().equals(MobEffects.NIGHT_VISION) || !LoaderHooks.hasVision(player)) { return null; }
        State s = LoaderHooks.visionState(player);
        if (incoming == s.applying) { return null; }
        reconcile(player, s, active);
        if (s.ours == null) { return null; }
        MobEffectInstance potion = remaining(player, s);
        s.ours = null;
        return potion != null ? potion : new MobEffectInstance(MobEffects.NIGHT_VISION, 0);
    }

    /** Keep the helmet lit for a short grant, even one that expires before the next cave check. */
    public static boolean keepCovering(ServerPlayer player, MobEffectInstance active, MobEffectInstance potion) {
        if (potion.getAmplifier() != 0 || potion.isInfiniteDuration() || potion.getDuration() >= Tuning.CAVE_RENEW_BELOW
            || potion.getDuration() >= active.getDuration() || player.getEffect(MobEffects.NIGHT_VISION) != active) {
            return false;
        }
        // The saved timer is relative to the start of this grant, not the instant the new potion arrived.
        int elapsed = Tuning.CAVE_EFFECT - active.getDuration();
        LoaderHooks.saveVision(player, withDuration(potion, potion.getDuration() + elapsed));
        own(LoaderHooks.visionState(player), active);
        return true;
    }

    private static void own(State s, @Nullable MobEffectInstance e) {
        s.ours = e;
        s.seen = e == null ? 0 : e.getDuration();
    }

    private static void give(ServerPlayer player, State s, @Nullable MobEffectInstance borrowed) {
        s.applying = new MobEffectInstance(MobEffects.NIGHT_VISION, Tuning.CAVE_EFFECT, 0, true, false, false);
        try {
            if (!player.addEffect(s.applying)) { return; }
        } finally {
            s.applying = null;
        }
        // Only advance the saved potion's reference time after a successful renewal.
        if (s.ours != null) {
            borrowed = remaining(player, s);
        }
        MobEffectInstance e = player.getEffect(MobEffects.NIGHT_VISION);
        own(s, e != null && looksOurs(e) && e.getDuration() == Tuning.CAVE_EFFECT ? e : null);
        if (s.ours != null) {
            LoaderHooks.saveVision(player, borrowed);
        }
    }

    /** Both durations survive a save. Only time spent ticking the active grant counts against the potion. */
    private static @Nullable MobEffectInstance remaining(ServerPlayer player, State s) {
        MobEffectInstance f = LoaderHooks.takeVision(player);
        if (f == null) { return null; }
        int left = f.getDuration() - (Tuning.CAVE_EFFECT - s.seen);
        return left > 0 ? withDuration(f, left) : null;
    }

    private static MobEffectInstance withDuration(MobEffectInstance effect, int ticks) {
        return new MobEffectInstance(MobEffects.NIGHT_VISION, ticks, 0, effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }

    /** Ends ours at once; an effect we took over gets the rest of its time back. */
    private static void stop(ServerPlayer player, State s) {
        if (!player.removeEffect(MobEffects.NIGHT_VISION)) { return; }
        MobEffectInstance f = remaining(player, s);
        s.ours = null;
        if (f != null) {
            player.addEffect(f);
        }
    }

    /** No sky light at the eyes, and well below the ground surface. Water and leaves are not ground. */
    public static boolean underground(ServerLevel level, BlockPos eyes) {
        return underground(level, eyes, 1);
    }

    public static boolean underground(ServerLevel level, BlockPos eyes, int rank) {
        boolean sky = level.dimensionType().hasSkyLight();
        boolean ceiling = level.dimensionType().hasCeiling();
        boolean end = level.dimension() == Level.END || level.dimensionTypeRegistration().is(BuiltinDimensionTypes.END);
        if (rank < 1 || (rank < 2 && (!sky || ceiling || end))) { return false; }
        if (sky && level.getBrightness(LightLayer.SKY, eyes) > 0) { return false; }
        // A global roof would count the entire Nether. Require nearby solid cover in these dimensions.
        // Apply the same rule in both versions of the End, with and without skylight.
        if (!sky || ceiling || end) {
            BlockPos.MutableBlockPos pos = eyes.mutable();
            int cover = 0;
            for (int i = 0; i < 2 * Tuning.CAVE_DEPTH; i++) {
                var state = level.getBlockState(pos.move(0, 1, 0));
                if (!state.is(BlockTags.LEAVES) && state.isCollisionShapeFullBlock(level, pos)) {
                    cover++;
                }
                if (cover >= Tuning.CAVE_DEPTH) { return true; }
            }
            return false;
        }
        // The first ignores fluids, the second leaves.
        int surface = Math.min(level.getHeight(Heightmap.Types.OCEAN_FLOOR, eyes.getX(), eyes.getZ()),
            level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, eyes.getX(), eyes.getZ()));
        return surface - eyes.getY() >= Tuning.CAVE_DEPTH;
    }
}
