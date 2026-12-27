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
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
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
            p = list.respawn(p, false, Entity.RemovalReason.KILLED);
            h.assertTrue(ShapeSetting.get(p) == StoneShape.STAIRS_DOWN, "after death " + ShapeSetting.get(p));
            // Leaving the End: a new player object that keeps everything. Other portals keep the same object.
            p = list.respawn(p, true, Entity.RemovalReason.CHANGED_DIMENSION);
            h.assertTrue(ShapeSetting.get(p) == StoneShape.STAIRS_DOWN, "after leaving the End " + ShapeSetting.get(p));
            ServerPlayer before = p;
            p = rejoinPlayer(h, p);
            h.assertTrue(p != before && ShapeSetting.get(p) == StoneShape.STAIRS_DOWN, "after relog " + ShapeSetting.get(p));
            try (var other = new Login(h)) {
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
            p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_PICKAXE));
            h.assertTrue(!scroll(p, 0, -1), "consumed scroll without Vein Mine");
            p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.DIAMOND_SHOVEL, ModEnchantments.VEIN_MINE, 1));
            h.assertTrue(!scroll(p, 0, -1), "consumed scroll with shovel");
            h.assertTrue(sent.equals(List.of(new ShapePayloads.Scroll(true), new ShapePayloads.Scroll(false),
                new ShapePayloads.Scroll(false), new ShapePayloads.Scroll(false))),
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
}
