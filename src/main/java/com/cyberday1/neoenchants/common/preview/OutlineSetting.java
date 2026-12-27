package com.cyberday1.neoenchants.common.preview;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Client preference: draw the shape outline. Kept in a small config file on the client; the server never stores it. */
public final class OutlineSetting {
    public static final String FILE = NeoEnchants.MOD_ID + "-client.properties";
    private static final String KEY = "outline";
    private static final Pattern OUTLINE_LINE = Pattern.compile("(?im)^(\\h*outline\\h*[=:]\\h*).*");

    private static volatile boolean on = true;
    private static volatile boolean highContrast;
    private static @Nullable Path file;

    private OutlineSetting() {}

    public static boolean on() {
        return on;
    }

    public static boolean highContrast() {
        return highContrast;
    }

    /** Client startup. A missing file is created so it can be edited; an unreadable one is left alone. */
    public static void load(Path configDir) {
        file = configDir.resolve(FILE);
        on = true;
        highContrast = false;
        if (Files.notExists(file)) {
            save();
            return;
        }
        try {
            String text = Files.readString(file);
            on = parse(text);
            highContrast = flag(text, "highContrast", false);
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("Could not read {}. Using the default mining outline.", file, e);
        }
    }

    /** Last {@code outline} line wins; only false, off or no turns it off. */
    public static boolean parse(String text) {
        return flag(text, KEY, true);
    }

    private static boolean flag(String text, String key, boolean fallback) {
        boolean value = fallback;
        for (String line : text.split("\\R")) {
            String[] kv = line.strip().split("\\s*[=:]\\s*", 2);
            if (kv.length < 2 || !key.equalsIgnoreCase(kv[0])) { continue; }
            String v = kv[1].strip().toLowerCase(Locale.ROOT);
            value = switch (v) {
                case "false", "off", "no" -> false;
                case "true", "on", "yes" -> true;
                default -> fallback;
            };
        }
        return value;
    }

    static String write(boolean on) {
        return "# NeoEnchants: client settings. Read when the game starts.\n"
            + "\n"
            + "# Outline the blocks a Vein Mine shape will break: true or false.\n"
            + "# In game: /neoenchants outline [on|off]\n"
            + KEY + "=" + on + "\n"
            + "\n# Use a wider turquoise outline with a dark border.\n"
            + "highContrast=false\n";
    }

    /** Preserve hand-edited comments, unrelated settings and line endings. */
    private static String updatedFile() throws IOException {
        if (Files.notExists(file)) { return write(on); }
        String original = Files.readString(file);
        var lines = OUTLINE_LINE.matcher(original);
        if (lines.find()) { return lines.replaceAll("$1" + on); }
        String newline = original.contains("\r\n") ? "\r\n" : "\n";
        String separator = original.isEmpty() || original.endsWith("\n") ? "" : newline;
        return original + separator + KEY + "=" + on + newline;
    }

    private static boolean save() {
        if (file == null) { return false; }
        try {
            Files.createDirectories(file.getParent());
            String output = updatedFile();
            Path temp = Files.createTempFile(file.getParent(), FILE, ".tmp");
            try {
                Files.writeString(temp, output);
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("Could not save the mining outline preference to {}", file, e);
            return false;
        }
    }

    /** Only a local command can save a preference. Leave all sibling subcommands to the server. */
    public static void registerClientCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(NeoEnchants.MOD_ID)
            .then(Commands.literal("outline")
                .executes(c -> apply(c.getSource(), !on))
                .then(Commands.literal("on").executes(c -> apply(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> apply(c.getSource(), false)))));
    }

    private static int apply(CommandSourceStack source, boolean enabled) {
        if (!(source.getEntity() instanceof Player player)) { return 0; }
        on = enabled;
        boolean saved = save();
        Mc.actionBar(player, saved
            ? Component.translatable(on ? "neoenchants.outline.on" : "neoenchants.outline.off")
            : Component.translatable(on ? "neoenchants.outline.on_unsaved" : "neoenchants.outline.off_unsaved"));
        return 1;
    }
}
