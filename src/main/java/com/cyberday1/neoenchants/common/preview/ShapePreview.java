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
    private static boolean precision;
    private static int legacyPending;
    private static long lastLegacyStep;
    private static int serial;
    private static int awaiting;

    private ShapePreview() {}

    /** Last server selection received on this client. */
    public static StoneShape current() {
        return preview;
    }

    public static void reset() {
        preview = StoneShape.DEFAULT;
        confirmed = false;
        busy = false;
        precision = false;
        legacyPending = 0;
        lastLegacyStep = 0;
        serial = 0;
        awaiting = 0;
    }

    public static void receive(ShapePayloads.Busy packet) {
        busy = packet.active();
    }

    public static void receive(ShapePayloads.Sync packet) {
        preview = packet.shape();
        confirmed = true;
        if (legacyPending > 0) { legacyPending--; }
    }

    public static void receive(ShapePayloads.State packet) {
        if (packet.sequence() != 0) {
            // Only the most recent response can make the preview trustworthy again.
            if (packet.sequence() != awaiting) { return; }
            awaiting = 0;
        }
        preview = packet.shape();
        precision = packet.precision();
        confirmed = true;
    }

    /** A timeout cannot confirm a cut. Wait for the ordered server reply or a fresh connection. */
    public static boolean ready() {
        return confirmed && !busy && !precision && legacyPending == 0 && awaiting == 0;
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
        if (request == null || busy || precision || !confirmed || !supports(connection) || ShapeSetting.veinLevel(player) <= 0) { return; }
        if (connection.hasChannel(ShapePayloads.Change.TYPE) && connection.hasChannel(ShapePayloads.State.TYPE)) {
            serial = serial == Integer.MAX_VALUE ? 1 : serial + 1;
            awaiting = serial;
            connection.send(new ShapePayloads.Change(serial, request.forward()));
        } else {
            // A 1.0.0 server silently drops throttled steps. Start a new burst after a pause,
            // but never show a timed-out outline without a fresh authoritative reply.
            long now = System.nanoTime();
            if (now - lastLegacyStep > 2_000_000_000L) { legacyPending = 0; }
            lastLegacyStep = now;
            legacyPending++;
            connection.send(request);
        }
        event.setCanceled(true);
    }
}
