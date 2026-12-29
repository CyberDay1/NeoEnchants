package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** 4.1 Vein Mine: nearest-first flood fill of the same ore (pickaxe) or soil (shovel), broken block by block as the player. */
final class VeinMine {
    static final TagKey<Block> TAG = RegistryIds.tag(Registries.BLOCK, NeoEnchants.MOD_ID, "vein_mineable");

    /** Placed or fragile blocks a shovel takes one at a time. */
    static final TagKey<Block> SHOVEL_DENY = RegistryIds.tag(Registries.BLOCK, NeoEnchants.MOD_ID, "shovel_vein_deny");

    private VeinMine() {}

    /** A shovel on something shovels dig. */
    static boolean shovels(ItemStack tool, BlockState st) {
        return tool.is(ItemTags.SHOVELS) && st.is(BlockTags.MINEABLE_WITH_SHOVEL) && !st.is(SHOVEL_DENY);
    }

    static void run(BreakSession s, int level, Predicate<BlockState> match) {
        if (level <= 0 || !Areas.toolOk(s)) { return; }
        // A tool that cannot harvest the origin would destroy the vein for nothing.
        if (!s.originState.canHarvestBlock(s.level, s.origin, s.player) || !s.canWork()) {
            return;
        }
        int cap = Tuning.VEIN_CAPS[Math.min(level, Tuning.VEIN_CAPS.length) - 1];
        // Variants in one ore group can require different tool tiers.
        BiPredicate<BlockPos, BlockState> eligible = (p, st) -> match.test(st)
            && st.getDestroySpeed(s.level, p) >= 0 && s.canWork() && st.canHarvestBlock(s.level, p, s.player)
            && s.level.isLoaded(p) && s.level.getBlockState(p) == st;
        mine(s, eligible, select -> BlockSearch.nearest(s.level, s.origin, cap - 1, select));
    }

    /** Remember states during discovery. A later harvest callback can change a previously accepted target. */
    static void mine(BreakSession cut, BiPredicate<BlockPos, BlockState> eligible,
                     Function<BiPredicate<BlockPos, BlockState>, List<BlockPos>> search) {
        var job = new Mining(cut, eligible);
        cut.job = job;
        try {
            job.plan = search.apply(job::select);
        } finally {
            cut.job = null;
        }
        if (!job.plan.isEmpty()) { job.start(job.plan.size()); }
    }

    private static final class Mining extends AreaJob {
        private final BiPredicate<BlockPos, BlockState> eligible;
        private List<BlockPos> plan = List.of();
        private int next;

        Mining(BreakSession cut, BiPredicate<BlockPos, BlockState> eligible) {
            super(cut, ModEnchantments.VEIN_MINE);
            this.eligible = eligible;
        }

        boolean select(BlockPos pos, BlockState state) {
            if (cancelled() || state.isAir()) { return false; }
            expect(pos, state);
            if (!eligible.test(pos, state)) {
                invalidate(pos);
                return false;
            }
            return expected(pos) == state && cut.level.isLoaded(pos) && cut.level.getBlockState(pos) == state;
        }

        @Override
        boolean complete() {
            return next == plan.size();
        }

        @Override
        boolean step(BreakSession s) {
            if (!Areas.toolOk(s)) { return false; }
            BlockPos p = plan.get(next++);
            Areas.breakAt(s, p, st -> st == expected(p) && eligible.test(p, st), false);
            return true;
        }
    }

    /** Same block, or both share a {@code c:ores/*} tag (stone/deepslate/nether variants). */
    static Predicate<BlockState> matcher(BlockState origin) {
        Block block = origin.getBlock();
        List<TagKey<Block>> groups = block.builtInRegistryHolder().tags().filter(tag -> {
            var id = tag.location();
            return "c".equals(id.getNamespace()) && id.getPath().startsWith("ores/");
        }).toList();
        return st -> {
            if (!st.is(TAG)) { return false; }
            if (st.is(block)) { return true; }
            for (TagKey<Block> group : groups) {
                if (st.is(group)) { return true; }
            }
            return false;
        };
    }
}
