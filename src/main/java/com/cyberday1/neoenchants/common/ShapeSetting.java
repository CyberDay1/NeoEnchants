package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.preview.ShapePayloads;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The per-player stone shape, saved with the player by the loader. The server decides; clients only ask for a step. */
public final class ShapeSetting {
    /** {window start tick, requests in it}. */
    private static final Map<ServerPlayer, int[]> RATE = new WeakHashMap<>();

    private ShapeSetting() {}

    public static StoneShape get(ServerPlayer player) {
        return StoneShape.byId(LoaderHooks.loadShape(player));
    }

    public static void set(ServerPlayer player, StoneShape shape) {
        if (shape.id.equals(LoaderHooks.loadShape(player))) { return; }
        LoaderHooks.saveShape(player, shape.id);
        sync(player);
    }

    /** An explicit choice or a previous tip leaves a saved shape, including the default. */
    public static void offerTip(ServerPlayer player) {
        if (!player.getMainHandItem().isEnchanted() || !LoaderHooks.loadShape(player).isEmpty() || veinLevel(player) <= 0) { return; }
        LoaderHooks.saveShape(player, StoneShape.DEFAULT.id);
        player.sendSystemMessage(Component.translatableWithFallback("neoenchants.shape.tip",
            "Vein Mine digs a 3x3 tunnel in stone. Sneak to break one block or use /neoenchants shape off."));
    }

    public static void busy(ServerPlayer player, boolean active) {
        if (player.connection == null || !player.connection.getConnection().isConnected()) { return; }
        LoaderHooks.send(player, new ShapePayloads.Busy(active));
        if (active) {
            Mc.actionBar(player, Component.translatableWithFallback("neoenchants.area.busy",
                "Area work in progress. Keep holding your tool."));
        } else {
            Mc.actionBar(player, Component.translatableWithFallback("neoenchants.area.ready",
                "Ready for another area."));
        }
    }

    public static void sync(ServerPlayer player) {
        LoaderHooks.send(player, new ShapePayloads.Sync(get(player)));
    }

    public static int veinLevel(Player player) {
        var held = player.getMainHandItem();
        if (!player.isAlive() || player.isSpectator() || !Tunnels.usesShapes(held)) { return 0; }
        return EnchantmentLimits.itemLevel(player.level(), ModEnchantments.VEIN_MINE, held);
    }

    /** Client scroll request. Ignored without a Vein Mine pickaxe in hand or over the rate limit. */
    public static boolean scroll(ServerPlayer player, boolean forward) {
        int now = Mc.serverLevel(player).getServer().getTickCount();
        int[] rate = RATE.computeIfAbsent(player, p -> new int[] {now, 0});
        if (now - rate[0] >= 20) {
            rate[0] = now;
            rate[1] = 0;
        }
        if (rate[1] >= Tuning.SHAPE_CHANGES_PER_SECOND) { return false; }
        rate[1]++;
        if (veinLevel(player) <= 0) { return false; }
        StoneShape shape = get(player).step(forward);
        set(player, shape);
        Mc.actionBar(player, shape.message());
        return true;
    }
}
