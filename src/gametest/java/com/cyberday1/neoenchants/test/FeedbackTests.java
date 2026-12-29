package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.PlayerFixtures.hold;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.effect.Preservation;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.Items;

/** Read the actual private messages delivered to a client without NeoEnchants channels. */
final class FeedbackTests {
    private FeedbackTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("feedback_hidden", "empty", FeedbackTests::hidden);
        catalog.add("feedback_repair", "empty", FeedbackTests::repair);
    }

    private static List<String> overlays(ServerPlayer p) {
        var channel = (EmbeddedChannel) p.connection.getConnection().channel();
        channel.flushOutbound();
        List<String> result = new ArrayList<>();
        Object packet;
        while ((packet = channel.readOutbound()) != null) {
            if (packet instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                result.add(chat.content().getString());
            }
        }
        return result;
    }

    private static void hidden(GameTestHelper h) {
        var list = h.getLevel().getServer().getPlayerList();
        ServerPlayer p = PlayerFixtures.survivalPlayer(h);
        try {
            var info = p.clientInformation();
            p.updateOptions(new ClientInformation(info.language(), info.viewDistance(), ChatVisiblity.HIDDEN,
                info.chatColors(), info.modelCustomisation(), info.mainHand(), info.textFilteringEnabled(), info.allowsListing()
                //? if >=1.21.11 {
                /*, info.particleStatus()
                *///?}
            ));
            var item = CountingAxe.stack();
            item.set(DataComponents.CUSTOM_NAME, Component.literal("Bonus"));
            hold(p, item);
            ShapeSetting.set(p, StoneShape.NARROW);
            overlays(p);
            ShapeSetting.tick(p);
            var first = overlays(p);
            h.assertTrue(first.size() == 1 && first.getFirst().contains("Narrow tunnel")
                && first.getFirst().contains("Sneak"), "dynamic rank or saved shape missed: " + first);
            CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants shape stairs_up");
            h.assertTrue(overlays(p).stream().anyMatch(s -> s.contains("Stairs up")), "no private confirmation");
            CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants help");
            h.assertTrue(overlays(p).stream().anyMatch(s -> s.contains("precision")), "no private help");
            for (int i = 0; i < 8; i++) { ShapeSetting.scroll(p, true); }
            for (int i = 0; i < 4; i++) { ShapeSetting.tick(p); }
            var spoken = overlays(p);
            h.assertTrue(spoken.equals(List.of(ShapeSetting.description(p).getString())), "scroll burst " + spoken);
            p = list.respawn(p, false, Entity.RemovalReason.KILLED);
            p = PlayerFixtures.rejoinPlayer(h, p);
            hold(p, item.copy());
            overlays(p);
            ShapeSetting.tick(p);
            h.assertTrue(overlays(p).isEmpty(), "first-use hint repeated after death and relog");
        } finally {
            PlayerFixtures.removePlayer(p);
        }
        h.succeed();
    }

    private static void repair(GameTestHelper h) {
        withPlayer(h, p -> {
            var item = tool(h, Items.IRON_AXE, ModEnchantments.PRESERVATION, 1);
            item.setDamageValue(item.getMaxDamage() - 1);
            item.set(DataComponents.CUSTOM_NAME, Component.literal("Almost broken ".repeat(25)));
            hold(p, item);
            overlays(p);
            for (int i = 0; i < 16; i++) {
                h.assertTrue(Preservation.warnIfBlocked(p, item), "cooldown permitted a worn axe");
            }
            var warnings = overlays(p);
            h.assertTrue(warnings.size() == 1 && warnings.getFirst().startsWith("Repair this item"), "repair spam " + warnings);
            p.tickCount += 20;
            h.assertTrue(Preservation.warnIfBlocked(p, item) && overlays(p).size() == 1, "missing later warning");
        });
    }
}
