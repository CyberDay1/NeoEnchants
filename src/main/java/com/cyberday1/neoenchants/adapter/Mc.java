package com.cyberday1.neoenchants.adapter;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

/** Shared Minecraft compatibility helpers. Features own their rules and feature-specific version differences. */
public final class Mc {
    private Mc() {}

    // Entity type constants moved to EntityTypes at 26.2.
    //? if >=26.2 {
    /*public static final EntityType<ItemEntity> ITEM_ENTITY = net.minecraft.world.entity.EntityTypes.ITEM;
    public static final EntityType<ExperienceOrb> XP_ORB = net.minecraft.world.entity.EntityTypes.EXPERIENCE_ORB;
    *///?} else {
    public static final EntityType<ItemEntity> ITEM_ENTITY = EntityType.ITEM;
    public static final EntityType<ExperienceOrb> XP_ORB = EntityType.EXPERIENCE_ORB;
    //?}

    public static void actionBar(net.minecraft.world.entity.player.Player player, net.minecraft.network.chat.Component message) {
        //? if >=26 {
        /*player.sendOverlayMessage(message);
        *///?} else {
        player.displayClientMessage(message, true);
        //?}
    }

    /** Explicit player preferences need a private readout even with chat or command feedback disabled. */
    public static boolean needsOverlay(ServerPlayer player) {
        if (player.getChatVisibility() == net.minecraft.world.entity.player.ChatVisiblity.HIDDEN) { return true; }
        //? if >=1.21.11 {
        /*return !player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.SEND_COMMAND_FEEDBACK);
        *///?} else {
        return !player.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_SENDCOMMANDFEEDBACK);
        //?}
    }

    /** Permission level 2. */
    public static java.util.function.Predicate<net.minecraft.commands.CommandSourceStack> gamemaster() {
        //? if >=26.4 {
        /*return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS);
        *///?} else if >=1.21.11 {
        /*return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        *///?} else {
        return s -> s.hasPermission(2);
        //?}
    }

    // Vanilla wraps Brigadier's integer type at 26.4.
    public static com.mojang.brigadier.arguments.ArgumentType<Integer> positiveInt() {
        //? if >=26.4 {
        /*return net.minecraft.commands.arguments.IntegerArgument.integer(1);
        *///?} else {
        return com.mojang.brigadier.arguments.IntegerArgumentType.integer(1);
        //?}
    }

    public static ServerLevel serverLevel(ServerPlayer player) {
        //? if >=1.21.6 {
        /*return player.level();
        *///?} else {
        return player.serverLevel();
        //?}
    }

    /** Same source on 1.21.1 and 26.x (HolderLookup API). */
    public static Optional<? extends Holder<Enchantment>> enchantment(Level level, ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key);
    }

    public static int intOrZero(CompoundTag tag, String id) {
        //? if >=1.21.5 {
        /*return tag.getIntOr(id, 0);
        *///?} else {
        return tag.getInt(id);
        //?}
    }

    public static boolean blockDrops(ServerLevel level) {
        //? if >=1.21.11 {
        /*return level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.BLOCK_DROPS);
        *///?} else {
        return level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        //?}
    }

    /** Smelting result for ONE input item, and the furnace XP for that one item. */
    public record Smelted(ItemStack result, float xp) {}

    private static final Smelted NO_RECIPE = new Smelted(ItemStack.EMPTY, 0);

    public static Smelted smelt(ServerLevel level, ItemStack input) {
        SingleRecipeInput in = new SingleRecipeInput(input.copyWithCount(1));
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, in, level)
            //? if >=26 {
            /*.map(h -> new Smelted(h.value().assemble(in), h.value().experience()))
            *///?} else {
            .map(h -> new Smelted(h.value().assemble(in, level.registryAccess()), h.value().getExperience()))
            //?}
            .orElse(NO_RECIPE);
    }

    /** The interaction check accepts a Player on 1.21.1 and an Entity on newer versions. */
    public static boolean mayInteract(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return level.mayInteract(player, pos);
    }
}
