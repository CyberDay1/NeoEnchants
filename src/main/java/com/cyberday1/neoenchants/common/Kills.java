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
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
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
    private record Reward(int intuition, int pull, @Nullable UUID pullTo) {}
    private static final Map<LivingEntity, Reward> REWARDS = new WeakHashMap<>();
    private static final String DRAGON_INTUITION = NeoEnchants.MOD_ID + ":dragon_intuition";
    private static final String DRAGON_RECIPIENT = NeoEnchants.MOD_ID + ":dragon_recipient";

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
        if (victim instanceof Player || !(victim.level() instanceof ServerLevel level) || source.is(DamageTypes.THORNS)) {
            return null;
        }
        return source.getEntity() instanceof ServerPlayer p && LoaderHooks.isRealPlayer(p) && BreakSession.playerPresent(level, p) ? p : null;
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
        int pull = player == null ? 0 : level(victim, source, ModEnchantments.ENDER_PULL);
        UUID pullTo = player != null && pull >= 2 ? player.getUUID() : null;
        if (player != null) {
            // Freeze even a plain blow. A drop listener may equip an enchanted weapon before pickup.
            REWARDS.put(victim, new Reward(intuition, pull, pullTo));
        } else {
            REWARDS.remove(victim);
        }
        if (victim instanceof EnderDragon dragon) {
            // The dragon's own death counter determines which awards are still pending.
            var data = dragon.getPersistentData();
            if (intuition > 0) { data.putInt(DRAGON_INTUITION, intuition); }
            else { data.remove(DRAGON_INTUITION); }
            if (pullTo == null) {
                data.remove(DRAGON_RECIPIENT);
            } else {
                //? if >=1.21.5 {
                /*data.store(DRAGON_RECIPIENT, net.minecraft.core.UUIDUtil.CODEC, pullTo);
                *///?} else {
                data.putUUID(DRAGON_RECIPIENT, pullTo);
                //?}
            }
        }
    }

    private static @Nullable Reward reward(LivingEntity victim) {
        Reward reward = REWARDS.get(victim);
        if (reward != null || !(victim instanceof EnderDragon dragon) || !dragon.isDeadOrDying()) { return reward; }
        var data = dragon.getPersistentData();
        //? if >=1.21.5 {
        /*UUID recipient = data.read(DRAGON_RECIPIENT, net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        *///?} else {
        UUID recipient = data.hasUUID(DRAGON_RECIPIENT) ? data.getUUID(DRAGON_RECIPIENT) : null;
        //?}
        reward = new Reward(Mc.intOrZero(data, DRAGON_INTUITION), recipient == null ? 0 : 2, recipient);
        REWARDS.put(victim, reward);
        return reward;
    }

    /** May run several times per victim (ender dragon). */
    public static int xp(LivingEntity victim, int amount) {
        if (amount <= 0 || victim.level().isClientSide()) { return amount; }
        Reward reward = reward(victim);
        int level = reward == null ? 0 : EnchantmentLimits.effective(ModEnchantments.INTUITION, reward.intuition());
        return level == 0 ? amount : Pipeline.roll(amount * Pipeline.intuitionFactor(level), () -> victim.level().getRandom().nextFloat());
    }

    /** Relocate only this kill's vanilla award, leaving the XP event, orb merging and pickup intact. */
    public static Vec3 xpPosition(LivingEntity victim, Vec3 origin) {
        if (!(victim.level() instanceof ServerLevel level)) { return origin; }
        Reward reward = reward(victim);
        if (reward != null && reward.pullTo() != null && EnchantmentLimits.effective(ModEnchantments.ENDER_PULL, reward.pull()) >= 2
            && level.getPlayerByUUID(reward.pullTo()) instanceof ServerPlayer player && LoaderHooks.isRealPlayer(player)
            && BreakSession.playerPresent(level, player)) {
            return player.position();
        }
        return origin;
    }

    /** What the player can't take stays in {@code drops} and falls where the mob died. */
    public static void drops(LivingEntity victim, DamageSource source, Collection<ItemEntity> drops) {
        ServerPlayer player = killer(victim, source);
        if (player == null || !(victim.level() instanceof ServerLevel level)) { return; }
        Reward reward = REWARDS.get(victim);
        int pull = reward == null ? level(victim, source, ModEnchantments.ENDER_PULL) : reward.pull();
        for (Iterator<ItemEntity> it = drops.iterator(); it.hasNext();) {
            ItemEntity drop = it.next();
            if (Sessions.settled(drop)
                || pull > 0 && drop.level() == level && Sessions.transferable(drop) && Pipeline.pickUp(level, player, drop)) {
                it.remove();
            }
        }
    }
}
