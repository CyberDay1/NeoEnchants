package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.Lumberjack.Fell;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Selects the sapling species and planting sites once the final batch of drops is available. */
final class TreeSaplings {
    private TreeSaplings() {}

    /** Leaves or trunks whose sapling id doesn't follow from their own. */
    private static final Map<String, String> SAPLING_EXCEPTIONS = Map.of(
        "minecraft:mangrove_leaves", "minecraft:mangrove_propagule",
        "minecraft:azalea_leaves", "minecraft:azalea",
        "minecraft:flowering_azalea_leaves", "minecraft:flowering_azalea",
        "betternether:stalagnate_trunk", "betternether:stalagnate_seed");

    static void replant(BreakSession batch, Fell tree, Map<Item, Integer> dropped, Map<Item, Integer> fromLeaves) {
        // Planning includes supported leaves. Only a canopy we actually removed earns missing saplings.
        // Explicitly trusted, itemless trunks can grow without leaves.
        boolean requirePayment = !tree.wild && tree.cutLeaves < Tuning.LJ_MIN_LEAVES;
        if (tree.bases.isEmpty() || requirePayment && dropped.isEmpty()) {
            return;
        }
        Item sapling = chooseSapling(batch, tree, dropped, fromLeaves);
        if (sapling == null) {
            return;
        }
        BlockState state = Block.byItem(sapling).defaultBlockState();
        if (state.isAir()) {
            return;
        }
        if (tree.big) { // one sapling, as near the middle of the stump as it will grow
            double x = tree.bases.stream().mapToInt(BlockPos::getX).average().orElse(0);
            double z = tree.bases.stream().mapToInt(BlockPos::getZ).average().orElse(0);
            tree.bases.sort(Comparator.comparingDouble(base ->
                (base.getX() - x) * (base.getX() - x) + (base.getZ() - z) * (base.getZ() - z)));
            batch.replants.add(new Replant.Plan(tree.bases.getFirst(), state, sapling, false, requirePayment,
                List.copyOf(tree.bases.subList(1, tree.bases.size()))));
            return;
        }
        for (BlockPos base : tree.bases) {
            batch.replants.add(new Replant.Plan(base, state, sapling, false, requirePayment));
        }
    }

    /**
     * Prefer the most common sapling dropped by this tree's leaves. Then match by leaf and log IDs,
     * including special cases. Fall back to the most common sapling in the full drop list.
     */
    private static @Nullable Item chooseSapling(BreakSession batch, Fell tree, Map<Item, Integer> dropped,
                                                 Map<Item, Integer> fromLeaves) {
        Item best = mostCommon(fromLeaves);
        if (best != null) {
            return best;
        }
        Map<String, Item> saplings = new HashMap<>();
        for (var item : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.SAPLINGS)) {
            saplings.put(RegistryIds.id(item.value()), item.value());
        }
        if (tree.leafBlock != null) {
            String leafId = RegistryIds.id(tree.leafBlock);
            Item named = saplings.get(leafId.replaceFirst("_leaves$", "_sapling"));
            if (named != null) {
                return named;
            }
            Item exception = saplings.get(SAPLING_EXCEPTIONS.getOrDefault(leafId, ""));
            if (exception != null) {
                return exception;
            }
        }
        String logId = RegistryIds.id(batch.originState.getBlock());
        Item fromLog = saplings.get(SAPLING_EXCEPTIONS.getOrDefault(logId, logId.replaceFirst("_log$", "_sapling")));
        if (fromLog != null) {
            return fromLog;
        }
        best = mostCommon(dropped);
        return best == Items.AIR ? null : best;
    }

    private static @Nullable Item mostCommon(Map<Item, Integer> counts) {
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
