package com.cyberday1.neoenchants.common.preview;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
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

/** Local display preferences. The server only advertises the matching command syntax. */
public final class OutlineSetting {
    public static final String FILE = NeoEnchants.MOD_ID + "-client.properties";
    private static @Nullable Path file;

    private enum Preference {
        OUTLINE("outline", "outline", true),
        CONTRAST("contrast", "highContrast", false),
        COVERS("covers", "bookCovers", true);

        final String command;
        final String key;
        final boolean fallback;
        volatile boolean enabled;

        Preference(String command, String key, boolean fallback) {
            this.command = command;
            this.key = key;
            this.fallback = this.enabled = fallback;
        }

        LiteralArgumentBuilder<CommandSourceStack> branch() {
            return Commands.literal(command)
                .executes(c -> apply(c.getSource(), !enabled))
                .then(Commands.literal("on").executes(c -> apply(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> apply(c.getSource(), false)));
        }

        private int apply(CommandSourceStack source, boolean value) {
            if (!(source.getEntity() instanceof Player player)) { return 0; }
            enabled = value;
            String suffix = (value ? ".on" : ".off") + (save(this) ? "" : "_unsaved");
            Mc.actionBar(player, Component.translatable("neoenchants." + command + suffix));
            return 1;
        }
    }

    private OutlineSetting() {}

    public static boolean on() {
        return Preference.OUTLINE.enabled;
    }

    public static boolean highContrast() {
        return Preference.CONTRAST.enabled;
    }

    public static boolean bookCovers() {
        return Preference.COVERS.enabled;
    }

    /** Client startup. A missing file is created so it can be edited; an unreadable one is left alone. */
    public static void load(Path configDir) {
        file = configDir.resolve(FILE);
        for (var setting : Preference.values()) setting.enabled = setting.fallback;
        if (Files.notExists(file)) {
            save(Preference.OUTLINE);
            return;
        }
        try {
            String text = Files.readString(file);
            for (var setting : Preference.values()) {
                setting.enabled = flag(text, setting);
            }
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("Could not read {}. Using the default display settings.", file, e);
        }
    }

    /** Last {@code outline} line wins; only false, off or no turns it off. */
    public static boolean parse(String text) {
        return flag(text, Preference.OUTLINE);
    }

    private static boolean flag(String text, Preference setting) {
        boolean value = setting.fallback;
        for (String line : text.split("\\R")) {
            String[] kv = line.strip().split("\\s*[=:]\\s*", 2);
            if (kv.length < 2 || !setting.key.equalsIgnoreCase(kv[0])) { continue; }
            String v = kv[1].strip().toLowerCase(Locale.ROOT);
            value = switch (v) {
                case "false", "off", "no" -> false;
                case "true", "on", "yes" -> true;
                default -> setting.fallback;
            };
        }
        return value;
    }

    private static String newFile() {
        return "# NeoEnchants: client settings. Read when the game starts.\n"
            + "\n"
            + "# Outline the blocks a Vein Mine shape will break: true or false.\n"
            + "# In game: /neoenchants outline [on|off]\n"
            + "outline=" + on() + "\n"
            + "\n# Use a wider turquoise outline with a dark border.\n"
            + "# In game: /neoenchants outline contrast [on|off]\n"
            + "highContrast=" + highContrast() + "\n"
            + "\n# Show custom covers on books with one visible NeoEnchants enchantment.\n"
            + "# In game: /neoenchants covers [on|off]\n"
            + "bookCovers=" + bookCovers() + "\n";
    }

    /** Preserve hand-edited comments, unrelated settings and line endings. */
    private static String updatedFile(Preference setting) throws IOException {
        if (Files.notExists(file)) { return newFile(); }
        String original = Files.readString(file);
        var lines = Pattern.compile("(?im)^(\\h*" + setting.key + "\\h*[=:]\\h*).*").matcher(original);
        if (lines.find()) { return lines.replaceAll("$1" + setting.enabled); }
        String newline = original.contains("\r\n") ? "\r\n" : "\n";
        String separator = original.isEmpty() || original.endsWith("\n") ? "" : newline;
        return original + separator + setting.key + "=" + setting.enabled + newline;
    }

    private static boolean save(Preference setting) {
        if (file == null) { return false; }
        try {
            Files.createDirectories(file.getParent());
            String output = updatedFile(setting);
            Path temp = Files.createTempFile(file.getParent(), FILE, ".tmp");
            try {
                Files.writeString(temp, output);
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("Could not save {} to {}", setting.key, file, e);
            return false;
        }
    }

    /** Only a local command can save a preference. Leave all sibling subcommands to the server. */
    public static void registerClientCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(NeoEnchants.MOD_ID)
            .then(Preference.OUTLINE.branch().then(Preference.CONTRAST.branch()))
            .then(Preference.COVERS.branch()));
    }
}
