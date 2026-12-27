package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;

public final class ModEnchantments {
    public static final ResourceKey<Enchantment> VEIN_MINE = RegistryIds.enchantmentKey("vein_mine");
    public static final ResourceKey<Enchantment> LUMBERJACK = RegistryIds.enchantmentKey("lumberjack");
    public static final ResourceKey<Enchantment> SMELTER = RegistryIds.enchantmentKey("smelter");
    public static final ResourceKey<Enchantment> ENDER_PULL = RegistryIds.enchantmentKey("ender_pull");
    public static final ResourceKey<Enchantment> HARVESTER = RegistryIds.enchantmentKey("harvester");
    public static final ResourceKey<Enchantment> INTUITION = RegistryIds.enchantmentKey("intuition");
    public static final ResourceKey<Enchantment> CAVESIGHT = RegistryIds.enchantmentKey("cavesight");
    public static final ResourceKey<Enchantment> SOFT_STEP = RegistryIds.enchantmentKey("soft_step");
    public static final ResourceKey<Enchantment> CULTIVATOR = RegistryIds.enchantmentKey("cultivator");
    public static final ResourceKey<Enchantment> PRESERVATION = RegistryIds.enchantmentKey("preservation");
    public static final ResourceKey<Enchantment> WAYBACK = RegistryIds.enchantmentKey("wayback");
    public static final ResourceKey<Enchantment> FLOCK = RegistryIds.enchantmentKey("flock");
    public static final ResourceKey<Enchantment> CONCUSSION = RegistryIds.enchantmentKey("concussion");
    public static final ResourceKey<Enchantment> RECALL = RegistryIds.enchantmentKey("recall");
    public static final ResourceKey<Enchantment> SURE_GRIP = RegistryIds.enchantmentKey("sure_grip");
    public static final ResourceKey<Enchantment> AIRBRAKE = RegistryIds.enchantmentKey("airbrake");
    public static final ResourceKey<Enchantment> BULWARK = RegistryIds.enchantmentKey("bulwark");
    public static final ResourceKey<Enchantment> HEEL = RegistryIds.enchantmentKey("heel");
    public static final ResourceKey<Enchantment> RETREAT = RegistryIds.enchantmentKey("retreat");
    public static final ResourceKey<Enchantment> SMOTHERING = RegistryIds.enchantmentKey("smothering");
    public static final ResourceKey<Enchantment> SHORT_GRIP = RegistryIds.enchantmentKey("short_grip");
    public static final ResourceKey<Enchantment> BRACE = RegistryIds.enchantmentKey("brace");
    public static final ResourceKey<Enchantment> MOORING = RegistryIds.enchantmentKey("mooring");
    public static final ResourceKey<Enchantment> AIR_RESERVES = RegistryIds.enchantmentKey("air_reserves");

    /** Keys describe names on every version. Only this target's entries can be registered. */
    public static final List<ResourceKey<Enchantment>> ALL = List.of(VEIN_MINE, LUMBERJACK, SMELTER, ENDER_PULL,
        HARVESTER, INTUITION, CAVESIGHT, SOFT_STEP, CULTIVATOR, PRESERVATION, WAYBACK, FLOCK,
        SHORT_GRIP, BRACE, MOORING, AIR_RESERVES, CONCUSSION, RECALL, SURE_GRIP, AIRBRAKE,
        BULWARK, HEEL, RETREAT, SMOTHERING).stream()
        .filter(key -> !GearCatalog.ABSENT.contains(RegistryIds.path(key)))
        .toList();

    static final Map<String, EnchantmentRule> DEFAULTS;

    static {
        Map<String, EnchantmentRule> defaults = new LinkedHashMap<>();
        for (var key : ALL) {
            String name = RegistryIds.path(key);
            defaults.put(name, EnchantmentRule.defaults(name));
        }
        DEFAULTS = Collections.unmodifiableMap(defaults);
    }

    private ModEnchantments() {}
}
