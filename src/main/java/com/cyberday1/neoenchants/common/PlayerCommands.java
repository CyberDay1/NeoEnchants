package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Player controls are usable without a client install or operator access. */
final class PlayerCommands {
    private PlayerCommands() {}

    static void addTo(LiteralArgumentBuilder<CommandSourceStack> root) {
        var shape = Commands.literal("shape").executes(c -> shape(c.getSource(), null));
        for (StoneShape choice : StoneShape.values()) {
            shape.then(Commands.literal(choice.id).executes(c -> shape(c.getSource(), choice)));
        }
        root.then(shape);
        root.then(Commands.literal("precision").executes(c -> precision(c.getSource(), null))
            .then(Commands.literal("on").executes(c -> precision(c.getSource(), true)))
            .then(Commands.literal("off").executes(c -> precision(c.getSource(), false))));
        root.then(Commands.literal("cancel").executes(c -> cancel(c.getSource())));
        root.then(Commands.literal("help").executes(c -> help(c.getSource())));

        // The optional client handles these locally. The server cannot change a client's files.
        Command<CommandSourceStack> needsClient = c -> {
            c.getSource().getPlayerOrException();
            throw new SimpleCommandExceptionType(Component.translatableWithFallback("neoenchants.outline.required",
                "This setting needs NeoEnchants installed on your client")).create();
        };
        root.then(Commands.literal("outline").executes(needsClient)
            .then(Commands.literal("on").executes(needsClient))
            .then(Commands.literal("off").executes(needsClient))
            .then(Commands.literal("contrast").executes(needsClient)
                .then(Commands.literal("on").executes(needsClient))
                .then(Commands.literal("off").executes(needsClient))));
        root.then(Commands.literal("covers").executes(needsClient)
            .then(Commands.literal("on").executes(needsClient))
            .then(Commands.literal("off").executes(needsClient)));
    }

    private static int shape(CommandSourceStack source, @org.jetbrains.annotations.Nullable StoneShape choice)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (choice != null) { ShapeSetting.set(player, choice); }
        return reply(source, player, ShapeSetting.description(player));
    }

    private static int precision(CommandSourceStack source, @org.jetbrains.annotations.Nullable Boolean enabled)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (enabled != null) { ShapeSetting.precision(player, enabled); }
        return reply(source, player, ShapeSetting.precision(player)
            ? Component.translatableWithFallback("neoenchants.precision.on", "Precision on. One target at a time.")
            : Component.translatableWithFallback("neoenchants.precision.off", "Precision off. Area effects enabled."));
    }

    private static int cancel(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!AreaQueue.pending(player)) {
            return reply(source, player, Component.translatableWithFallback("neoenchants.area.idle", "No area work in progress."));
        }
        AreaQueue.cancel(player);
        return 1;
    }

    private static int help(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (player.getChatVisibility() == net.minecraft.world.entity.player.ChatVisiblity.HIDDEN) {
            Mc.actionBar(player, Component.translatableWithFallback("neoenchants.help.short", "/neoenchants precision on | cancel | shape"));
        } else {
            player.sendSystemMessage(Component.translatableWithFallback("neoenchants.help",
                "/neoenchants precision on or off — limit mining, trees, crops, tilling and shearing to one target.\n"
                + "/neoenchants shape — choose a stone cut. Off still chains ores, obsidian and soil.\n"
                + "/neoenchants cancel — stop queued work, or switch tools.\n"
                + "Sneak for one block with a pick, shovel or axe. Use precision for one crop.\n"
                + "With the client installed, sneak and scroll to change the cut.\n"
                + "/neoenchants outline, outline contrast and covers toggle client visuals."));
        }
        return 1;
    }

    private static int reply(CommandSourceStack source, ServerPlayer player, Component message) {
        if (Mc.needsOverlay(player)) {
            Mc.actionBar(player, message);
        } else {
            source.sendSuccess(() -> message, false);
        }
        return 1;
    }
}
