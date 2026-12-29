package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.preview.ShapePayloads;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Server-owned preferences and wheel requests. Precision never overwrites a saved tunnel. */
public final class ShapeSetting {
    private static final int PRECISION = 1;
    private static final int ANNOUNCE_AFTER = 4;

    /** Transient state belongs to one player instance, not a game-wide map keyed by entity ID. */
    static final class Input {
        int windowStart;
        int requests;
        int reply;
        int announce;
        int lastRepairWarning = -20;
    }

    private ShapeSetting() {}

    public static StoneShape get(ServerPlayer player) {
        return StoneShape.byId(LoaderHooks.loadShape(player));
    }

    public static boolean precision(ServerPlayer player) {
        return (LoaderHooks.preferences(player) & PRECISION) != 0;
    }

    public static void precision(ServerPlayer player, boolean enabled) {
        if (enabled) { AreaQueue.cancel(player); }
        LoaderHooks.preference(player, PRECISION, enabled);
        LoaderHooks.input(player).announce = 0;
        sync(player);
    }

    public static void set(ServerPlayer player, StoneShape shape) {
        if (shape.id.equals(LoaderHooks.loadShape(player))) { return; }
        LoaderHooks.input(player).announce = 0;
        LoaderHooks.saveShape(player, shape.id);
        sync(player);
    }

    public static MutableComponent description(ServerPlayer player) {
        var message = get(player).message();
        if (precision(player)) {
            return message.append(Component.translatableWithFallback("neoenchants.shape.precision", " (precision on)"));
        }
        if (AreaQueue.pending(player)) {
            return message.append(Component.translatableWithFallback("neoenchants.shape.next",
                " next. Stop current work with /neoenchants cancel"));
        }
        return message;
    }

    public static void busy(ServerPlayer player, boolean active) {
        if (!connected(player)) { return; }
        LoaderHooks.send(player, new ShapePayloads.Busy(active));
        Mc.actionBar(player, active
            ? Component.translatableWithFallback("neoenchants.area.busy", "Working. Switch tools to stop.")
            : Component.translatableWithFallback("neoenchants.area.ready", "Area complete."));
    }

    public static void stopped(ServerPlayer player) {
        if (!connected(player)) { return; }
        LoaderHooks.send(player, new ShapePayloads.Busy(false));
        Mc.actionBar(player, Component.translatableWithFallback("neoenchants.area.stopped", "Area work stopped."));
    }

    private static boolean connected(ServerPlayer player) {
        return player.connection != null && player.connection.getConnection().isConnected();
    }

    public static void sync(ServerPlayer player) {
        reply(player, 0);
    }

    private static void reply(ServerPlayer player, int sequence) {
        if (!LoaderHooks.send(player, new ShapePayloads.State(sequence, get(player), precision(player)))) {
            LoaderHooks.send(player, new ShapePayloads.Sync(precision(player) ? StoneShape.OFF : get(player)));
        }
    }

    public static int veinLevel(Player player) {
        var held = player.getMainHandItem();
        if (!player.isAlive() || player.isSpectator() || !Tunnels.usesShapes(held)) { return 0; }
        return EnchantmentLimits.itemLevel(player.level(), ModEnchantments.VEIN_MINE, held);
    }

    public static boolean scroll(ServerPlayer player, boolean forward) {
        return step(player, forward, 0);
    }

    /** The original protocol has no identifier. A rejected step still needs a correction. */
    public static void legacyChange(ServerPlayer player, boolean forward) {
        if (!scroll(player, forward)) { LoaderHooks.input(player).reply = -1; }
    }

    public static void change(ServerPlayer player, ShapePayloads.Change request) {
        if (request.sequence() <= 0) { return; }
        if (!step(player, request.forward(), request.sequence())) {
            // Coalesce a burst of rejected requests into one authoritative reply per player tick.
            LoaderHooks.input(player).reply = request.sequence();
        }
    }

    private static boolean step(ServerPlayer player, boolean forward, int sequence) {
        int now = Mc.serverLevel(player).getServer().getTickCount();
        Input input = LoaderHooks.input(player);
        if (now - input.windowStart >= 20) {
            input.windowStart = now;
            input.requests = 0;
        }
        if (input.requests >= Tuning.SHAPE_CHANGES_PER_SECOND) { return false; }
        input.requests++;
        if (precision(player) || AreaQueue.pending(player) || veinLevel(player) <= 0) { return false; }
        LoaderHooks.saveShape(player, get(player).step(forward).id);
        input.reply = 0;
        reply(player, sequence);
        input.announce = ANNOUNCE_AFTER;
        return true;
    }

    public static void tick(ServerPlayer player) {
        if (!LoaderHooks.isRealPlayer(player)) { return; }
        Input input = LoaderHooks.input(player);
        if (input.reply != 0) {
            reply(player, Math.max(0, input.reply));
            input.reply = 0;
        }
        if (input.announce > 0) {
            if (--input.announce == 0 && !AreaQueue.pending(player)) {
                Mc.actionBar(player, description(player));
            }
        } else if (!precision(player) && !AreaQueue.pending(player)) {
            UsageHints.offer(player);
        }
    }
}
