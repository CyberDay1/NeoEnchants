package com.cyberday1.neoenchants.api;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.EnchantmentRule;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Pack policy and integration API. IDs accept either "vein_mine" or "neoenchants:vein_mine".
 * Register restrictions in the mod constructor or common setup, before server data loads.
 * Pack settings always win over more permissive requests. No optional mod dependency is required.
 */
public final class NeoEnchantsApi {
    private NeoEnchantsApi() {}

    /** The stock survival maximum, hard safety ceiling, and active cap (zero means disabled). */
    public record Rule(int normalMax, int supportedMax, int maxLevel) {
        public boolean enabled() { return maxLevel > 0; }
        public boolean allowsOverlevels() { return maxLevel > normalMax; }
        public int effectiveLevel(int stored) { return Math.clamp(stored, 0, maxLevel); }
    }

    private static Rule snapshot(EnchantmentRule limit) {
        return new Rule(limit.normalMax(), limit.supportedMax(), limit.maxLevel());
    }

    /** Immutable local startup snapshot keyed by unqualified names, limited to this Minecraft version. */
    public static Map<String, Rule> rules() {
        Map<String, Rule> result = new LinkedHashMap<>();
        EnchantmentLimits.rules().forEach((name, limit) -> result.put(name, snapshot(limit)));
        return Collections.unmodifiableMap(result);
    }

    /** Consult the connected world's server policy, including on a remote client. */
    public static Optional<Rule> rule(Level world, String id) {
        var key = EnchantmentLimits.key(id);
        if (key == null) { return Optional.empty(); }
        return Mc.enchantment(world, key).map(EnchantmentLimits::rule).map(NeoEnchantsApi::snapshot);
    }

    /** Live effective rank including item-provided bonuses. Absent, unknown and disabled enchants return zero. */
    public static int level(Level world, ItemStack stack, String id) {
        var key = EnchantmentLimits.key(id);
        return key == null ? 0 : EnchantmentLimits.itemLevel(world, key, stack);
    }

    /**
     * Set this mod's restriction. Use 0 to disable, normalMax to forbid overlevels, or a higher
     * supported cap. Repeating the same owner/id replaces that owner's choice. The lowest cap wins.
     * @throws IllegalArgumentException if the owner is not a mod ID, the enchantment is unknown or the cap is invalid
     * @throws IllegalStateException if server data has already frozen the rules
     */
    public static void setLimit(String ownerModId, String id, int maxLevel) {
        EnchantmentLimits.setLimit(ownerModId, id, maxLevel);
    }

    /**
     * Withdraw this mod's restriction before server data loads, restoring the remaining policy.
     * @throws IllegalArgumentException if the owner is not a mod ID or the enchantment is unknown
     * @throws IllegalStateException if server data has already frozen the rules
     */
    public static void clearLimit(String ownerModId, String id) {
        EnchantmentLimits.setLimit(ownerModId, id, null);
    }
}
