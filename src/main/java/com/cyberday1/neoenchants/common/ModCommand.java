package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.effect.Wayback;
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
        var status = Commands.literal("status");
        // Literals, so the client suggests the names by itself.
        for (ResourceKey<Enchantment> key : ModEnchantments.ALL) {
            String name = RegistryIds.path(key);
            var rule = EnchantmentLimits.rules().get(name);
            status.then(Commands.literal(name).executes(c -> status(c.getSource(), key, rule)));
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
        var root = Commands.literal(NeoEnchants.MOD_ID);
        root.then(apply.requires(Mc.gamemaster()));
        if (EnchantmentLimits.rules().values().stream().anyMatch(EnchantmentRule::allowsOverlevels)) {
            root.then(overlevel.requires(Mc.gamemaster()));
        }
        root.then(remove.requires(Mc.gamemaster()));
        root.then(status.requires(Mc.gamemaster()));
        PlayerCommands.addTo(root);
        dispatcher.register(root);
    }

    private static MutableComponent text(String key, String fallback, Object... args) {
        return Component.translatableWithFallback("neoenchants.command." + key, fallback, args);
    }

    private static int status(CommandSourceStack source, ResourceKey<Enchantment> key, EnchantmentRule rule)
            throws CommandSyntaxException {
        var label = name(holder(source, key));
        source.sendSuccess(() -> rule.enabled()
            ? text("status", "%s is enabled. Normal maximum %s, effective cap %s.", label, rule.normalMax(), rule.maxLevel())
            : text("disabled", "%s is disabled", label), false);
        return 1;
    }

    private static int applyOne(CommandSourceStack source, ResourceKey<Enchantment> key, int level, boolean overlevel) throws CommandSyntaxException {
        ItemStack stack = held(source);
        Holder<Enchantment> ench = holder(source, key);
        var rule = EnchantmentLimits.rules().get(RegistryIds.path(key));
        if (!rule.enabled()) { throw fail(text("disabled", "%s is disabled", name(ench))); }
        if (overlevel && (!rule.allowsOverlevels() || level <= rule.normalMax())) {
            throw fail(text("overlevel", "%s requires an allowed level above %s", name(ench), rule.normalMax()));
        }
        if (!overlevel && level > rule.normalMax() && level <= rule.maxLevel() && stack.supportsEnchantment(ench)) {
            throw fail(text("use_overlevel", "%s only goes up to level %s with apply. Use /neoenchants overlevel %s %s",
                name(ench), rule.normalMax(), RegistryIds.path(key), level));
        }
        switch (apply(stack, ench, rule, level, overlevel)) {
            case Rejected rejection -> throw fail(rejection.reason());
            case Applied success -> source.sendSuccess(() -> text("applied", "Applied %s to %s",
                success.displayName(), stack.getHoverName()), true);
            case Kept kept -> source.sendSuccess(kept::message, false);
        }
        return 1;
    }

    private sealed interface Application permits Applied, Rejected, Kept {}
    private record Kept(Component message) implements Application {}
    private record Applied(Component displayName) implements Application {}
    private record Rejected(Component reason, Component summary) implements Application {}

    /** Both commands check the same item and conflict rules before changing a level. */
    private static Application apply(ItemStack stack, Holder<Enchantment> ench, EnchantmentRule rule, int level, boolean overlevel) {
        if (!stack.supportsEnchantment(ench)) {
            return new Rejected(text("unsupported", "%s can't go on %s", name(ench), stack.getHoverName()), text("wrong_item", "wrong item"));
        }
        int max = overlevel ? rule.maxLevel() : Math.min(rule.normalMax(), ench.value().getMaxLevel());
        if (level > max) {
            return new Rejected(text("limit", "%s only goes up to level %s (got %s)", name(ench), max, level),
                text("max", "max level %s", max));
        }
        var conflict = conflict(stack, ench);
        if (conflict != null) {
            var reason = text("conflict", "conflicts with %s", name(conflict));
            return new Rejected(name(ench).append(" ").append(reason), reason);
        }
        // An omitted level must never downgrade existing overlevels.
        int stored = EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(ench);
        int rank = level == MAX ? Math.max(max, stored) : level;
        if (rank == stored) {
            return new Kept(text("kept", "Kept %s (stored %s, effective %s)", name(ench), stored, rule.effectiveLevel(stored)));
        }
        if (!set(stack, ench, rank)) {
            return new Rejected(text("failed", "%s couldn't be applied to %s", name(ench), stack.getHoverName()),
                text("failed_short", "couldn't apply"));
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
        List<Component> unchanged = new ArrayList<>();
        for (var ench : targets(source, false)) {
            var rule = EnchantmentLimits.rules().get(RegistryIds.path(ench.unwrapKey().orElseThrow()));
            switch (apply(stack, ench, rule, level, false)) {
                case Applied success -> applied.add(success.displayName());
                case Kept kept -> unchanged.add(kept.message());
                case Rejected rejection -> skipped.add(name(ench).append(" (").append(rejection.summary()).append(")"));
            }
        }
        if (applied.isEmpty() && unchanged.isEmpty()) {
            if (skipped.isEmpty()) {
                throw fail(text("none_enabled", "All NeoEnchants enchantments are disabled."));
            }
            throw fail(text("nothing", "Nothing applied to %s. Skipped %s", stack.getHoverName(), join(skipped)));
        }
        MutableComponent message = Component.empty();
        if (!applied.isEmpty()) {
            message.append(text("applied_all", "Applied %s to %s", join(applied), stack.getHoverName()));
        }
        if (!unchanged.isEmpty()) {
            if (!applied.isEmpty()) { message.append(". "); }
            message.append(join(unchanged));
        }
        if (!skipped.isEmpty()) {
            message.append(text("skipped", ". Skipped %s", join(skipped)));
        }
        source.sendSuccess(() -> message, !applied.isEmpty());
        return applied.size() + unchanged.size();
    }

    private static int removeOne(CommandSourceStack source, ResourceKey<Enchantment> key) throws CommandSyntaxException {
        ItemStack stack = held(source);
        Holder<Enchantment> ench = holder(source, key);
        if (EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(ench) == 0) {
            throw fail(text("absent", "%s doesn't have %s", stack.getHoverName(), name(ench)));
        }
        if (!set(stack, ench, 0)) {
            throw fail(text("remove_failed", "%s couldn't be removed from %s", name(ench), stack.getHoverName()));
        }
        source.sendSuccess(() -> text("removed", "Removed %s from %s", name(ench), stack.getHoverName()), true);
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
                throw fail(text("unable", "Could not remove %s from %s", join(failed), stack.getHoverName()));
            }
            throw fail(text("none", "%s has no NeoEnchants enchantments", stack.getHoverName()));
        }
        MutableComponent message = text("removed", "Removed %s from %s", join(removed), stack.getHoverName());
        if (!failed.isEmpty()) {
            message.append(text("remaining", ". Could not remove %s", join(failed)));
        }
        source.sendSuccess(() -> message, true);
        return removed.size();
    }

    /** Non-player sources fail with vanilla's "A player is required" message. */
    private static ItemStack held(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) { throw fail(text("empty", "Hold an item in your main hand first")); }
        return stack;
    }

    private static Holder<Enchantment> holder(CommandSourceStack source, ResourceKey<Enchantment> key) throws CommandSyntaxException {
        var found = Mc.enchantment(source.getLevel(), key);
        if (found.isEmpty()) {
            throw fail(text("missing", "Enchantment %s is not loaded", RegistryIds.path(key)));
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
