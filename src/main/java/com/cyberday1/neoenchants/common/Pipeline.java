package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.ItemStackMap;
import org.jetbrains.annotations.Nullable;

/** Stage 5 of the break pipeline, run once when a successful session closes. */
public final class Pipeline {
    public static final TagKey<Block> SMELTER_DENY = RegistryIds.tag(Registries.BLOCK, NeoEnchants.MOD_ID, "smelter_deny");
    /** Test hook: sees the session after stages 5a-5d, before anything spawns. */
    public static @Nullable Consumer<BreakSession> afterStages;

    private Pipeline() {}

    static void finish(BreakSession s) {
        DoubleSupplier rng = () -> s.level.getRandom().nextFloat();
        // A multitool with Smelter must pay for planting from the original drops, e.g. raw potatoes.
        Replant.apply(s);                                                                        // 5a
        double recipeXp = 0;
        if (EnchantmentLimits.itemLevel(s.level, ModEnchantments.SMELTER, s.tool) > 0) {
            recipeXp = smelt(s);   // 5b
        }
        int intuition = EnchantmentLimits.itemLevel(s.level, ModEnchantments.INTUITION, s.tool);   // 5c
        s.xp = roll(s.blockXp * intuitionFactor(intuition), rng) + roll(recipeXp, rng);
        int pull = EnchantmentLimits.itemLevel(s.level, ModEnchantments.ENDER_PULL, s.tool);       // 5d
        if (pull > 0) {
            s.drops.replaceAll(d -> d.stack().isEmpty() || !s.playerPresent() ? d
                : new BreakSession.Drop(d.source(), d.state(), pickUp(s.player, d.stack())));
        }
        if (afterStages != null) {
            afterStages.accept(s);
        }
        spawn(s, pull >= 2);                                                                     // 5e
    }

    /** Cancelled or failed break: no stages, but never lose anything that was captured. */
    static void discard(BreakSession s) {
        s.xp = s.blockXp;
        spawn(s, false);
    }

    /** 5b. Replaces each smeltable stack with its result; returns the furnace XP owed (unrolled). */
    private static double smelt(BreakSession s) {
        double xp = 0;
        List<BreakSession.Drop> out = new ArrayList<>(s.drops.size());
        for (BreakSession.Drop d : s.drops) {
            if (d.stack().isEmpty()) { continue; }
            Mc.Smelted r = d.state().is(SMELTER_DENY) ? null : Mc.smelt(s.level, d.stack());
            if (r == null || r.result().isEmpty()) {
                out.add(d);
                continue;
            }
            int n = d.stack().getCount();
            xp += (double) r.xp() * n;
            int total = r.result().getCount() * n;
            int max = r.result().getMaxStackSize();
            for (; total > 0; total -= max) {
                out.add(new BreakSession.Drop(d.source(), d.state(), r.result().copyWithCount(Math.min(max, total))));
            }
        }
        s.drops = out;
        return xp;
    }

    public static double intuitionFactor(int level) {
        return 1 + Tuning.INTUITION_PER_LEVEL * Math.clamp(level, 0, 10);
    }

    /** Whole part, plus one more with probability equal to the fraction (as a furnace pays XP). */
    public static int roll(double amount, DoubleSupplier rng) {
        int whole = (int) Math.floor(amount);
        double frac = amount - whole;
        return frac > 0 && rng.getAsDouble() < frac ? whole + 1 : whole;
    }

    /** Ender-Pull uses normal pickup hooks for both block and kill rewards. Only overflow enters the world. */
    static ItemStack pickUp(ServerPlayer player, ItemStack stack) {
        ItemEntity item = new ItemEntity(Mc.serverLevel(player), player.getX(), player.getY(), player.getZ(), stack);
        // A backpack can take part of a stack and refuse the rest. Retry only while the stack shrinks.
        int before;
        do {
            before = item.getItem().getCount();
            item.playerTouch(player);
            if (item.isRemoved()) { return ItemStack.EMPTY; }
        } while (!item.getItem().isEmpty() && item.getItem().getCount() < before);
        return item.getItem();
    }

    /** Merge only after per-source processing and pickup hooks have seen each individual drop. */
    private static List<ItemStack> stacked(List<BreakSession.Drop> drops) {
        if (drops.isEmpty()) { return List.of(); }
        if (drops.size() == 1) {
            ItemStack only = drops.getFirst().stack();
            return only.isEmpty() ? List.of() : List.of(only);
        }
        // Every earlier stack of the same item and components is full. Counts are excluded from the map key.
        Map<ItemStack, ItemStack> tails = ItemStackMap.createTypeAndTagMap();
        List<ItemStack> stacks = new ArrayList<>();
        for (BreakSession.Drop d : drops) {
            ItemStack left = d.stack();
            if (left.isEmpty()) { continue; }
            ItemStack tail = tails.get(left);
            if (tail != null) {
                int n = Math.min(left.getCount(), tail.getMaxStackSize() - tail.getCount());
                tail.grow(n);
                left.shrink(n);
                if (left.isEmpty()) { continue; }
            }
            stacks.add(left); // spawn in encounter order, including overflow between unlike items
            tails.put(left, left);
        }
        return stacks;
    }

    /** 5e. Overflow always stays at the origin. XP is still paid in ordinary orbs for Mending. */
    private static void spawn(BreakSession s, boolean pullXp) {
        for (ItemStack t : stacked(s.drops)) {
            Block.popResource(s.level, s.origin, t);
        }
        if (s.xp > 0 && Mc.blockDrops(s.level)) {
            boolean atPlayer = pullXp && s.playerPresent();
            ExperienceOrb.award(s.level, atPlayer ? s.player.position() : Vec3.atCenterOf(s.origin), s.xp);
        }
    }
}
