package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Intuition and Ender-Pull on mob kills. The weapon is the one that dealt the blow, also for arrows and thrown tridents. */
public final class Kills {
    /** The XP event doesn't identify the weapon. Some mobs also award XP long after death. */
    private record Reward(int intuition, @Nullable UUID pullTo) {}
    private static final Map<LivingEntity, Reward> REWARDS = new WeakHashMap<>();

    private Kills() {}

    /** Unlike arrows, rockets do not retain the firing weapon. Capture its bonuses before it wears. */
    public static void recordRocket(FireworkRocketEntity rocket, LivingEntity shooter, ItemStack weapon) {
        if (!(shooter instanceof ServerPlayer player) || !LoaderHooks.isRealPlayer(player)) { return; }
        saveRocketLevel(rocket, weapon, ModEnchantments.INTUITION);
        saveRocketLevel(rocket, weapon, ModEnchantments.ENDER_PULL);
    }

    private static String rocketKey(ResourceKey<Enchantment> key) {
        return NeoEnchants.MOD_ID + ":" + RegistryIds.path(key);
    }

    private static void saveRocketLevel(FireworkRocketEntity rocket, ItemStack weapon, ResourceKey<Enchantment> key) {
        int rank = EnchantmentLimits.itemLevel(rocket.level(), key, weapon);
        if (rank > 0) { rocket.getPersistentData().putInt(rocketKey(key), rank); }
    }

    /** The real, living player who made this kill, or null. Killed players never count. */
    private static @Nullable ServerPlayer killer(LivingEntity victim, DamageSource source) {
        if (victim instanceof Player || !(victim.level() instanceof ServerLevel) || source.is(DamageTypes.THORNS)) {
            return null;
        }
        return source.getEntity() instanceof ServerPlayer p && LoaderHooks.isRealPlayer(p) && p.isAlive() && !p.isRemoved() ? p : null;
    }

    private static int level(LivingEntity victim, DamageSource source, ResourceKey<Enchantment> key) {
        if (source.getDirectEntity() instanceof FireworkRocketEntity rocket) {
            // A saved rocket can rejoin a world with a lower cap.
            int stored = Mc.intOrZero(rocket.getPersistentData(), rocketKey(key));
            return EnchantmentLimits.effective(key, stored);
        }
        ItemStack weapon = source.getWeaponItem();
        return weapon == null ? 0 : EnchantmentLimits.itemLevel(victim.level(), key, weapon);
    }

    public static void died(LivingEntity victim, DamageSource source) {
        if (victim.level().isClientSide()) { return; } // client entities share ids with the server's
        ServerPlayer player = killer(victim, source);
        int intuition = player == null ? 0 : level(victim, source, ModEnchantments.INTUITION);
        UUID pullTo = player != null && level(victim, source, ModEnchantments.ENDER_PULL) >= 2 ? player.getUUID() : null;
        if (intuition > 0 || pullTo != null) {
            REWARDS.put(victim, new Reward(intuition, pullTo));
        } else {
            REWARDS.remove(victim);
        }
    }

    /** May run several times per victim (ender dragon). */
    public static int xp(LivingEntity victim, int amount) {
        if (amount <= 0 || victim.level().isClientSide()) { return amount; }
        Reward reward = REWARDS.get(victim);
        int level = reward == null ? 0 : reward.intuition();
        return level == 0 ? amount : Pipeline.roll(amount * Pipeline.intuitionFactor(level), () -> victim.level().getRandom().nextFloat());
    }

    /** Relocate only this kill's vanilla award, leaving the XP event, orb merging and pickup intact. */
    public static Vec3 xpPosition(LivingEntity victim, Vec3 origin) {
        Reward reward = REWARDS.get(victim);
        if (reward != null && reward.pullTo() != null && victim.level() instanceof ServerLevel level
            && level.getPlayerByUUID(reward.pullTo()) instanceof ServerPlayer player && player.isAlive() && !player.isRemoved()) {
            return player.position();
        }
        return origin;
    }

    /** What the player can't take stays in {@code drops} and falls where the mob died. */
    public static void drops(LivingEntity victim, DamageSource source, Collection<ItemEntity> drops) {
        ServerPlayer player = killer(victim, source);
        if (player == null || level(victim, source, ModEnchantments.ENDER_PULL) == 0) { return; }
        for (Iterator<ItemEntity> it = drops.iterator(); it.hasNext();) {
            ItemEntity drop = it.next();
            if (!Sessions.transferable(drop) || drop.getItem().isEmpty()) { continue; }
            ItemStack left = Pipeline.pickUp(player, drop.getItem().copy());
            if (left.isEmpty()) {
                it.remove();
            } else {
                drop.setItem(left);
            }
        }
    }
}
