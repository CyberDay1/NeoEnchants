package com.cyberday1.neoenchants.test;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.AreaQueue;
import com.cyberday1.neoenchants.common.BreakSession;
import com.cyberday1.neoenchants.common.Pipeline;
import com.cyberday1.neoenchants.common.Sessions;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** Tools, break sessions and observations of drops and experience. */
final class EnchantmentFixtures {
    private static final Logger LOGGER = LogUtils.getLogger();

    static final BlockPos AT = new BlockPos(1, 1, 1);

    private EnchantmentFixtures() {}

    static Holder<Enchantment> holder(GameTestHelper h, ResourceKey<Enchantment> key) {
        return Mc.enchantment(h.getLevel(), key).orElseThrow(() -> new IllegalStateException("missing " + key));
    }

    /** {@code ench} is (ResourceKey, Integer) pairs. */
    @SuppressWarnings("unchecked")
    static ItemStack tool(GameTestHelper h, Item item, Object... ench) {
        ItemStack stack = new ItemStack(item);
        for (int i = 0; i < ench.length; i += 2) {
            stack.enchant(holder(h, (ResourceKey<Enchantment>) ench[i]), (Integer) ench[i + 1]);
        }
        return stack;
    }

    static net.minecraft.world.entity.LivingEntity pig(GameTestHelper h) {
        //? if >=26.2 {
        /*return h.spawn(net.minecraft.world.entity.EntityTypes.PIG, AT);
        *///?} else {
        return h.spawn(net.minecraft.world.entity.EntityType.PIG, AT);
        //?}
    }

    record Snap(List<BreakSession.Drop> drops, int blockXp, int xp, boolean broke, List<BlockPos> extra) {
        static Snap of(BreakSession s) {
            return new Snap(s.drops.stream().map(d -> new BreakSession.Drop(d.source(), d.state(), d.stack().copy())).toList(),
                s.blockXp, s.xp, s.broke, List.copyOf(s.extra));
        }

        int count(Item item, BlockPos source) {
            return drops.stream().filter(d -> d.stack().is(item) && d.source().equals(source)).mapToInt(d -> d.stack().getCount()).sum();
        }

        int count(Item item) {
            return drops.stream().filter(d -> d.stack().is(item)).mapToInt(d -> d.stack().getCount()).sum();
        }
    }

    /** pre: buffer as the session closed (before any stage). post: after stages 5a-5d, null if stages never ran. */
    record Result(Snap pre, Snap post, int sessions, int itemsBeforeSpawn, int orbsBeforeSpawn, boolean broke) {}

    static Result breakWith(GameTestHelper h, ServerPlayer p, BlockPos rel, Block block, ItemStack tool) {
        return breakWith(h, p, rel, block, tool, null);
    }

    static Result breakWith(GameTestHelper h, ServerPlayer p, BlockPos rel, Block block, ItemStack tool,
                            Consumer<BreakSession> extra) {
        h.setBlock(rel, block);
        return breakExisting(h, p, rel, tool, extra);
    }

    /** Breaks whatever is already at {@code rel} as {@code p} holding {@code tool}; records the session. */
    static Result breakExisting(GameTestHelper h, ServerPlayer p, BlockPos rel, ItemStack tool, Consumer<BreakSession> extra) {
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        List<Snap> pre = new ArrayList<>();
        Snap[] post = new Snap[1];
        int[] before = new int[2];
        Sessions.observer = s -> pre.add(Snap.of(s));
        Pipeline.afterStages = s -> {
            post[0] = Snap.of(s);
            before[0] = h.getEntities(Mc.ITEM_ENTITY).size();
            before[1] = h.getEntities(Mc.XP_ORB).size();
        };
        Sessions.extraBreaks = extra;
        boolean broke;
        try {
            broke = p.gameMode.destroyBlock(h.absolutePos(rel));
        } finally {
            Sessions.observer = null;
            Pipeline.afterStages = null;
            Sessions.extraBreaks = null;
        }
        h.assertTrue(Sessions.current() == null, "session left open");
        return new Result(pre.isEmpty() ? null : pre.get(0), post[0], pre.size(), before[0], before[1], broke);
    }

    private static Snap combined(List<Snap> batches) {
        return new Snap(batches.stream().flatMap(b -> b.drops().stream()).toList(),
            batches.stream().mapToInt(Snap::blockXp).sum(), batches.stream().mapToInt(Snap::xp).sum(),
            true, batches.stream().flatMap(b -> b.extra().stream()).toList());
    }

    record BatchRun(Result result, int ticks, long initialNanos, long peakNanos, int peakBlocks, List<Snap> postBatches) {}

    static Result breakArea(GameTestHelper h, ServerPlayer p, BlockPos rel, ItemStack tool) {
        return measureArea(h, p, rel, tool).result();
    }

    static BatchRun measureArea(GameTestHelper h, ServerPlayer p, BlockPos rel, ItemStack tool) {
        p.setPos(Vec3.atCenterOf(h.absolutePos(rel)));
        try {
            long start = System.nanoTime();
            Result r = breakExisting(h, p, rel, tool, null);
            long initial = System.nanoTime() - start;
            if (!AreaQueue.pending(p)) {
                return new BatchRun(r, 0, initial, 0, 0, r.post() == null ? List.of() : List.of(r.post()));
            }
            h.assertTrue(r.pre().extra().isEmpty(), "queued job broke more than the origin on the first tick");
            List<Snap> pre = new ArrayList<>(List.of(r.pre()));
            List<Snap> post = new ArrayList<>(List.of(r.post()));
            Sessions.observer = s -> pre.add(Snap.of(s));
            Pipeline.afterStages = s -> post.add(Snap.of(s));
            int ticks = 0;
            int peakBlocks = 0;
            long peak = 0;
            // Drive the same server scheduler one turn at a time without advancing vanilla leaf decay.
            while (AreaQueue.pending(p)) {
                ticks++;
                h.assertTrue(ticks <= 2048, "area queue stalled");
                long t = System.nanoTime();
                AreaQueue.tick(h.getLevel().getServer());
                peak = Math.max(peak, System.nanoTime() - t);
                h.assertTrue(Sessions.current() == null, "capture leaked across ticks");
                peakBlocks = Math.max(peakBlocks, pre.getLast().extra().size());
            }
            h.assertTrue(peakBlocks <= AreaQueue.blocksPerTick() && pre.size() == post.size(), "oversized or unfinished batch");
            var all = new Result(combined(pre), combined(post), pre.size(), r.itemsBeforeSpawn(), r.orbsBeforeSpawn(), r.broke());
            if (tool.is(Items.IRON_PICKAXE) || tool.is(Items.IRON_HOE) || tool.is(Items.DIAMOND_HOE)) {
                if (LOGGER.isInfoEnabled()) {
                    LOGGER.info("NeoEnchants area {}: {} blocks, {} us initial, {} turns, {} us peak turn, {} blocks peak",
                        tool.getItem(), all.pre().extra().size() + 1, initial / 1000, ticks, peak / 1000, peakBlocks);
                }
            }
            return new BatchRun(all, ticks, initial, peak, peakBlocks, List.copyOf(post));
        } finally {
            Sessions.observer = null;
            Pipeline.afterStages = null;
            AreaQueue.cancel(p);
        }
    }

    static int inv(ServerPlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) {
                n += s.getCount();
            }
        }
        return n;
    }

    static int world(GameTestHelper h, Item item) {
        return h.getEntities(Mc.ITEM_ENTITY).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    static int worldItems(GameTestHelper h) {
        return h.getEntities(Mc.ITEM_ENTITY).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    static void clearWorld(GameTestHelper h) {
        h.getEntities(Mc.ITEM_ENTITY).forEach(Entity::discard);
        h.getEntities(Mc.XP_ORB).forEach(Entity::discard);
    }

    static void assertXpAt(GameTestHelper h, Vec3 pos) {
        var orbs = h.getEntities(Mc.XP_ORB);
        h.assertTrue(!orbs.isEmpty() && orbs.stream().allMatch(orb -> orb.position().distanceToSqr(pos) < 0.01),
            "wanted XP orbs at " + pos + ", got " + orbs.stream().map(Entity::position).toList());
    }

    static ItemStack combine(ServerPlayer p, ItemStack input, ItemStack book) {
        AnvilMenu menu = new AnvilMenu(1, p.getInventory());
        menu.getSlot(0).set(input.copy());
        menu.getSlot(1).set(book.copy());
        return menu.getSlot(2).getItem().copy();
    }
}
