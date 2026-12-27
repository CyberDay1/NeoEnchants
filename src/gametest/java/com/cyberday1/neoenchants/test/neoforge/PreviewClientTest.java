package com.cyberday1.neoenchants.test.neoforge;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.client.ShapeClient;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.preview.ShapePayloads;
import com.cyberday1.neoenchants.common.preview.ShapePreview;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.cyberday1.neoenchants.neoforge.NeoEnchantsNeoForgeClient;
import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandles;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
//? if >=1.21.11 {
/*import net.minecraft.gizmos.GizmoCollector;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.LineGizmo;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
*///?} else {
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
//?}

/**
 * Run previewClient against a disposable multiplayer server with NeoEnchants installed.
 * Use a GUI at least 420 by 240 logical pixels for the book rendering checks.
 * Once PreviewClient joins, use these server console commands to set up the test scene.
 * <pre>
 * fill 6 119 6 11 119 12 minecraft:stone
 * fill 6 120 6 11 123 12 minecraft:air
 * fill 8 120 11 9 121 11 minecraft:stone
 * gamemode survival PreviewClient
 * tp PreviewClient 8.5 120 8.5 0 0
 * </pre>
 */
@Mod(value = "neoenchants_test", dist = Dist.CLIENT)
public final class PreviewClientTest {
    private static final BlockPos TARGET = new BlockPos(8, 121, 11);
    private boolean started;
    private boolean rendered;
    private BookPreviewTest books;
    private int ticks;

    public PreviewClientTest() {
        if (!Boolean.getBoolean("neoenchants.test.preview")) { return; }
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick());
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post event) -> {
            if (books != null) { books.capture(); }
        });
        // Reuse a real frame so the camera, pose stack and render targets are all valid.
        //? if >=1.21.11 {
        /*NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, ExtractBlockOutlineRenderStateEvent.class,
            event -> frame(event.getHitResult().getBlockPos(), () -> NeoForge.EVENT_BUS.post(event)));
        *///?} else {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, RenderHighlightEvent.Block.class,
            event -> frame(event.getTarget().getBlockPos(), () -> NeoForge.EVENT_BUS.post(event)));
        //?}
    }

    private void frame(BlockPos target, Runnable highlight) {
        if (started || !TARGET.equals(target)) { return; }
        var player = Minecraft.getInstance().player;
        if (player == null || !player.level().getBlockState(TARGET.east()).is(Blocks.STONE)) { return; }
        started = true; // The controlled draws also pass through this listener.
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(Mc.enchantment(player.level(), ModEnchantments.VEIN_MINE).orElseThrow(), 1);
        ItemStack original = player.getMainHandItem();
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            ShapePreview.receive(new ShapePayloads.Sync(StoneShape.TUNNEL));
            require(player.connection.hasChannel(ShapePayloads.Scroll.TYPE), "test server lacks the scroll channel");
            withoutChannel(player, highlight, ShapePayloads.Scroll.TYPE);
            withoutChannel(player, highlight, ShapePayloads.Sync.TYPE);
            ShapePreview.reset();
            require(draws(highlight) == 0, "drew before initial shape confirmation");
            ShapePreview.receive(new ShapePayloads.Sync(StoneShape.TUNNEL));
            ShapePreview.receive(new ShapePayloads.Busy(true));
            require(draws(highlight) == 0, "drew while a previous job was queued");
            ShapePreview.receive(new ShapePayloads.Busy(false));
            Object first = visibleGeometry(highlight);
            require(visibleGeometry(highlight) == first, "identical geometry was rebuilt");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            require(draws(highlight) == 0, "stale preview with empty hand");
            ItemStack worn = pick.copy();
            worn.setDamageValue(worn.getMaxDamage() - 3); // Origin, one extra block and one durability left.
            player.setItemInHand(InteractionHand.MAIN_HAND, worn);
            Object limited = visibleGeometry(highlight);
            require(limited != first, "durability change failed to refresh cached geometry");
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            Object full = visibleGeometry(highlight);
            require(full != limited, "fresh tool did not restore the preview");
            ShapePreview.receive(new ShapePayloads.Sync(StoneShape.NARROW));
            require(visibleGeometry(highlight) != full, "shape change failed to refresh cached geometry");
            rendered = true;
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, original);
        }
    }

    /** Hide the optional channel for one synchronous event. Preserve the real connection on all exits. */
    private static void withoutChannel(LocalPlayer player, Runnable highlight, CustomPacketPayload.Type<?> missing) {
        var listener = player.connection;
        var connection = listener.getConnection();
        var setup = ChannelAttributes.getPayloadSetup(connection);
        require(setup != null, "expected a negotiated payload setup");
        var channels = new HashMap<>(setup.channels());
        var play = new HashMap<>(setup.getChannels(listener.protocol()));
        var id = missing.id();
        play.remove(id);
        channels.put(listener.protocol(), play);
        var common = ChannelAttributes.getOrCreateCommonChannels(connection, listener.protocol());
        var extra = ChannelAttributes.getOrCreateAdHocChannels(connection);
        boolean hadCommon = common.remove(id);
        boolean hadExtra = extra.remove(id);
        try {
            ChannelAttributes.setPayloadSetup(connection, new NetworkPayloadSetup(channels));
            require(!listener.hasChannel(missing), "failed to simulate a missing channel");
            require(draws(highlight) == 0, "outline drawn without " + missing.id());
        } finally {
            ChannelAttributes.setPayloadSetup(connection, setup);
            if (hadCommon) { common.add(id); }
            if (hadExtra) { extra.add(id); }
        }
    }

    /** Observe render output without exporting client internals in the release jar. */
    private static int draws(Runnable highlight) {
        //? if >=1.21.11 {
        /*int[] lines = {0};
        try (var scope = Gizmos.withCollector(gizmo -> {
            if (gizmo instanceof LineGizmo) { lines[0]++; }
            return GizmoCollector.IGNORED;
        })) {
            highlight.run();
        }
        return lines[0];
        *///?} else {
        int query = GL15.glGenQueries();
        try {
            GL15.glBeginQuery(GL30.GL_PRIMITIVES_GENERATED, query);
            try {
                highlight.run();
            } finally {
                GL15.glEndQuery(GL30.GL_PRIMITIVES_GENERATED);
            }
            return GL15.glGetQueryObjecti(query, GL15.GL_QUERY_RESULT);
        } finally {
            GL15.glDeleteQueries(query);
        }
        //?}
    }

    private static Object visibleGeometry(Runnable highlight) {
        require(draws(highlight) > 0, "no outline from " + NeoEnchantsNeoForgeClient.class.getSimpleName());
        Object geometry = cachedGeometry();
        require(geometry != null, "outline was drawn without caching its geometry");
        return geometry;
    }

    // Compare object identity so rebuilding equal geometry still fails the reuse check.
    private static Object cachedGeometry() {
        try {
            var cache = ShapeClient.class.getDeclaredField("previous");
            var lookup = MethodHandles.privateLookupIn(ShapeClient.class, MethodHandles.lookup());
            return lookup.unreflectVarHandle(cache).get();
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect the preview cache", failure);
        }
    }

    private void tick() {
        ticks++;
        require(ticks < 2400, rendered ? "timed out rendering books" : "timed out waiting for the stone wall highlight");
        if (!rendered) { return; }
        if (books == null) {
            books = new BookPreviewTest();
            books.open();
        }
        if (!books.complete()) { return; }
        rendered = false;
        var client = Minecraft.getInstance();
        require(ShapePreview.current() == StoneShape.NARROW && cachedGeometry() != null, "missing state before logout");
        //? if >=1.21.11 {
        /*client.disconnectFromWorld(net.minecraft.network.chat.Component.literal("Preview test complete"));
        *///?} else {
        client.level.disconnect();
        client.disconnect();
        //?}
        require(ShapePreview.current() == StoneShape.DEFAULT && cachedGeometry() == null, "state survived logout");
        LogUtils.getLogger().info("NEOENCHANTS_PREVIEW_PASS channel, rendering, cache, tool change, shape change, logout");
        client.stop();
    }

    private static void require(boolean ok, String reason) {
        if (!ok) { throw new AssertionError("NEOENCHANTS_PREVIEW_FAIL " + reason); }
    }
}
