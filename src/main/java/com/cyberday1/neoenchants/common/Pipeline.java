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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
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
    private record Pickup(ServerLevel level, ServerPlayer player, ItemEntity item) {}
    private static final ThreadLocal<Pickup> PICKUP = new ThreadLocal<>();

    private Pipeline() {}

    /** Area jobs batch drops at the origin and may need seeds before any inventory transfer. */
    record Effects(boolean smelt, int intuition, int pull, boolean collectItems) {}

    static Effects effects(BreakSession s) {
        if (s.effects == null) {
            boolean smelt = EnchantmentLimits.itemLevel(s.level, ModEnchantments.SMELTER, s.tool) > 0;
            int intuition = EnchantmentLimits.itemLevel(s.level, ModEnchantments.INTUITION, s.tool);
            int pull = EnchantmentLimits.itemLevel(s.level, ModEnchantments.ENDER_PULL, s.tool);
            boolean collect = pull > 0 || smelt
                || EnchantmentLimits.itemLevel(s.level, ModEnchantments.VEIN_MINE, s.tool) > 0
                || EnchantmentLimits.itemLevel(s.level, ModEnchantments.LUMBERJACK, s.tool) > 0
                || EnchantmentLimits.itemLevel(s.level, ModEnchantments.HARVESTER, s.tool) > 0;
            s.effects = new Effects(smelt, intuition, pull, collect);
        }
        return s.effects;
    }

    static void finish(BreakSession s) {
        Effects effects = effects(s);
        DoubleSupplier rng = () -> s.level.getRandom().nextFloat();
        // A multitool with Smelter must pay for planting from the original drops, e.g. raw potatoes.
        Replant.apply(s);                                                                        // 5a
        double recipeXp = 0;
        if (effects.smelt()) {
            recipeXp = smelt(s);   // 5b
        }
        s.xp = roll(s.blockXp * intuitionFactor(effects.intuition()), rng) + roll(recipeXp, rng); // 5c
        if (effects.pull() > 0) {                                                                // 5d
            s.drops.replaceAll(d -> pullBlockDrop(s, d));
        }
        if (afterStages != null) {
            afterStages.accept(s);
        }
        spawn(s, effects.pull() >= 2);                                                          // 5e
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

    private static BreakSession.Drop pullBlockDrop(BreakSession s, BreakSession.Drop drop) {
        if (drop.stack().isEmpty() || !s.playerPresent()) { return drop; }
        ItemEntity item = new ItemEntity(s.level, s.player.getX(), s.player.getY(), s.player.getZ(), drop.stack());
        if (pickUp(s.level, s.player, item)) {
            return new BreakSession.Drop(drop.source(), drop.state(), ItemStack.EMPTY);
        }
        // A pickup hook can impose new restrictions on its remainder. Keep that exact entity.
        if (item.hasPickUpDelay() || !Sessions.transferable(item)) {
            item.setPos(Vec3.atCenterOf(s.origin));
            s.level.addFreshEntity(item);
            return new BreakSession.Drop(drop.source(), drop.state(), ItemStack.EMPTY);
        }
        return new BreakSession.Drop(drop.source(), drop.state(), item.getItem());
    }

    /** Pre runs inside playerTouch, after it has cached the stack. A forced pickup also skips vanilla's locks. */
    public static boolean allowPickup(ItemEntity item, Player player, ItemStack offered) {
        Pickup active = PICKUP.get();
        if (active == null || active.item() != item || active.player() != player) { return true; }
        return item.level() == active.level() && item.getItem() == offered && !Sessions.settled(item)
            && !item.hasPickUpDelay() && Sessions.transferable(item) && BreakSession.playerPresent(active.level(), active.player());
    }

    /** True means the entity has been settled. Never retry a pickup against a stale player or a new lock. */
    static boolean pickUp(ServerLevel level, ServerPlayer player, ItemEntity item) {
        if (!BreakSession.playerPresent(level, player)) { return false; }
        Pickup parent = PICKUP.get();
        PICKUP.set(new Pickup(level, player, item));
        boolean delayed = item.hasPickUpDelay();
        if (delayed) { item.setNoPickUpDelay(); }
        try {
            do {
                int before = item.getItem().getCount();
                item.playerTouch(player);
                // Vanilla restores the picked-up count for animations after discarding the entity.
                if (Sessions.settled(item)) { return true; }
                if (item.getItem().getCount() >= before || item.hasPickUpDelay() || !Sessions.transferable(item)) { break; }
            } while (item.level() == level && BreakSession.playerPresent(level, player));
            return false;
        } finally {
            if (parent == null) { PICKUP.remove(); }
            else { PICKUP.set(parent); }
            if (delayed && !item.hasPickUpDelay() && !Sessions.settled(item)) { item.setDefaultPickUpDelay(); }
        }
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
