package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

/** Harvester walks a single crop at I and mixed fields from II. Higher ranks keep the same search budget. */
final class Harvester {
    static final TagKey<Block> TAG = RegistryIds.tag(Registries.BLOCK, NeoEnchants.MOD_ID, "harvestable");

    private Harvester() {}

    static void run(BreakSession s, int rank, boolean single) {
        BlockState o = s.originState;
        IntegerProperty age = age(o);
        if (age == null || !mature(o, age)) { return; } // immature: only itself, no replant
        // Precision and a second manual break during a queued harvest both retain the origin replant.
        s.replants.add(replant(s.origin, o, age));
        if (single || Areas.toolLeft(s) < 1) { return; }
        boolean mixed = rank >= 2;
        Predicate<BlockState> matches = mixed ? st -> st.is(TAG) : st -> st.is(o.getBlock());
        int cap = Tuning.HARVEST_CAP + 64 * Math.clamp(rank - 2, 0, 2);

        // Snapshot mature spares too. Vetoes can leave room under the cap, but crops that
        // grow while the job waits must not become new targets.
        Deque<Target> targets = new ArrayDeque<>();
        BlockSearch.field(s.level, s.origin, matches, (pos, state) -> {
            IntegerProperty cropAge = mixed ? age(state) : age;
            if (cropAge == null) { return false; }
            if (mature(state, cropAge)) {
                targets.add(new Target(pos, state, cropAge));
            }
            return true; // Walk through immature crops too.
        });
        if (!targets.isEmpty()) {
            new Harvest(s, targets, cap - 1, mixed).start(Math.min(targets.size(), cap - 1));
        }
    }

    private record Target(BlockPos pos, BlockState state, IntegerProperty age) {}

    private static final class Harvest extends AreaJob {
        private final Deque<Target> targets;
        private final boolean mixed;
        private int remaining;

        Harvest(BreakSession cut, Deque<Target> targets, int remaining, boolean mixed) {
            super(cut, ModEnchantments.HARVESTER);
            this.targets = targets;
            this.remaining = remaining;
            this.mixed = mixed;
            for (Target target : targets) { expect(target.pos(), target.state()); }
        }

        @Override boolean complete() {
            return remaining == 0 || targets.isEmpty();
        }

        @Override boolean step(BreakSession s) {
            if (Areas.toolLeft(s) < 1) { return false; }
            Target target = targets.removeFirst();
            BlockPos p = target.pos();
            BlockState st = target.state();
            if (expected(p) != st || !st.is(TAG) || !s.level.isLoaded(p) || s.level.getBlockState(p) != st) { return true; }
            // A mixed field can still have crops that cost no wear.
            float hardness = st.getDestroySpeed(s.level, p);
            if (hardness < 0) { return true; }
            if (hardness > 0 && !Areas.toolOk(s)) { return mixed; }
            if (Areas.breakAt(s, p, x -> x == st && Areas.harvestable(s, p, x), false)) {
                s.replants.add(replant(p, st, target.age()));
                remaining--;
            }
            return true;
        }
    }

    /** Same state at age 0 (cocoa keeps its facing); paid with one seed from this position's own drops. */
    private static Replant.Plan replant(BlockPos pos, BlockState st, IntegerProperty age) {
        return new Replant.Plan(pos.immutable(), st.setValue(age, Collections.min(age.getPossibleValues())), st.getBlock().asItem(), true, true);
    }

    static @Nullable IntegerProperty age(BlockState st) {
        return st.getBlock().getStateDefinition().getProperty("age") instanceof IntegerProperty age ? age : null;
    }

    static boolean mature(BlockState st, IntegerProperty age) {
        return st.hasProperty(age) && st.getValue(age).equals(Collections.max(age.getPossibleValues()));
    }
}
