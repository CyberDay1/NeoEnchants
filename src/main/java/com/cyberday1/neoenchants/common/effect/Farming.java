package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.ShapeSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class Farming {
    private static final ThreadLocal<Boolean> EXPANDING = new ThreadLocal<>();
    private static final ThreadLocal<RootDrops> ROOTS = new ThreadLocal<>();

    private Farming() {}

    /** Cancel the soil conversion alone. The block still applies normal fall damage. */
    public static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getEntity() instanceof LivingEntity wearer && wearer.level() instanceof ServerLevel level
            && EnchantmentLimits.itemLevel(level, ModEnchantments.SOFT_STEP, wearer.getItemBySlot(EquipmentSlot.FEET)) > 0) {
            event.setCanceled(true);
        }
    }

    /** NeoForge posts its placement event after the hoe's useOn. Wait for the result and the actual change. */
    public static InteractionResult useHoe(UseOnContext context, Supplier<InteractionResult> use) {
        ItemStack hoe = context.getItemInHand();
        if (!(context.getPlayer() instanceof ServerPlayer player) || !(context.getLevel() instanceof ServerLevel level)
            || !hoe.is(ItemTags.HOES) || !LoaderHooks.isRealPlayer(player)) {
            return use.get();
        }
        int rank = EnchantmentLimits.itemLevel(level, ModEnchantments.CULTIVATOR, hoe);
        if (rank == 0) { return use.get(); }
        BlockPos origin = context.getClickedPos();
        BlockState before = level.getBlockState(origin);
        boolean roots = before.is(Blocks.ROOTED_DIRT);
        if (!roots && !soil(before)) { return use.get(); }
        boolean expand = EXPANDING.get() == null && !player.isShiftKeyDown() && !ShapeSetting.precision(player)
            && player.getAbilities().mayBuild
            && !level.captureBlockSnapshots && !level.restoringBlockSnapshots;
        int damage = hoe.getDamageValue();
        InteractionResult result = roots ? uproot(level, origin, use) : use.get();
        // NeoForge's pre-use component map is live. A placement veto restores the soil but can leave the wear.
        if (result == InteractionResult.FAIL && level.getBlockState(origin).equals(before)
            && !hoe.isEmpty() && hoe.getDamageValue() > damage) {
            hoe.setDamageValue(damage);
        }
        if (expand && result.consumesAction() && level.getBlockState(origin).is(
            roots || before.is(Blocks.COARSE_DIRT) ? Blocks.DIRT : Blocks.FARMLAND)) {
            EXPANDING.set(true);
            try {
                tillAround(level, player, context, hoe, Math.min(4, rank));
            } finally {
                EXPANDING.remove();
            }
        }
        return result;
    }

    private static boolean soil(BlockState state) {
        if (state.is(Blocks.COARSE_DIRT)) { return true; }
        //? if >=26.3 {
        /*return state.is(net.minecraft.tags.BlockTags.TURNS_INTO_FARMLAND);
        *///?} else {
        return state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT_PATH);
        //?}
    }

    /** Work outwards so a worn hoe finishes the inner square first. Each position gets its own interaction and veto. */
    private static void tillAround(ServerLevel level, ServerPlayer player, UseOnContext context, ItemStack hoe, int radius) {
        //? if >=26.3 {
        /*int wear = tillCost(hoe);
        *///?} else {
        int wear = 1;
        //?}
        Direction face = context.getClickedFace();
        for (int r = 1; r <= radius; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != r) { continue; }
                    if (player.getItemInHand(context.getHand()) != hoe || hoe.isEmpty() || !player.isAlive()
                        || player.isRemoved() || player.level() != level || !player.getAbilities().mayBuild) {
                        return;
                    }
                    if (!player.getAbilities().instabuild && hoe.isDamageableItem() && hoe.getMaxDamage() - hoe.getDamageValue() <= wear) {
                        return;
                    }
                    BlockPos pos = context.getClickedPos().offset(x, 0, z);
                    if (!level.isLoaded(pos) || !Mc.mayInteract(level, player, pos)) { continue; }
                    BlockState state = level.getBlockState(pos);
                    if (!state.is(Blocks.ROOTED_DIRT) && (!soil(state) || face == Direction.DOWN || !level.isEmptyBlock(pos.above()))) {
                        continue;
                    }
                    BlockHitResult hit = new BlockHitResult(context.getClickLocation().add(x, 0, z), face, pos, context.isInside());
                    player.gameMode.useItemOn(player, level, hoe, context.getHand(), hit);
                }
            }
        }
    }

    //? if >=26.3 {
    /*private static int tillCost(ItemStack hoe) {
        int cost = 1;
        var transformer = hoe.get(net.minecraft.core.component.DataComponents.BLOCK_TRANSFORMER);
        if (transformer != null) {
            for (var action : net.neoforged.neoforge.common.DataMapHooks.getAllTransformers(transformer)) {
                cost = Math.max(cost, action.itemDamagePerUse());
            }
        }
        return cost;
    }
    *///?}

    /** Rooted dirt drops its roots before placement can be vetoed. Keep that loot with its own transaction. */
    private record Drop(Direction face, ItemStack stack) {}
    private record RootDrops(Level level, BlockPos pos, List<Drop> drops) {}

    public static boolean deferRootDrop(Level level, BlockPos pos, Direction face, ItemStack stack) {
        RootDrops pending = ROOTS.get();
        if (pending == null || pending.level != level || !pending.pos.equals(pos) || !level.captureBlockSnapshots) {
            return false;
        }
        pending.drops.add(new Drop(face, stack.copy()));
        return true;
    }

    private static InteractionResult uproot(ServerLevel level, BlockPos pos, Supplier<InteractionResult> use) {
        RootDrops parent = ROOTS.get();
        RootDrops pending = new RootDrops(level, pos.immutable(), new ArrayList<>());
        ROOTS.set(pending);
        InteractionResult result;
        try {
            result = use.get();
        } finally {
            if (parent == null) {
                ROOTS.remove();
            } else {
                ROOTS.set(parent);
            }
        }
        if (result.consumesAction() && level.getBlockState(pos).is(Blocks.DIRT)) {
            for (Drop d : pending.drops) {
                Block.popResourceFromFace(level, pos, d.face, d.stack);
            }
        }
        return result;
    }
}
