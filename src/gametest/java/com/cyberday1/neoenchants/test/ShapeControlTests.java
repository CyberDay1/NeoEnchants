package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.rejoinPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withChannel;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.Tuning;
import com.cyberday1.neoenchants.common.preview.ShapePayloads;
import com.cyberday1.neoenchants.common.preview.ShapePreview;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.cyberday1.neoenchants.test.PlayerFixtures.Login;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** Shape networking, scroll input, persistence and commands. */
final class ShapeControlTests {
    private ShapeControlTests() {}

    static void persistence(GameTestHelper h) {
        PlayerList list = h.getLevel().getServer().getPlayerList();
        ServerPlayer p = survivalPlayer(h);
        try {
            h.assertTrue(ShapeSetting.get(p) == StoneShape.TUNNEL, "fresh player has " + ShapeSetting.get(p));
            ShapeSetting.set(p, StoneShape.STAIRS_DOWN);
            h.assertTrue(!ShapeSetting.precision(p), "precision active by default");
            ShapeSetting.precision(p, true);
            p = list.respawn(p, false, Entity.RemovalReason.KILLED);
            h.assertTrue(ShapeSetting.get(p) == StoneShape.STAIRS_DOWN, "after death " + ShapeSetting.get(p));
            // Leaving the End: a new player object that keeps everything. Other portals keep the same object.
            p = list.respawn(p, true, Entity.RemovalReason.CHANGED_DIMENSION);
            h.assertTrue(ShapeSetting.get(p) == StoneShape.STAIRS_DOWN, "after leaving the End " + ShapeSetting.get(p));
            ServerPlayer before = p;
            p = rejoinPlayer(h, p);
            h.assertTrue(p != before && ShapeSetting.get(p) == StoneShape.STAIRS_DOWN, "after relog " + ShapeSetting.get(p));
            h.assertTrue(ShapeSetting.precision(p), "precision lost through respawn or relog");
            ShapeSetting.precision(p, false);
            h.assertTrue(ShapeSetting.get(p) == StoneShape.STAIRS_DOWN, "precision lost shape");
            try (var other = new Login(h)) {
                h.assertTrue(!ShapeSetting.precision(other.player), "precision leaked to other player");
                StoneShape fresh = ShapeSetting.get(other.player);
                h.assertTrue(fresh == StoneShape.TUNNEL, "shape leaked to another player: " + fresh);
            }
        } finally {
            removePlayer(p);
        }
        h.succeed();
    }

    /** Works at permission level 0. An unknown name changes nothing. */
    static void command(GameTestHelper h) {
        withPlayer(h, p -> {
            for (StoneShape s : List.of(StoneShape.NARROW, StoneShape.STAIRS_UP, StoneShape.STAIRS_DOWN, StoneShape.OFF, StoneShape.TUNNEL)) {
                String out = CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants shape " + s.id);
                h.assertTrue(ShapeSetting.get(p) == s && out.contains("Stone shape: "), s + " not set: " + out);
            }
            CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants shape off");
            CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants shape sphere");
            h.assertTrue(ShapeSetting.get(p) == StoneShape.OFF, "unknown name changed the shape");
            String shown = CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants shape");
            h.assertTrue(shown.contains("Off"), "query said: " + shown);
            for (String arg : List.of("on", "off")) {
                String result = CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants precision " + arg);
                h.assertTrue(ShapeSetting.precision(p) == arg.equals("on") && result.contains("Precision " + arg),
                    "precision command " + result);
            }
            String cancel = CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants cancel");
            h.assertTrue(cancel.contains("No area work"), "missing cancel feedback " + cancel);
        });
    }

    /** The real MouseScrollingEvent is client-only. Its cancellation contract is shared. */
    private static final class ScrollInput extends Event implements ICancellableEvent {}

    private static boolean scroll(ServerPlayer player, double dx, double dy) {
        ScrollInput event = new ScrollInput();
        ShapePreview.handleScroll(player, player.connection, dx, dy, event);
        return event.isCanceled();
    }

    static void scrollChannel(GameTestHelper h) {
        withPlayer(h, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 1));
            p.setShiftKeyDown(true);
            h.assertTrue(!scroll(p, 0, -1), "canceled without a negotiated channel");
            List<ShapePayloads.Scroll> sent = new ArrayList<>();
            ShapePreview.reset();
            ShapePreview.receive(new ShapePayloads.Sync(StoneShape.TUNNEL));
            withChannel(p, ShapePayloads.Scroll.class, sent::add,
                () -> h.assertTrue(!scroll(p, 0, -1), "claimed input without sync"), ShapePayloads.Scroll.TYPE);
            withChannel(p, ShapePayloads.Scroll.class, sent::add, () -> {
                ShapePreview.reset();
                h.assertTrue(!ShapePreview.ready() && !scroll(p, 0, -1), "used a shape before the initial sync");
                ShapePreview.receive(new ShapePayloads.Sync(StoneShape.TUNNEL));
                ScrollInput event = new ScrollInput();
                ShapePreview.handleScroll(null, p.connection, 0, -1, event);
                ShapePreview.handleScroll(p, null, 0, -1, event);
                h.assertTrue(!event.isCanceled(), "canceled while disconnected");
                event.setCanceled(true);
                ShapePreview.handleScroll(p, p.connection, 0, -1, event);
                h.assertTrue(sent.isEmpty(), "sent after the event was claimed");
                h.assertTrue(scroll(p, 0, -1), "left hotbar active after sending");
                h.assertTrue(sent.equals(List.of(new ShapePayloads.Scroll(true))), "expected one forward request, got " + sent);
                h.assertTrue(!ShapePreview.ready(), "old shape visible while awaiting server response");
                ShapePreview.receive(new ShapePayloads.Sync(StoneShape.NARROW));
                h.assertTrue(ShapePreview.ready(), "confirmed preview hidden");
            }, ShapePayloads.Scroll.TYPE, ShapePayloads.Sync.TYPE);
            h.assertTrue(!scroll(p, 0, 1), "used a previous connection's channel");
            ShapePreview.reset();
        });
    }

    static void scrollInput(GameTestHelper h) {
        List<ShapePayloads.Scroll> sent = new ArrayList<>();
        withPlayer(h, p -> withChannel(p, ShapePayloads.Scroll.class, sent::add, () -> {
            ShapePreview.reset();
            ShapePreview.receive(new ShapePayloads.Sync(StoneShape.TUNNEL));
            p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 1));
            h.assertTrue(!scroll(p, 0, 1), "stole normal hotbar input");
            p.setShiftKeyDown(true);
            h.assertTrue(!scroll(p, 0, 0) && !scroll(p, 0, Double.NaN), "consumed invalid delta");
            h.assertTrue(scroll(p, 1, 0), "ignored horizontal input");
            h.assertTrue(scroll(p, -1, 0), "ignored reverse horizontal input");
            h.assertTrue(scroll(p, 0, 1), "ignored vertical input");
            h.assertTrue(scroll(p, 1, 1), "horizontal input overrode vertical input");
            h.assertTrue(scroll(p, 1, 0.01), "ignored dominant horizontal movement");
            p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_PICKAXE));
            h.assertTrue(!scroll(p, 0, -1), "consumed scroll without Vein Mine");
            p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_SHOVEL, ModEnchantments.VEIN_MINE, 1));
            h.assertTrue(!scroll(p, 0, -1), "consumed scroll with shovel");
            h.assertTrue(sent.equals(List.of(new ShapePayloads.Scroll(true), new ShapePayloads.Scroll(false),
                new ShapePayloads.Scroll(false), new ShapePayloads.Scroll(false), new ShapePayloads.Scroll(true))),
                "incorrect direction or duplicate request " + sent);
            for (int i = 0; i < sent.size(); i++) {
                h.assertTrue(!ShapePreview.ready(), "showed a partial response to rapid scrolling");
                ShapePreview.receive(new ShapePayloads.Sync(StoneShape.NARROW));
            }
            h.assertTrue(ShapePreview.ready(), "rapid scroll left preview suspended");
            ShapePreview.reset();
        }, ShapePayloads.Scroll.TYPE, ShapePayloads.Sync.TYPE));
    }

    static void scrollAndPackets(GameTestHelper h) {
        withPlayer(h, p -> {
            StoneShape previous = ShapePreview.current();
            List<StoneShape> delivered = new ArrayList<>();
            ByteBuf buf = Unpooled.buffer();
            try {
                int id = 0;
                for (var shape : List.of(StoneShape.TUNNEL, StoneShape.NARROW, StoneShape.STAIRS_UP,
                                         StoneShape.STAIRS_DOWN, StoneShape.OFF)) {
                    ShapePayloads.Sync.CODEC.encode(buf, new ShapePayloads.Sync(shape));
                    h.assertTrue(ByteBufCodecs.VAR_INT.decode(buf) == id++, "wire id changed for " + shape);
                }
                List<Boolean> states = new ArrayList<>();
                ShapePreview.reset();
                ShapePreview.receive(new ShapePayloads.Sync(StoneShape.TUNNEL));
                withChannel(p, ShapePayloads.Busy.class, packet -> {
                    ShapePayloads.Busy.CODEC.encode(buf, packet);
                    ShapePreview.receive(ShapePayloads.Busy.CODEC.decode(buf));
                    states.add(ShapePreview.ready());
                }, () -> {
                    ShapeSetting.busy(p, true);
                    ShapeSetting.busy(p, false);
                });
                h.assertTrue(states.equals(List.of(false, true)), "queue preview states " + states);
                // Loop the server's actual payload back through the preview's receiver.
                withChannel(p, ShapePayloads.Sync.class, sync -> {
                    ShapePayloads.Sync.CODEC.encode(buf, sync);
                    ShapePreview.receive(ShapePayloads.Sync.CODEC.decode(buf));
                    delivered.add(ShapePreview.current());
                }, () -> {
                    ShapePreview.receive(new ShapePayloads.Sync(StoneShape.OFF));
                    ShapeSetting.sync(p);
                    h.assertTrue(delivered.equals(List.of(StoneShape.TUNNEL)), "initial sync " + delivered);
                    delivered.clear();

                    p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_PICKAXE));
                    h.assertTrue(!ShapeSetting.scroll(p, true) && ShapeSetting.get(p) == StoneShape.TUNNEL, "scrolled without Vein Mine");
                    p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_SHOVEL, ModEnchantments.VEIN_MINE, 1));
                    h.assertTrue(!ShapeSetting.scroll(p, true) && ShapeSetting.get(p) == StoneShape.TUNNEL, "scrolled with a shovel");
                    h.assertTrue(delivered.isEmpty(), "rejected scroll sent " + delivered);

                    p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 1));
                    for (StoneShape want : List.of(StoneShape.NARROW, StoneShape.STAIRS_UP, StoneShape.STAIRS_DOWN, StoneShape.OFF, StoneShape.TUNNEL)) {
                        h.assertTrue(ShapeSetting.scroll(p, true) && ShapeSetting.get(p) == want, "expected " + want + ", got " + ShapeSetting.get(p));
                        h.assertTrue(ShapePreview.current() == want, "preview expected " + want + ", got " + ShapePreview.current());
                    }
                    h.assertTrue(ShapeSetting.scroll(p, false) && ShapeSetting.get(p) == StoneShape.OFF, "backwards");
                    h.assertTrue(ShapePreview.current() == StoneShape.OFF && delivered.size() == 6, "backwards sync " + delivered);
                    ShapeSetting.set(p, StoneShape.OFF);
                    h.assertTrue(delivered.size() == 6, "unchanged choice sent a duplicate sync");
                    int ok = 0;
                    for (int i = 0; i < 200; i++) {
                        if (ShapeSetting.scroll(p, true)) {
                            ok++;
                        }
                    }
                    h.assertTrue(ok == Tuning.SHAPE_CHANGES_PER_SECOND - 8, "flood accepted " + ok); // 8 requests used above
                    h.assertTrue(delivered.size() == 6 + ok && ShapePreview.current() == ShapeSetting.get(p), "flood sync " + delivered);

                    ShapePreview.receive(new ShapePayloads.Sync(StoneShape.OFF));
                    ShapePreview.reset();
                    h.assertTrue(ShapePreview.current() == StoneShape.DEFAULT, "preview carried over from another connection");
                    ByteBufCodecs.VAR_INT.encode(buf, 99);
                    ShapePreview.receive(ShapePayloads.Sync.CODEC.decode(buf));
                    h.assertTrue(ShapePreview.current() == StoneShape.OFF, "unknown shape id drew the wrong preview");
                    ShapePayloads.Scroll.CODEC.encode(buf, new ShapePayloads.Scroll(true));
                    h.assertTrue(ShapePayloads.Scroll.CODEC.decode(buf).forward() && !buf.isReadable(), "scroll round trip");
                });
            } finally {
                ShapePreview.receive(new ShapePayloads.Sync(previous));
                buf.release();
            }
        });
    }

    /** An accepted north-face hit at 23 degrees can arrive while the server still sees the top at 22. */
    static void boundary(GameTestHelper h, boolean delayed) {
        withPlayer(h, player -> {
            var origin = new BlockPos(5, 4, 7);
            var pos = h.absolutePos(origin);
            BlockFixtures.fill(h, BlockFixtures.box(4, 3, 7, 6, 4, 8), Blocks.STONE);
            h.setBlock(origin.above().west(), Blocks.STONE);
            h.setBlock(origin.above().east(), Blocks.STONE);
            h.setBlock(new BlockPos(5, 3, 5), Blocks.STONE);
            PlayerFixtures.hold(player, tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 2));
            //? if >=1.21.11 {
            /*player.connection.markClientLoaded();
            *///?}
            player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 4, 5))));
            player.setYRot(0);
            player.setXRot(22);
            player.setOnGround(true);
            ShapeSetting.set(player, StoneShape.TUNNEL);
            h.assertTrue(com.cyberday1.neoenchants.common.Tunnels.face(player, pos) == Direction.UP, "edge setup");
            // 26.3 passes the absolute start tick to vanilla delayed progress. Give a new
            // login a normal second of game-mode ticks before mining, as on a live connection.
            for (int i = 0; i < 20; i++) { player.gameMode.tick(); }
            player.gameMode.handleBlockBreakAction(pos, Action.START_DESTROY_BLOCK, Direction.NORTH, 512, 1);
            if (!delayed) {
                for (int i = 0; i < 6; i++) { player.gameMode.tick(); }
            }
            player.gameMode.handleBlockBreakAction(pos, Action.STOP_DESTROY_BLOCK, Direction.NORTH, 512, 2);
            h.assertTrue(h.getBlockState(origin).isAir() != delayed, "wrong completion phase");
            if (delayed) {
                // Step around the side and look down. The accepted face must stay north.
                player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 4, 9))));
                player.setXRot(89);
            }
            for (int i = 0; i < 32 && !h.getBlockState(origin).isAir(); i++) { player.gameMode.tick(); }
            h.assertTrue(h.getBlockState(origin).isAir(), "vanilla never finished the original break");
            h.assertTrue(h.getBlockState(origin.above().west()).isAir()
                && h.getBlockState(origin.below()).is(Blocks.STONE), "wall became a shaft");
        });
    }

    static void stale(GameTestHelper h) {
        withPlayer(h, player -> {
            var at = new BlockPos(5, 4, 7);
            var pos = h.absolutePos(at);
            //? if >=1.21.11 {
            /*player.connection.markClientLoaded();
            *///?}
            player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 4, 5))));
            player.setOnGround(true);
            for (int i = 0; i < 20; i++) { player.gameMode.tick(); }
            for (boolean replace : List.of(true, false)) {
                h.setBlock(at, Blocks.STONE);
                h.setBlock(at.above(), Blocks.STONE);
                var pick = tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 2);
                PlayerFixtures.hold(player, pick);
                player.gameMode.handleBlockBreakAction(pos, Action.START_DESTROY_BLOCK, Direction.NORTH, 512, 1);
                player.gameMode.handleBlockBreakAction(pos, Action.STOP_DESTROY_BLOCK, Direction.NORTH, 512, 2);
                h.assertTrue(h.getBlockState(at).is(Blocks.STONE), "expected a delayed cut");
                if (replace) { h.setBlock(at, Blocks.ANDESITE); }
                else { PlayerFixtures.hold(player, pick.copy()); }
                for (int i = 0; i < 20; i++) { player.gameMode.tick(); }
                h.assertTrue(h.getBlockState(at).is(replace ? Blocks.ANDESITE : Blocks.STONE)
                    && h.getBlockState(at.above()).is(Blocks.STONE) && player.getMainHandItem().getDamageValue() == 0,
                    "replayed an obsolete break after " + (replace ? "block replacement" : "tool change"));
            }
        });
    }

    static void throttled(GameTestHelper h) {
        withPlayer(h, p -> {
            var replies = new ArrayList<ShapePayloads.State>();
            PlayerFixtures.hold(p, tool(h, Items.IRON_PICKAXE, ModEnchantments.VEIN_MINE, 1));
            withChannel(p, ShapePayloads.State.class, replies::add, () -> {
                for (int i = 1; i <= 25; i++) { ShapeSetting.change(p, new ShapePayloads.Change(i, true)); }
                h.assertTrue(replies.size() == 20 && replies.getLast().sequence() == 20, "bad rate limit " + replies.size());
                ShapeSetting.tick(p);
                h.assertTrue(replies.size() == 21 && replies.getLast().sequence() == 25
                    && replies.getLast().shape() == ShapeSetting.get(p), "no correction for the last throttled request");
                ShapeSetting.tick(p);
                h.assertTrue(replies.size() == 21, "repeated correction");
            });
        });
    }

    static void correlated(GameTestHelper h) {
        withPlayer(h, p -> {
            var sent = new ArrayList<ShapePayloads.Change>();
            ShapePreview.reset();
            ShapePreview.receive(new ShapePayloads.State(0, StoneShape.NARROW, false));
            p.setShiftKeyDown(true);
            PlayerFixtures.hold(p, tool(h, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINE, 1));
            ByteBuf buf = Unpooled.buffer();
            try {
                withChannel(p, ShapePayloads.Change.class, change -> {
                    ShapePayloads.Change.CODEC.encode(buf, change);
                    sent.add(ShapePayloads.Change.CODEC.decode(buf));
                }, () -> {
                    h.assertTrue(scroll(p, 0, 1) && scroll(p, 0, -1) && !ShapePreview.ready(), "rapid steps");
                    ShapePreview.receive(new ShapePayloads.State(0, StoneShape.TUNNEL, false));
                    ShapePreview.receive(new ShapePayloads.State(sent.getFirst().sequence(), StoneShape.TUNNEL, false));
                    h.assertTrue(!ShapePreview.ready(), "unrelated update cleared the newest step");
                }, ShapePayloads.Scroll.TYPE, ShapePayloads.Sync.TYPE, ShapePayloads.Change.TYPE, ShapePayloads.State.TYPE);
                withChannel(p, ShapePayloads.State.class, state -> {
                    ShapePayloads.State.CODEC.encode(buf, state);
                    ShapePreview.receive(ShapePayloads.State.CODEC.decode(buf));
                }, () -> {
                    PlayerFixtures.hold(p, new net.minecraft.world.item.ItemStack(Items.STICK));
                    ShapeSetting.change(p, sent.getLast());
                    ShapeSetting.tick(p);
                    h.assertTrue(ShapePreview.ready() && ShapePreview.current() == ShapeSetting.get(p), "rejection not acknowledged");
                    ShapePreview.receive(new ShapePayloads.State(sent.getFirst().sequence(), StoneShape.OFF, false));
                    h.assertTrue(ShapePreview.current() == ShapeSetting.get(p), "late reply restored a stale shape");
                    ShapeSetting.precision(p, true);
                    h.assertTrue(!ShapePreview.ready(), "preview visible in precision mode");
                    ShapeSetting.precision(p, false);
                    h.assertTrue(ShapePreview.ready() && !buf.isReadable(), "precision off or codec failure");
                });
            } finally {
                ShapePreview.reset();
                buf.release();
            }
        });
    }
}
