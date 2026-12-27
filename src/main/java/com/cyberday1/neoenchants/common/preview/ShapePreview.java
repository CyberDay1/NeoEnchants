package com.cyberday1.neoenchants.common.preview;

import com.cyberday1.neoenchants.common.ShapeSetting;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import org.jetbrains.annotations.Nullable;

/** The current connection's display state. The server owns the persisted choice. */
public final class ShapePreview {
    // Payload handlers, input and preview extraction all run on the client game thread.
    private static StoneShape preview = StoneShape.DEFAULT;
    private static boolean confirmed;
    private static boolean busy;
    private static int pending;
    private static long lastRequest;
    private static final long REPLY_TIMEOUT_NANOS = 2_000_000_000L;

    private ShapePreview() {}

    /** Last server selection received on this client. */
    public static StoneShape current() {
        return preview;
    }

    public static void reset() {
        preview = StoneShape.DEFAULT;
        confirmed = false;
        busy = false;
        pending = 0;
    }

    public static void receive(ShapePayloads.Busy packet) {
        busy = packet.active();
    }

    public static void receive(ShapePayloads.Sync packet) {
        preview = packet.shape();
        confirmed = true;
        if (pending > 0) { pending--; }
    }

    /** Protocol 1 sends no reply to rejected requests, including rate-limited wheel events. */
    private static void expireRequests() {
        if (pending > 0 && System.nanoTime() - lastRequest >= REPLY_TIMEOUT_NANOS) {
            pending = 0;
        }
    }

    public static boolean ready() {
        expireRequests();
        return confirmed && !busy && pending == 0;
    }

    public static boolean supports(@Nullable ICommonPacketListener connection) {
        return connection != null && connection.hasChannel(ShapePayloads.Scroll.TYPE)
            && connection.hasChannel(ShapePayloads.Sync.TYPE);
    }

    /** Only take over hotbar input after sending a shape request on a negotiated channel. */
    public static void handleScroll(@Nullable Player player, @Nullable ICommonPacketListener connection,
                                    double dx, double dy, ICancellableEvent event) {
        if (player == null || connection == null || !player.isShiftKeyDown() || event.isCanceled()) { return; }
        var request = ShapePayloads.scrollRequest(dx, dy);
        if (request == null || !confirmed || !supports(connection) || ShapeSetting.veinLevel(player) <= 0) { return; }
        expireRequests();
        pending++;
        lastRequest = System.nanoTime();
        connection.send(request);
        event.setCanceled(true);
    }
}
