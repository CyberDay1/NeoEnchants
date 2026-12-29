package com.cyberday1.neoenchants.test.neoforge;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.client.ShapeClient;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.preview.OutlineSetting;
import com.cyberday1.neoenchants.common.preview.ShapePayloads;
import com.cyberday1.neoenchants.common.preview.ShapePreview;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.cyberday1.neoenchants.neoforge.NeoEnchantsNeoForgeClient;
import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandles;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
//? if >=26.2 {
/*import net.minecraft.advancements.predicates.BlockPredicate;
*///?} else if >=1.21.11 {
/*import net.minecraft.advancements.criterion.BlockPredicate;
*///?} else {
import net.minecraft.advancements.critereon.BlockPredicate;
//?}
//? if >=1.21.11 {
/*import com.cyberday1.neoenchants.client.ShortGripClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoCollector;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.LineGizmo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
*///?} else {
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.neoforge.client.GlStateBackup;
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
 * For -Dneoenchants.test.profile=true, substitute "fill 7 120 11 9 122 40 minecraft:stone" for the wall.
 * For -Dneoenchants.test.bookPack=file/NeoBookTest, supply an unselected resource pack with a custom book model.
 */
@Mod(value = "neoenchants_test", dist = Dist.CLIENT)
public final class PreviewClientTest {
    private static final BlockPos TARGET = new BlockPos(8, 121, 11);
    private static final boolean PROFILE = Boolean.getBoolean("neoenchants.test.profile");
    private Profile profile;
    private boolean started;
    private boolean rendered;
    private CompletableFuture<Void> reload;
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
        /*if (PROFILE) NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, ExtractBlockOutlineRenderStateEvent.class,
            event -> { if (profile != null) profile.start = System.nanoTime(); });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, ExtractBlockOutlineRenderStateEvent.class,
            event -> frame(event.getHitResult().getBlockPos(), () -> NeoForge.EVENT_BUS.post(event)));
        *///?} else {
        if (PROFILE) NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, RenderHighlightEvent.Block.class,
            event -> { if (profile != null) profile.start = System.nanoTime(); });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, RenderHighlightEvent.Block.class,
            event -> frame(event.getTarget().getBlockPos(), () -> NeoForge.EVENT_BUS.post(event)));
        //?}
    }

    private void frame(BlockPos target, Runnable highlight) {
        if (!TARGET.equals(target)) { return; }
        if (profile != null) {
            if (profile.sample()) {
                profile = null;
                rendered = true;
            }
            return;
        }
        if (started) { return; }
        var player = Minecraft.getInstance().player;
        if (player == null || !player.level().getBlockState(TARGET.east()).is(Blocks.STONE)) { return; }
        if (PROFILE && !player.level().getBlockState(TARGET.south(29)).is(Blocks.STONE)) { return; }
        // Never manufacture the join handshake. Wait for the real packet and exercise the result first.
        if (!ShapePreview.ready()) { return; }
        require(ShapePreview.current() == StoneShape.DEFAULT, "unexpected initial shape on the fresh server");
        require(ShapePreview.supports(player.connection) && player.connection.hasChannel(ShapePayloads.Change.TYPE)
            && player.connection.hasChannel(ShapePayloads.State.TYPE), "missing negotiated shape channels");
        LogUtils.getLogger().info("NEOENCHANTS_INITIAL_SYNC ready={} shape={} negotiated={}",
            ShapePreview.ready(), ShapePreview.current(), ShapePreview.supports(player.connection));
        started = true; // The controlled draws also pass through this listener.
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(Mc.enchantment(player.level(), ModEnchantments.VEIN_MINE).orElseThrow(), 1);
        ItemStack original = player.getMainHandItem();
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            visibleGeometry(highlight);
            visibility(player, pick, highlight);
            withoutChannel(player, highlight, ShapePayloads.Scroll.TYPE);
            withoutChannel(player, highlight, ShapePayloads.Sync.TYPE);
            ShapePreview.reset();
            require(draws(highlight) == 0, "drew before initial shape confirmation");
            ShapePreview.receive(new ShapePayloads.Sync(StoneShape.TUNNEL));
            ShapePreview.receive(new ShapePayloads.Busy(true));
            require(draws(highlight) == 0, "drew while a previous job was queued");
            ShapePreview.receive(new ShapePayloads.Busy(false));
            ShapePreview.receive(new ShapePayloads.State(0, StoneShape.TUNNEL, true));
            require(draws(highlight) == 0, "drew in precision mode");
            ShapePreview.receive(new ShapePayloads.State(0, StoneShape.TUNNEL, false));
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
            //? if >=1.21.11 {
            /*shortGrip(player);
            *///?}
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, original);
        }
        if (PROFILE) { profile = new Profile(player); }
        else { rendered = true; }
    }

    private static void visibility(LocalPlayer player, ItemStack pick, Runnable highlight) {
        var client = Minecraft.getInstance();
        var game = client.gameMode;
        var mode = game.getPlayerMode();
        var previous = game.getPreviousPlayerMode();
        require(mode == GameType.SURVIVAL, "the scene needs Survival mode");
        //? if >=26.2 {
        /*client.gui.hud.toggle();
        *///?} else {
        client.options.hideGui = true;
        //?}
        try {
            require(draws(highlight) == 0, "HUD hidden but outline visible");
        } finally {
            //? if >=26.2 {
            /*client.gui.hud.toggle();
            *///?} else {
            client.options.hideGui = false;
            //?}
        }
        try {
            game.setLocalMode(GameType.ADVENTURE);
            require(draws(highlight) == 0, "Adventure without break permission");
            //? if >=1.21.11 {
            /*var stone = BlockPredicate.Builder.block().of(BuiltInRegistries.BLOCK, Blocks.STONE).build();
            var permission = new AdventureModePredicate(List.of(stone));
            *///?} else {
            var stone = BlockPredicate.Builder.block().of(Blocks.STONE).build();
            var permission = new AdventureModePredicate(List.of(stone), true);
            //?}
            var allowed = pick.copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, allowed);
            allowed.set(DataComponents.CAN_PLACE_ON, permission);
            require(draws(highlight) == 0, "placement permission allowed an excavation preview");
            allowed.remove(DataComponents.CAN_PLACE_ON);
            allowed.set(DataComponents.CAN_BREAK, permission);
            visibleGeometry(highlight);
            game.setLocalMode(GameType.SPECTATOR);
            require(draws(highlight) == 0, "spectator saw an excavation preview");
        } finally {
            game.setLocalMode(mode, previous);
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        }
        visibleGeometry(highlight);
        LogUtils.getLogger().info("NEOENCHANTS_VISIBILITY_PASS survival, hidden HUD, adventure permissions, spectator");
    }

    //? if >=1.21.11 {
    /*private static void shortGrip(LocalPlayer player) {
        var level = Minecraft.getInstance().level;
        // On 26.2+ EntityType.create also checks Peaceful on the client.
        var pig = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("pig"));
        var target = pig.create(level, EntitySpawnReason.COMMAND);
        require(target != null, "could not create a passive Short Grip target");
        var input = player.input.keyPresses;
        var hand = player.getMainHandItem();
        float head = player.getYHeadRot();
        float pitch = player.getXRot();
        var spear = new ItemStack(Items.IRON_SPEAR);
        // Use a disposable, client-only target for a single frame. Never replace a synced entity.
        target.setId(-10001);
        require(level.getEntity(target.getId()) == null, "fixture entity id is in use");
        try {
            player.setYHeadRot(0);
            player.setXRot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, spear);
            player.input.keyPresses = new Input(false, false, false, false, false, true, false);
            require(!ShortGripClient.active(player), "a plain spear received the Short Grip indicator");
            spear.enchant(Mc.enchantment(level, ModEnchantments.SHORT_GRIP).orElseThrow(), 1);
            require(ShortGripClient.active(player), "crouched jab has no indicator");
            var eye = player.getEyePosition();
            target.setPos(eye.add(0, -0.5, 2));
            level.addEntity(target);
            for (double distance : new double[]{1.2, 1.999, 2, 2.001, 3.5}) {
                target.setBoundingBox(new AABB(eye.x - 0.25, eye.y - 0.25, eye.z + distance,
                    eye.x + 0.25, eye.y + 0.25, eye.z + distance + 0.5));
                var observed = ShortGripClient.target(player);
                require(observed == (distance < 2 ? target : null), "wrong Short Grip indicator at " + distance);
            }
            player.input.keyPresses = Input.EMPTY;
            require(!ShortGripClient.active(player), "standing jab lost vanilla reach");
        } finally {
            level.removeEntity(target.getId(), Entity.RemovalReason.DISCARDED);
            player.input.keyPresses = input;
            player.setYHeadRot(head);
            player.setXRot(pitch);
            player.setItemInHand(InteractionHand.MAIN_HAND, hand);
        }
        LogUtils.getLogger().info("NEOENCHANTS_SHORT_GRIP_PASS close, under, at and over two blocks, standing");
    }
    *///?}

    /** Time one real outline event per frame, including planning and submission but excluding GPU completion. */
    private static final class Profile {
        private static final int WARMUP = 12;
        private final long[] samples = new long[64];
        private final LocalPlayer player;
        private final ItemStack original;
        private StoneShape shape = StoneShape.TUNNEL;
        private int frame = -WARMUP;
        private long start;

        Profile(LocalPlayer player) {
            this.player = player;
            this.original = player.getMainHandItem();
            var pick = new ItemStack(Items.DIAMOND_PICKAXE);
            pick.enchant(Mc.enchantment(player.level(), ModEnchantments.VEIN_MINE).orElseThrow(), 10);
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            ShapePreview.receive(new ShapePayloads.State(0, shape, false));
        }

        boolean sample() {
            long elapsed = System.nanoTime() - start;
            if (frame >= 0) { samples[frame] = elapsed; }
            if (++frame < samples.length) { return false; }
            var geometry = cachedGeometry();
            int cells = size(geometry, "plan") + 1;
            int edges = size(geometry, "lines");
            require(cells == (shape == StoneShape.TUNNEL ? 90 : 60), "incomplete " + shape + " fixture, got " + cells);
            require(edges == 12, "solid " + shape + " required " + edges + " lines");
            Arrays.sort(samples);
            LogUtils.getLogger().info(
                "NEOENCHANTS_OUTLINE_PROFILE shape={} cells={} edges={} contrast={} frames={} median_ns={} p95_ns={}",
                shape, cells, edges, OutlineSetting.highContrast(), samples.length, samples[32], samples[60]);
            if (shape == StoneShape.NARROW) {
                player.setItemInHand(InteractionHand.MAIN_HAND, original);
                return true;
            }
            shape = StoneShape.NARROW;
            ShapePreview.receive(new ShapePayloads.State(0, shape, false));
            frame = -WARMUP;
            return false;
        }

        private static int size(Object geometry, String field) {
            try {
                var type = geometry.getClass();
                var lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());
                return ((List<?>) lookup.findVarHandle(type, field, List.class).get(geometry)).size();
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Cannot inspect geometry", failure);
            }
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
        int[] layers = {0, 0};
        try (var scope = Gizmos.withCollector(gizmo -> {
            if (gizmo instanceof LineGizmo line) {
                lines[0]++;
                if (line.width() == 5) {
                    require(layers[1] == 0 && (line.color() >>> 24) == 255, "late or translucent contrast border");
                    layers[0]++;
                } else if (line.width() == 3) {
                    require((line.color() >>> 24) == 255, "translucent contrast core");
                    layers[1]++;
                }
            }
            return GizmoCollector.IGNORED;
        })) {
            highlight.run();
        }
        if (OutlineSetting.highContrast()) {
            require(layers[0] == layers[1] && 3 * layers[0] == lines[0], "missing contrast layer");
        }
        return lines[0];
        *///?} else {
        var before = new GlStateBackup();
        var after = new GlStateBackup();
        RenderSystem.backupGlState(before);
        var shader = RenderSystem.getShader();
        float width = RenderSystem.getShaderLineWidth();
        int query = GL15.glGenQueries();
        try {
            RenderSystem.lineWidth(4);
            GL15.glBeginQuery(GL30.GL_PRIMITIVES_GENERATED, query);
            try {
                highlight.run();
            } finally {
                GL15.glEndQuery(GL30.GL_PRIMITIVES_GENERATED);
            }
            RenderSystem.backupGlState(after);
            require(shader == RenderSystem.getShader() && RenderSystem.getShaderLineWidth() == 4
                && before.blendEnabled == after.blendEnabled && before.blendSrcRgb == after.blendSrcRgb
                && before.blendDestRgb == after.blendDestRgb && before.blendSrcAlpha == after.blendSrcAlpha
                && before.blendDestAlpha == after.blendDestAlpha && before.depthEnabled == after.depthEnabled
                && before.depthMask == after.depthMask && before.cullEnabled == after.cullEnabled,
                "outline leaked render state");
            return GL15.glGetQueryObjecti(query, GL15.GL_QUERY_RESULT);
        } finally {
            GL15.glDeleteQueries(query);
            RenderSystem.lineWidth(width);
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
        require(ticks < 2400, rendered ? "timed out rendering books" : profile != null ? "timed out profiling"
            : "timed out waiting for the stone wall and initial sync, ready=" + ShapePreview.ready());
        if (!rendered) { return; }
        if (books == null) {
            if (BookPreviewTest.loading()) { return; }
            if (reload == null) { reload = BookPreviewTest.checkPack(); }
            if (!reload.isDone()) { return; }
            reload.join();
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
