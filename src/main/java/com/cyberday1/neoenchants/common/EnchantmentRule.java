package com.cyberday1.neoenchants.common;

/** Internal policy value. The public API exposes its own immutable snapshot. */
public record EnchantmentRule(int normalMax, int supportedMax, int maxLevel) {
    static EnchantmentRule defaults(String name) {
        return switch (name) {
            case "vein_mine" -> new EnchantmentRule(5, 10, 10);
            case "intuition" -> new EnchantmentRule(4, 10, 10);
            case "cultivator", "harvester", "flock", "airbrake", "bulwark" -> new EnchantmentRule(2, 4, 4);
            case "air_reserves" -> new EnchantmentRule(2, 5, 5);
            case "lumberjack", "ender_pull", "cavesight", "concussion" -> new EnchantmentRule(2, 2, 2);
            default -> new EnchantmentRule(1, 1, 1);
        };
    }

    public boolean enabled() {
        return maxLevel > 0;
    }

    public boolean allowsOverlevels() {
        return maxLevel > normalMax;
    }

    int effectiveLevel(int stored) {
        return Math.clamp(stored, 0, maxLevel);
    }
}
