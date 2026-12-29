package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.Enchantments;

/** Short action-bar hints work even on unmodded clients with chat hidden. Bits persist through death. */
final class UsageHints {
    private static final int PICK = 2;
    private static final int SHOVEL = 4;
    private static final int AXE = 8;
    private static final int HOE = 16;
    private static final int RECALL = 32;
    private static final int FLOCK = 64;

    private UsageHints() {}

    static void offer(ServerPlayer player) {
        var item = player.getMainHandItem();
        if (item.isEmpty() || !player.isAlive() || player.isSpectator() || player.connection == null
            || !player.connection.getConnection().isConnected()) { return; }
        int seen = LoaderHooks.preferences(player);
        int tool = Tunnels.usesShapes(item) ? PICK : SHOVEL;
        var level = player.level();
        if ((seen & tool) == 0 && EnchantmentLimits.itemLevel(level, ModEnchantments.VEIN_MINE, item) > 0) {
            if (tool == PICK) {
                var shape = ShapeSetting.get(player);
                Mc.actionBar(player, shape.message().append(Component.translatableWithFallback("neoenchants.hint.pick",
                    ". Sneak for one block. /neoenchants help")));
                LoaderHooks.preference(player, PICK, true);
            } else {
                show(player, SHOVEL, "shovel", "Soil chains. Sneak for one block.");
            }
            return;
        }
        // Less frequent checks for the remaining hints, including item-provided bonuses.
        if (player.tickCount % 10 != 0) { return; }
        if ((seen & AXE) == 0 && EnchantmentLimits.itemLevel(level, ModEnchantments.LUMBERJACK, item) > 0) {
            show(player, AXE, "axe", "Tree felling. Sneak for one log.");
        } else if ((seen & HOE) == 0 && (EnchantmentLimits.itemLevel(level, ModEnchantments.HARVESTER, item) > 0
                || EnchantmentLimits.itemLevel(level, ModEnchantments.CULTIVATOR, item) > 0)) {
            show(player, HOE, "hoe", "Single crop or soil? /neoenchants precision on");
        } else if ((seen & RECALL) == 0 && EnchantmentLimits.itemLevel(level, ModEnchantments.RECALL, item) > 0
                && EnchantmentLimits.itemLevel(level, Enchantments.LOYALTY, item) == 0) {
            show(player, RECALL, "recall", "Recall needs Loyalty on this trident.");
        } else if ((seen & FLOCK) == 0 && EnchantmentLimits.itemLevel(level, ModEnchantments.FLOCK, item) > 0) {
            show(player, FLOCK, "flock", "Sneak to shear just one sheep.");
        }
    }

    private static void show(ServerPlayer player, int flag, String key, String fallback) {
        Mc.actionBar(player, Component.translatableWithFallback("neoenchants.hint." + key, fallback));
        LoaderHooks.preference(player, flag, true);
    }
}
