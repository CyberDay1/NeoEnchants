package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.adapter.Mc;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.state.BlockState;

/** Stages 2-3: Vein Mine, Lumberjack and Harvester turn the origin break into extra player breaks. */
final class Areas {
    /** Offsets: 26 neighbours, 8 on the same layer, 6 faces. */
    static final BlockPos[] N26;
    static final BlockPos[] N8;
    static final BlockPos[] N6;

    static {
        N26 = new BlockPos[26];
        N8 = new BlockPos[8];
        int a = 0;
        int b = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) { continue; }
                    N26[a] = new BlockPos(dx, dy, dz);
                    a++;
                    if (dy == 0) {
                        N8[b] = new BlockPos(dx, 0, dz);
                        b++;
                    }
                }
            }
        }
        N6 = new BlockPos[] {new BlockPos(1, 0, 0), new BlockPos(-1, 0, 0), new BlockPos(0, 1, 0),
            new BlockPos(0, -1, 0), new BlockPos(0, 0, 1), new BlockPos(0, 0, -1)};
    }

    private Areas() {}

    static void run(BreakSession s) {
        boolean busy = AreaQueue.keepOrCancelExistingJob(s.player);
        // Sneaking turns off Vein Mine and Lumberjack only.
        if (!busy && !s.player.isShiftKeyDown()) {
            int vein = EnchantmentLimits.itemLevel(s.level, ModEnchantments.VEIN_MINE, s.tool);
            boolean shapes = Tunnels.usesShapes(s.tool);
            if (vein > 0 && shapes && s.originState.is(VeinMine.TAG)) {
                VeinMine.run(s, vein, VeinMine.matcher(s.originState));
                return;
            }
            if (vein > 0 && VeinMine.shovels(s.tool, s.originState)) {
                VeinMine.run(s, vein, st -> st.is(s.originState.getBlock()));
                return;
            }
            if (vein > 0 && shapes && s.originState.is(Tunnels.TAG)) {
                Tunnels.run(s, vein);
                return;
            }
            if (EnchantmentLimits.itemLevel(s.level, ModEnchantments.LUMBERJACK, s.tool) > 0 && s.originState.is(Lumberjack.LOGS)) {
                Lumberjack.run(s);
                return;
            }
        }
        if (s.originState.is(Harvester.TAG)) {
            int rank = EnchantmentLimits.itemLevel(s.level, ModEnchantments.HARVESTER, s.tool);
            if (rank > 0) { Harvester.run(s, rank, busy); }
        }
    }

    /** Durability the held tool has left; MAX_VALUE if it can't wear, -1 if it is no longer the session's tool. */
    static int toolLeft(BreakSession s) {
        ItemStack held = s.player.getMainHandItem();
        if (held.isEmpty() || held != s.held || !held.is(s.tool.getItem())) { return -1; }
        if (!held.isDamageableItem() || s.player.getAbilities().instabuild) { return Integer.MAX_VALUE; }
        return held.getMaxDamage() - held.getDamageValue();
    }

    /** Cost before Unbreaking. Keep the one-point estimate for custom tools without a tool component. */
    static int wearCost(Player player) {
        ItemStack held = player.getMainHandItem();
        if (!held.isDamageableItem() || player.getAbilities().instabuild) { return 0; }
        Tool tool = held.get(DataComponents.TOOL);
        return tool == null ? 1 : Math.max(0, tool.damagePerBlock());
    }

    static int wearCost(BreakSession s) {
        return wearCost(s.player);
    }

    /** One more wearing break is allowed only if it can't take the tool below 1 durability. */
    static boolean toolOk(BreakSession s) {
        return toolLeft(s) > wearCost(s);
    }

    /**
     * Breaks {@code pos} through the player's own destroyBlock, so protection events, loot, Fortune/Silk Touch,
     * durability and hunger all apply. Skipped if the block changed since planning (an earlier break already
     * took it, e.g. the other half of a plant) or spawn protection/world border forbids it.
     */
    static boolean breakAt(BreakSession s, BlockPos pos, Predicate<BlockState> stillMatches, boolean free) {
        if (!s.level.isLoaded(pos) || !stillMatches.test(s.level.getBlockState(pos)) || !Mc.mayInteract(s.level, s.player, pos)) {
            return false;
        }
        boolean ok = Sessions.breakAt(s, pos, free);
        if (ok) {
            s.extra.add(pos.immutable());
        }
        return ok;
    }
}
