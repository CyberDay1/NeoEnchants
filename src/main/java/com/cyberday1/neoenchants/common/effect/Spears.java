//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

public final class Spears {
    private Spears() {}

    public static final float SHORT_REACH = 2.0F;
    private static final Set<ServerPlayer> SPENT = Collections.newSetFromMap(new WeakHashMap<>());

    public static void register() {
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Start event) -> {
            if (event.getEntity() instanceof ServerPlayer player) SPENT.remove(player);
        });
    }

    public static boolean shortGrip(Entity attacker, EquipmentSlot slot) {
        if (!(attacker instanceof ServerPlayer player) || !player.isShiftKeyDown() || !LoaderHooks.isRealPlayer(player)) return false;
        ItemStack stack = player.getItemBySlot(slot);
        return stack.is(ItemTags.SPEARS) && EnchantmentLimits.itemLevel(player.level(), ModEnchantments.SHORT_GRIP, stack) > 0;
    }

    public static Collection<EntityHitResult> nearest(Vec3 eye, Collection<EntityHitResult> hits) {
        // Vanilla extends the ray by forward motion. Cap the actual contact point, even when moving.
        return hits.stream().filter(hit -> eye.distanceToSqr(hit.getLocation()) < SHORT_REACH * SHORT_REACH)
            .min(Comparator.comparingDouble(hit -> eye.distanceToSqr(hit.getLocation()))).stream().toList();
    }

    public static void postShortGrip(ServerPlayer player) {
        // Match EnchantmentHelper.doPostPiercingAttackEffects, excluding only Lunge.
        EnchantmentHelper.runIterationOnItem(player.getWeaponItem(), EquipmentSlot.MAINHAND, player, (enchantment, level, item) -> {
            if (!enchantment.is(Enchantments.LUNGE)) enchantment.value().doPostPiercingAttack(player.level(), level, item, player);
        });
    }

    public static boolean canBrace(ServerPlayer player, EquipmentSlot slot, Mob mob) {
        if (!player.isShiftKeyDown() || !player.onGround() || player.isPassenger() || !player.isUsingItem()
            || player.getUsedItemHand().asEquipmentSlot() != slot || player.getKnownMovement().horizontalDistanceSqr() > 0.0001
            || SPENT.contains(player) || !LoaderHooks.isRealPlayer(player)) return false;
        if (!(mob instanceof Enemy) || mob.isPassenger() || mob.isAlliedTo(player)) return false;
        Vec3 towardPlayer = player.position().subtract(mob.position()).multiply(1, 0, 1);
        if (mob.getKnownSpeed().dot(towardPlayer) <= 0) return false;
        ItemStack stack = player.getItemBySlot(slot);
        return stack.is(ItemTags.SPEARS) && EnchantmentLimits.itemLevel(player.level(), ModEnchantments.BRACE, stack) > 0;
    }

    public static void stopRush(ServerPlayer player, Mob mob) {
        if (!SPENT.add(player)) return;
        mob.getNavigation().stop();
        Vec3 motion = mob.getDeltaMovement();
        mob.push(-motion.x, 0, -motion.z);
    }
}
*///?}
