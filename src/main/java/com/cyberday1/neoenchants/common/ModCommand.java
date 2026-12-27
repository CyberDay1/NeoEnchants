package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.effect.Wayback;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /neoenchants apply <name|all> [level]} and {@code /neoenchants remove <name|all>}, on the main-hand item (ops);
 * {@code /neoenchants shape [name]} and {@code /neoenchants outline [on|off]}, for everyone.
 */
public final class ModCommand {
    /** Level argument omitted: use each enchantment's max. */
    private static final int MAX = 0;

    private ModCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> apply = Commands.literal("apply");
        LiteralArgumentBuilder<CommandSourceStack> overlevel = Commands.literal("overlevel");
        LiteralArgumentBuilder<CommandSourceStack> remove = Commands.literal("remove");
        // Literals, so the client suggests the names by itself.
        for (ResourceKey<Enchantment> key : ModEnchantments.ALL) {
            String name = RegistryIds.path(key);
            var rule = EnchantmentLimits.rules().get(name);
            if (rule.enabled()) {
                apply.then(Commands.literal(name)
                    .executes(c -> applyOne(c.getSource(), key, MAX, false))
                    .then(Commands.argument("level", Mc.positiveInt())
                        .executes(c -> applyOne(c.getSource(), key, IntegerArgumentType.getInteger(c, "level"), false))));
            }
            if (rule.allowsOverlevels()) {
                overlevel.then(Commands.literal(name).then(Commands.argument("level", Mc.positiveInt())
                    .executes(c -> applyOne(c.getSource(), key, IntegerArgumentType.getInteger(c, "level"), true))));
            }
            remove.then(Commands.literal(name).executes(c -> removeOne(c.getSource(), key)));
        }
        apply.then(Commands.literal("all")
            .executes(c -> applyAll(c.getSource(), MAX))
            .then(Commands.argument("level", Mc.positiveInt())
                .executes(c -> applyAll(c.getSource(), IntegerArgumentType.getInteger(c, "level")))));
        remove.then(Commands.literal("all").executes(c -> removeAll(c.getSource())));
        LiteralArgumentBuilder<CommandSourceStack> shape = Commands.literal("shape").executes(c -> showShape(c.getSource()));
        for (StoneShape s : StoneShape.values()) {
            shape.then(Commands.literal(s.id).executes(c -> setShape(c.getSource(), s)));
        }
        // Clients with NeoEnchants handle these commands locally. Keep help available to everyone.
        Command<CommandSourceStack> needsClient = c -> {
            c.getSource().getPlayerOrException();
            throw fail(Component.literal("The outline needs NeoEnchants installed on your client"));
        };
        LiteralArgumentBuilder<CommandSourceStack> outline = Commands.literal("outline")
            .executes(needsClient)
            .then(Commands.literal("on").executes(needsClient))
            .then(Commands.literal("off").executes(needsClient));
        dispatcher.register(Commands.literal(NeoEnchants.MOD_ID)
            .then(apply.requires(Mc.gamemaster())).then(overlevel.requires(Mc.gamemaster()))
            .then(remove.requires(Mc.gamemaster())).then(shape).then(outline));
    }

    private static int showShape(CommandSourceStack source) throws CommandSyntaxException {
        StoneShape shape = ShapeSetting.get(source.getPlayerOrException());
        source.sendSuccess(shape::message, false);
        return 1;
    }

    private static int setShape(CommandSourceStack source, StoneShape shape) throws CommandSyntaxException {
        ShapeSetting.set(source.getPlayerOrException(), shape);
        source.sendSuccess(shape::message, false);
        return 1;
    }

    private static int applyOne(CommandSourceStack source, ResourceKey<Enchantment> key, int level, boolean overlevel) throws CommandSyntaxException {
        ItemStack stack = held(source);
        Holder<Enchantment> ench = holder(source, key);
        var rule = EnchantmentLimits.rules().get(RegistryIds.path(key));
        if (!rule.enabled()) { throw fail(name(ench).append(" is disabled")); }
        if (overlevel && (!rule.allowsOverlevels() || level <= rule.normalMax())) {
            throw fail(name(ench).append(" requires an allowed level above " + rule.normalMax()));
        }
        if (!overlevel && level > rule.normalMax() && level <= rule.maxLevel() && ench.value().canEnchant(stack)) {
            throw fail(name(ench).append(" only goes up to level " + rule.normalMax()
                + " with apply. Use /neoenchants overlevel " + RegistryIds.path(key) + " " + level));
        }
        switch (apply(stack, ench, rule, level, overlevel)) {
            case Rejected rejection -> throw fail(rejection.reason());
            case Applied success -> source.sendSuccess(() -> Component.literal("Applied ").append(success.displayName())
                .append(" to ").append(stack.getHoverName()), true);
        }
        return 1;
    }

    private sealed interface Application permits Applied, Rejected {}
    private record Applied(Component displayName) implements Application {}
    private record Rejected(Component reason, Component summary) implements Application {}

    /** Both commands check the same item and conflict rules before changing a level. */
    private static Application apply(ItemStack stack, Holder<Enchantment> ench, EnchantmentRule rule, int level, boolean overlevel) {
        if (!ench.value().canEnchant(stack)) {
            return new Rejected(name(ench).append(" can't go on ").append(stack.getHoverName()), Component.literal("wrong item"));
        }
        int max = overlevel ? rule.maxLevel() : Math.min(rule.normalMax(), ench.value().getMaxLevel());
        if (level > max) {
            return new Rejected(name(ench).append(" only goes up to level " + max + " (got " + level + ")"),
                Component.literal("max level " + max));
        }
        var conflict = conflict(stack, ench);
        if (conflict != null) {
            var reason = Component.literal("conflicts with ").append(name(conflict));
            return new Rejected(name(ench).append(" ").append(reason), reason);
        }
        // An omitted level must never downgrade existing overlevels.
        int rank = level == MAX ? Math.max(max, EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(ench)) : level;
        if (!set(stack, ench, rank)) {
            return new Rejected(name(ench).append(" couldn't be applied to ").append(stack.getHoverName()),
                Component.literal("couldn't apply"));
        }
        return new Applied(Enchantment.getFullname(ench, rank));
    }

    /** Resolve every enabled target before a bulk command can modify the held item. */
    private static List<Holder<Enchantment>> targets(CommandSourceStack source, boolean includeDisabled) throws CommandSyntaxException {
        List<Holder<Enchantment>> targets = new ArrayList<>();
        for (var key : ModEnchantments.ALL) {
            if (includeDisabled || EnchantmentLimits.enabled(key)) {
                targets.add(holder(source, key));
            }
        }
        return targets;
    }

    /** An enchantment whose max is below {@code level} is skipped, not clamped. */
    private static int applyAll(CommandSourceStack source, int level) throws CommandSyntaxException {
        ItemStack stack = held(source);
        List<Component> applied = new ArrayList<>();
        List<Component> skipped = new ArrayList<>();
        for (var ench : targets(source, false)) {
            var rule = EnchantmentLimits.rules().get(RegistryIds.path(ench.unwrapKey().orElseThrow()));
            switch (apply(stack, ench, rule, level, false)) {
                case Applied success -> applied.add(success.displayName());
                case Rejected rejection -> skipped.add(name(ench).append(" (").append(rejection.summary()).append(")"));
            }
        }
        if (applied.isEmpty()) {
            throw fail(Component.literal("Nothing applied to ").append(stack.getHoverName()).append(". Skipped: ").append(join(skipped)));
        }
        MutableComponent message = Component.literal("Applied to ").append(stack.getHoverName()).append(": ").append(join(applied));
        if (!skipped.isEmpty()) {
            message.append(". Skipped: ").append(join(skipped));
        }
        source.sendSuccess(() -> message, true);
        return applied.size();
    }

    private static int removeOne(CommandSourceStack source, ResourceKey<Enchantment> key) throws CommandSyntaxException {
        ItemStack stack = held(source);
        Holder<Enchantment> ench = holder(source, key);
        if (EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(ench) == 0) {
            throw fail(Component.empty().append(stack.getHoverName()).append(" doesn't have ").append(name(ench)));
        }
        if (!set(stack, ench, 0)) {
            throw fail(name(ench).append(" couldn't be removed from ").append(stack.getHoverName()));
        }
        source.sendSuccess(() -> Component.literal("Removed ").append(name(ench)).append(" from ").append(stack.getHoverName()), true);
        return 1;
    }

    private static int removeAll(CommandSourceStack source) throws CommandSyntaxException {
        ItemStack stack = held(source);
        List<Component> removed = new ArrayList<>();
        List<Component> failed = new ArrayList<>();
        for (var ench : targets(source, true)) {
            if (EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(ench) == 0) { continue; }
            if (set(stack, ench, 0)) {
                removed.add(name(ench));
            } else {
                failed.add(name(ench));
            }
        }
        if (removed.isEmpty()) {
            if (!failed.isEmpty()) {
                throw fail(Component.literal("Could not remove ").append(join(failed)).append(" from ").append(stack.getHoverName()));
            }
            throw fail(Component.empty().append(stack.getHoverName()).append(" has no NeoEnchants enchantments"));
        }
        MutableComponent message = Component.literal("Removed from ").append(stack.getHoverName()).append(": ").append(join(removed));
        if (!failed.isEmpty()) {
            message.append(". Could not remove: ").append(join(failed));
        }
        source.sendSuccess(() -> message, true);
        return removed.size();
    }

    /** Non-player sources fail with vanilla's "A player is required" message. */
    private static ItemStack held(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) { throw fail(Component.literal("Hold an item in your main hand first")); }
        return stack;
    }

    private static Holder<Enchantment> holder(CommandSourceStack source, ResourceKey<Enchantment> key) throws CommandSyntaxException {
        var found = Mc.enchantment(source.getLevel(), key);
        if (found.isEmpty()) {
            throw fail(Component.literal("Enchantment " + RegistryIds.path(key) + " is not loaded"));
        }
        return found.get();
    }

    /** Respect the same exclusive sets as the anvil, allowing an existing level to be changed. */
    private static @Nullable Holder<Enchantment> conflict(ItemStack stack, Holder<Enchantment> ench) {
        for (var other : EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet()) {
            if (!other.equals(ench) && !Enchantment.areCompatible(ench, other)) { return other; }
        }
        return null;
    }

    /** Overwrites the current level; 0 removes. */
    private static boolean set(ItemStack stack, Holder<Enchantment> ench, int level) {
        if (!EnchantmentHelper.canStoreEnchantments(stack)) { return false; }
        EnchantmentHelper.updateEnchantments(stack, m -> m.set(ench, level));
        if (EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(ench) != level) { return false; }
        if (level == 0 && ench.is(ModEnchantments.WAYBACK)) {
            Wayback.clear(stack);
        }
        return true;
    }

    private static MutableComponent name(Holder<Enchantment> ench) {
        return Component.empty().append(ench.value().description());
    }

    private static MutableComponent join(List<Component> parts) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                out.append(", ");
            }
            out.append(parts.get(i));
        }
        return out;
    }

    private static CommandSyntaxException fail(Component message) {
        return new SimpleCommandExceptionType(message).create();
    }
}
