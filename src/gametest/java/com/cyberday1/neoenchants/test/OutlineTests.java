package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.withChannel;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;

import com.cyberday1.neoenchants.common.ModCommand;
import com.cyberday1.neoenchants.common.preview.OutlineSetting;
import com.cyberday1.neoenchants.common.preview.ShapePayloads;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Local display commands and the client file behind them. */
final class OutlineTests {
    private OutlineTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("outline_command", "empty", OutlineTests::command);
        catalog.add("outline_client_dispatch", "empty", OutlineTests::clientDispatch);
        catalog.add("outline_suggestions", "empty", OutlineTests::suggestions);
        catalog.add("outline_config_file", "empty", OutlineTests::configFile);
    }

    /** The client dispatcher must leave the rest of the server command tree reachable. */
    private static void clientDispatch(GameTestHelper h) {
        withPlayer(h, p -> {
            var client = new CommandDispatcher<CommandSourceStack>();
            OutlineSetting.registerClientCommand(client);
            h.assertTrue(client.getRoot().getChild("neoenchants") != null, "missing client command");
            h.assertTrue(client.getRoot().getChildren().size() == 1, "unexpected client command alias");
            var before = preferences();
            for (String suffix : List.of("", " shape narrow", " apply all", " overlevel vein_mine 10", " remove all",
                    " outline sideways", " outline on invalid", " outline contrast on invalid", " covers sideways")) {
                try {
                    client.execute("neoenchants" + suffix, p.createCommandSourceStack());
                    h.fail("client intercepted /neoenchants" + suffix);
                } catch (CommandSyntaxException e) {
                    // NeoForge forwards only these two failures to the server dispatcher.
                    var errors = CommandSyntaxException.BUILT_IN_EXCEPTIONS;
                    h.assertTrue(e.getType() == errors.dispatcherUnknownArgument() || e.getType() == errors.dispatcherUnknownCommand(),
                        "client blocked fallback for " + suffix);
                }
                h.assertTrue(preferences().equals(before), "client changed a preference for " + suffix);
            }
        });
    }

    private static List<Boolean> preferences() {
        return List.of(OutlineSetting.on(), OutlineSetting.highContrast(), OutlineSetting.bookCovers());
    }

    /** Direct server commands must never change preferences, even with the preview channels available. */
    private static void command(GameTestHelper h) {
        withPlayer(h, p -> {
            var before = preferences();
            Runnable check = () -> {
                for (String branch : List.of("outline", "outline contrast", "covers")) {
                    for (String arg : List.of("", " on", " off")) {
                        String out = CommandTests.run(h, p.createCommandSourceStack(), 0, "neoenchants " + branch + arg);
                        h.assertTrue(out.contains("needs NeoEnchants installed on your client"), branch + arg + " said: " + out);
                        h.assertTrue(preferences().equals(before), "server changed a preference for " + branch + arg);
                    }
                }
            };
            check.run();
            withChannel(p, CustomPacketPayload.class, payload -> h.fail("server sent " + payload.type()), check,
                ShapePayloads.Scroll.TYPE, ShapePayloads.Sync.TYPE, ShapePayloads.Busy.TYPE);
        });
    }

    /** Keep completion identical on the local client and the server's help tree. */
    private static void suggestions(GameTestHelper h) {
        withPlayer(h, p -> {
            var client = new CommandDispatcher<CommandSourceStack>();
            var server = new CommandDispatcher<CommandSourceStack>();
            OutlineSetting.registerClientCommand(client);
            ModCommand.register(server);
            for (var dispatcher : List.of(client, server)) {
                for (String branch : List.of("outline", "outline contrast", "covers")) {
                    var parsed = dispatcher.parse("neoenchants " + branch + " ", p.createCommandSourceStack());
                    var choices = dispatcher.getCompletionSuggestions(parsed).join().getList().stream()
                        .map(s -> s.getText()).sorted().toList();
                    var expected = branch.equals("outline") ? List.of("contrast", "off", "on") : List.of("off", "on");
                    h.assertTrue(choices.equals(expected), branch + " suggestions: " + choices);
                }
            }
        });
    }

    /** Values, fallbacks, and save + reload through a real file. */
    static void configFile(GameTestHelper h) {
        for (String off : List.of("outline=false", "# note\r\n outline = OFF \r\n", "outline: no", "outline=true\noutline=false")) {
            h.assertTrue(!OutlineSetting.parse(off), "should be off: " + off);
        }
        for (String on : List.of("", "outline=true", "outline", "outline=", "outline=banana", "#outline=false", "other=false", "=\n{]\u0000")) {
            h.assertTrue(OutlineSetting.parse(on), "should be on: " + on);
        }
        withPlayer(h, p -> {
            Path dir = null;
            var client = new CommandDispatcher<CommandSourceStack>();
            OutlineSetting.registerClientCommand(client);
            var source = p.createCommandSourceStack();
            try {
                dir = Files.createTempDirectory("neoenchants");
                Path file = dir.resolve("config").resolve(OutlineSetting.FILE);
                OutlineSetting.load(file.getParent());
                h.assertTrue(OutlineSetting.on() && Files.readString(file).contains("\noutline=true\n"), "missing file: not created as on");
                String original = Files.readString(file);
                h.assertTrue(preferences().equals(List.of(true, false, true)) && original.contains("\nhighContrast=false\n")
                    && original.contains("\nbookCovers=true\n"), "unexpected default display settings");
                client.execute("neoenchants outline off", source);
                h.assertTrue(!OutlineSetting.on() && Files.readString(file).contains("\noutline=false\n"), "off not saved");
                OutlineSetting.load(file.getParent());
                h.assertTrue(!OutlineSetting.on(), "off lost on restart");
                client.execute("neoenchants outline", source);
                h.assertTrue(OutlineSetting.on(), "toggle did not turn it on");
                client.execute("neoenchants outline", source);
                h.assertTrue(!OutlineSetting.on(), "toggle did not turn it off");
                client.execute("neoenchants outline on", source);
                h.assertTrue(OutlineSetting.on() && original.equals(Files.readString(file)), "on not saved");
                String custom = "# local values\r\nhighContrast=yes\r\noutline : true\r\nextra=value\r\n";
                Files.writeString(file, custom);
                OutlineSetting.load(file.getParent());
                h.assertTrue(OutlineSetting.highContrast(), "ignored high contrast setting");
                client.execute("neoenchants outline off", source);
                h.assertTrue(custom.replace("true", "false").equals(Files.readString(file)), "overwrote client preferences");
                client.execute("neoenchants covers off", source);
                client.execute("neoenchants outline contrast off", source);
                String updated = custom.replace("true", "false").replace("yes", "false") + "bookCovers=false\r\n";
                h.assertTrue(Files.readString(file).equals(updated), "client command damaged an existing file");
                OutlineSetting.load(file.getParent());
                h.assertTrue(preferences().equals(List.of(false, false, false)), "lost preferences on restart");
                client.execute("neoenchants outline contrast", source);
                client.execute("neoenchants covers", source);
                h.assertTrue(preferences().equals(List.of(false, true, true)), "toggles changed the wrong preference");
                client.execute("neoenchants outline contrast on", source);
                client.execute("neoenchants covers on", source);
                OutlineSetting.load(file.getParent());
                h.assertTrue(preferences().equals(List.of(false, true, true)), "explicit values did not persist");
                byte[] junk = {(byte) 0xC3, (byte) 0x28, (byte) 0xFF, 0};
                Files.write(file, junk);
                OutlineSetting.load(file.getParent());
                h.assertTrue(preferences().equals(List.of(true, false, true)) && Files.size(file) == junk.length,
                    "undecodable file: wrong defaults or overwritten");
                Files.write(file, "outline=false".getBytes(StandardCharsets.UTF_8));
                OutlineSetting.load(file.getParent());
                h.assertTrue(!OutlineSetting.on(), "hand edit ignored");
                Files.delete(file);
                Files.createDirectory(file); // can't be read or written
                OutlineSetting.load(file.getParent());
                client.execute("neoenchants outline off", source);
                h.assertTrue(!OutlineSetting.on(), "an unwritable file blocked the change");
                Files.delete(file);
                Files.delete(file.getParent());
                Files.delete(dir);
            } catch (IOException | CommandSyntaxException e) {
                throw new IllegalStateException("in " + dir, e);
            }
        });
    }
}
