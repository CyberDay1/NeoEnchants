package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.ShapeSetting;
import java.util.Comparator;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.animal.sheep.Sheep;
*///?} else {
import net.minecraft.world.entity.animal.Sheep;
//?}
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One shearing interaction per nearby sheep, closest to the original first. */
public final class Flock {
    private static final int RADIUS = 4;
    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private Flock() {}

    public static InteractionResult shear(Player actor, LivingEntity target, InteractionHand hand, Supplier<InteractionResult> use) {
        if (ACTIVE.get() != null || !(actor instanceof ServerPlayer player) || !(target instanceof Sheep first)
            || !LoaderHooks.isRealPlayer(player) || ShapeSetting.precision(player) || player.isShiftKeyDown() || player.isSpectator()) {
            return use.get();
        }
        ServerLevel level = Mc.serverLevel(player);
        ItemStack shears = player.getItemInHand(hand);
        int rank = EnchantmentLimits.itemLevel(level, ModEnchantments.FLOCK, shears);
        if (rank == 0 || !eligible(level, player, first)) { return use.get(); }

        ACTIVE.set(true);
        try {
            var color = first.getColor();
            InteractionResult result = use.get();
            if (!result.consumesAction() || !first.isSheared()) { return result; }
            var nearby = level.getEntitiesOfClass(Sheep.class, first.getBoundingBox().inflate(RADIUS),
                s -> s != first && s.getColor() == color && s.readyForShearing() && first.distanceToSqr(s) <= RADIUS * RADIUS);
            nearby.sort(Comparator.comparingDouble((Sheep s) -> first.distanceToSqr(s)).thenComparingInt(Sheep::getId));
            int left = 4 * Math.min(rank, 4) - 1;
            for (Sheep sheep : nearby) {
                if (left == 0 || !player.isAlive() || player.isRemoved() || player.level() != level
                    || player.getItemInHand(hand) != shears || shears.isEmpty()) {
                    break;
                }
                if (!player.hasInfiniteMaterials() && shears.isDamageableItem() && shears.getMaxDamage() - shears.getDamageValue() <= 1) {
                    break;
                }
                if (sheep.getColor() != color || !eligible(level, player, sheep)) { continue; }
                interact(player, sheep, hand);
                if (sheep.isSheared()) {
                    left--;
                }
            }
            return result;
        } finally {
            ACTIVE.remove();
        }
    }

    private static boolean eligible(ServerLevel level, ServerPlayer player, Sheep sheep) {
        double reach = player.entityInteractionRange();
        return sheep.level() == level && sheep.isAlive() && !sheep.isRemoved() && sheep.readyForShearing()
            && sheep.getBoundingBox().distanceToSqr(player.getEyePosition()) < reach * reach
            && Mc.mayInteract(level, player, sheep.blockPosition()) && player.hasLineOfSight(sheep);
    }

    //? if >=26.2 && <26.3 {
    /*// NeoForge merged the specific hook into Player.interactOn during the 26.2 line.
    // Resolve the public hook once. On merged builds only the ordinary interaction runs.
    private static final class EarlyInteraction {
        private static final java.lang.reflect.Method SPECIFIC = findHook();

        private static java.lang.reflect.Method findHook() {
            try {
                return net.neoforged.neoforge.common.CommonHooks.class.getMethod("onInteractEntityAt",
                    Player.class, net.minecraft.world.entity.Entity.class, Vec3.class, InteractionHand.class);
            } catch (NoSuchMethodException merged) {
                return null;
            }
        }

        static boolean vetoed(Player player, Sheep sheep, Vec3 hit, InteractionHand hand) {
            if (SPECIFIC == null) { return false; }
            try {
                return SPECIFIC.invoke(null, player, sheep, hit, hand) != null;
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Failed to check the NeoForge interaction event", failure);
            }
        }
    }
    *///?}

    /** Use the same interaction hooks as a server-side right click. */
    private static void interact(ServerPlayer player, Sheep sheep, InteractionHand hand) {
        Vec3 hit = sheep.getBoundingBox().getCenter().subtract(sheep.position());
        //? if >=26.2 && <26.3 {
        /*if (EarlyInteraction.vetoed(player, sheep, hit, hand)) { return; }
        *///?} else if <26.2 {
        if (net.neoforged.neoforge.common.CommonHooks.onInteractEntityAt(player, sheep, hit, hand) != null) {
            return;
        }
        //?}
        //? if >=1.21.11 {
        /*player.interactOn(sheep, hand, hit);
        *///?} else {
        player.interactOn(sheep, hand);
        //?}
    }
}
