package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.preview.StoneShape;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Vein Mine on stone: digs the player's {@link StoneShape}. Also runs on the client for the preview. */
public final class Tunnels {
    public static final TagKey<Block> TAG = RegistryIds.tag(Registries.BLOCK, NeoEnchants.MOD_ID, "tunnelable");
    private static final List<AABB> CUBE = List.of(new AABB(0, 0, 0, 1, 1, 1));
    private static final Direction.Axis[] AXES = Direction.Axis.values();
    private static final double REACH = 64;

    private Tunnels() {}

    /** Shovels only take connected blocks. A modded pickaxe-shovel still digs shapes. */
    public static boolean usesShapes(ItemStack tool) {
        return !tool.is(ItemTags.SHOVELS) || tool.is(ItemTags.PICKAXES);
    }

    static void run(BreakSession s, int level) {
        if (!Areas.toolOk(s)) { return; }
        BiPredicate<BlockPos, BlockState> match = matcher(s.player, s.level, s.origin, s.originState);
        Direction hit = ((MiningHit) s.player.gameMode).neoenchants$face(s.origin);
        VeinMine.mine(s, match, select -> plan(s.player, s.level, s.origin, s.originState, ShapeSetting.get(s.player),
            level, hit != null ? hit : face(s.player, s.origin), Integer.MAX_VALUE, select));
    }

    /** Pre-break preview of extras. With Unbreaking show the possible extent, since wear and server vetoes are unknown. */
    public static List<BlockPos> plan(Player player, Level level, BlockPos origin, BlockState originState, StoneShape shape, int enchLevel) {
        return plan(player, level, origin, originState, shape, enchLevel, face(player, origin));
    }

    public static List<BlockPos> plan(Player player, Level level, BlockPos origin, BlockState originState,
                                      StoneShape shape, int enchLevel, Direction hit) {
        ItemStack held = player.getMainHandItem();
        int cost = Areas.wearCost(player);
        int limit = Integer.MAX_VALUE;
        if (cost > 0) {
            int left = held.getMaxDamage() - held.getDamageValue();
            if (left <= cost) { return List.of(); }
            if (EnchantmentLimits.itemLevel(level, Enchantments.UNBREAKING, held) == 0) {
                limit = (left - 1) / cost;
                if (originState.getDestroySpeed(level, origin) != 0) {
                    limit--;
                }
                if (limit == 0) { return List.of(); }
            }
        }
        return plan(player, level, origin, originState, shape, enchLevel, hit, limit,
            matcher(player, level, origin, originState));
    }

    /** Nearest first, through broken or open cells only. */
    private static List<BlockPos> plan(Player player, Level level, BlockPos origin, BlockState originState,
                                       StoneShape shape, int enchLevel, Direction hit, int limit,
                                       BiPredicate<BlockPos, BlockState> match) {
        if (shape == StoneShape.OFF || enchLevel <= 0) { return List.of(); }
        if (Areas.operation(player.getMainHandItem(), originState) != Areas.Operation.TUNNEL
            || !canHarvest(player, level, origin, originState)) {
            return List.of();
        }
        Set<BlockPos> cells = new HashSet<>(cells(shape, enchLevel, origin, hit, player.getDirection(), feet(player)));
        List<BlockPos> out = new ArrayList<>(Math.min(cells.size(), limit));
        Deque<BlockPos> open = new ArrayDeque<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        cells.remove(origin);
        open.add(origin);
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            for (BlockPos d : Areas.N6) {
                cursor.setWithOffset(p, d);
                if (!cells.remove(cursor) || !level.isLoaded(cursor)) { continue; }
                BlockPos n = cursor.immutable();
                BlockState st = level.getBlockState(n);
                if (match.test(n, st)) {
                    out.add(n);
                    if (out.size() == limit) { return out; }
                } else if (!st.getCollisionShape(level, n).isEmpty()) { continue; } // ores and builds act as walls
                open.add(n);
            }
        }
        return out;
    }

    /** Tagged, not an ore, harvestable with the held tool, and at most {@link Tuning#TUNNEL_HARDNESS} times as hard as the origin. */
    static BiPredicate<BlockPos, BlockState> matcher(Player player, Level level, BlockPos origin, BlockState originState) {
        float max = originState.getDestroySpeed(level, origin) * Tuning.TUNNEL_HARDNESS;
        return (pos, st) -> {
            if (!st.is(TAG) || st.is(VeinMine.TAG)) { return false; }
            // An Adventure veto must not spend the preview's remaining durability or open a path.
            if (!player.mayBuild() && player.blockActionRestricted(level, pos, GameType.ADVENTURE)) { return false; }
            float hard = st.getDestroySpeed(level, pos);
            return hard >= 0 && hard <= max && canHarvest(player, level, pos, st);
        };
    }

    /** Only the server can ask mods for the harvest decision at a specific position. */
    private static boolean canHarvest(Player player, Level level, BlockPos pos, BlockState state) {
        return level.isClientSide() ? player.hasCorrectToolForDrops(state) : state.canHarvestBlock(level, pos, player);
    }

    /** Floor level; the margin keeps soul sand and paths from counting as the block below. */
    static int feet(Player player) {
        return Mth.floor(player.getY() + 0.2);
    }

    /** Face of {@code origin} the player looks at, from their own position and rotation. */
    public static Direction face(Player player, BlockPos origin) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = AABB.clip(CUBE, eye, eye.add(look.scale(REACH)), origin);
        if (hit != null) { return hit.getDirection(); }
        // Not looking at it (stale rotation, or broken by another mod): main look axis.
        double x = Math.abs(look.x);
        double y = Math.abs(look.y);
        double z = Math.abs(look.z);
        if (y > x && y > z) { return look.y > 0 ? Direction.DOWN : Direction.UP; }
        if (x > z) { return look.x > 0 ? Direction.WEST : Direction.EAST; }
        return look.z > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    /**
     * Every cell of the shape, origin included. Side faces dig away from the player with the floor at {@code feet}
     * where the origin allows it; floors and ceilings dig a shaft. Stairs started there run the way the player faces.
     */
    public static List<BlockPos> cells(StoneShape shape, int level, BlockPos origin, Direction face, Direction facing, int feet) {
        level = Math.min(level, Tuning.VEIN_CAPS.length);
        if (level <= 0) { return List.of(); }
        List<BlockPos> out = new ArrayList<>();
        Direction into = face.getOpposite();
        boolean shaft = face.getAxis() == Direction.Axis.Y;
        Direction rise = shaft ? facing : Direction.UP;
        switch (shape) {
            case TUNNEL -> {
                Direction side = (shaft ? facing : into).getClockWise();
                BlockPos base = shaft ? origin.relative(facing, -1) : atHeight(origin, feet, 3);
                for (int d = 0; d < Tuning.TUNNEL_LENGTH * level; d++) {
                    BlockPos slice = base.relative(into, d);
                    for (int v = 0; v < 3; v++) {
                        BlockPos row = slice.relative(rise, v);
                        for (int w = -1; w <= 1; w++) {
                            out.add(row.relative(side, w));
                        }
                    }
                }
            }
            case NARROW -> {
                BlockPos base = shaft ? origin : atHeight(origin, feet, 2);
                for (int d = 0; d < Tuning.NARROW_LENGTH * level; d++) {
                    BlockPos column = base.relative(into, d);
                    out.add(column);
                    out.add(column.relative(rise));
                }
            }
            case STAIRS_UP, STAIRS_DOWN -> {
                int step = shape == StoneShape.STAIRS_UP ? 1 : -1;
                Direction ahead = shaft ? facing : into;
                BlockPos base = atHeight(origin, feet + step, 3);
                for (int d = 0; d < Tuning.STAIR_STEPS * level; d++) {
                    BlockPos column = base.relative(ahead, d);
                    for (int v = 0; v < 3; v++) {
                        out.add(column.above(d * step + v));
                    }
                }
            }
            case OFF -> out.add(origin);
        }
        return out;
    }

    /** Bottom of a {@code height}-tall column at {@code floor}, shifted as little as needed to contain {@code origin}. */
    private static BlockPos atHeight(BlockPos origin, int floor, int height) {
        int y = Math.max(origin.getY() - height + 1, Math.min(origin.getY(), floor));
        return new BlockPos(origin.getX(), y, origin.getZ());
    }

    /** One block edge: from {@code pos}, one block along {@code axis}. */
    public record Edge(BlockPos pos, Direction.Axis axis) {}

    /** Outline of a set of blocks: every edge except those inside a flat face or the solid. */
    public static Set<Edge> outline(Set<BlockPos> blocks) {
        Set<Edge> out = new HashSet<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (BlockPos b : blocks) {
            for (Direction.Axis axis : AXES) {
                Direction u = axis == Direction.Axis.X ? Direction.UP : Direction.EAST;
                Direction v = axis == Direction.Axis.Z ? Direction.UP : Direction.SOUTH;
                for (int i = 0; i < 4; i++) {
                    Direction du = (i & 1) == 0 ? u.getOpposite() : u;
                    Direction dv = (i & 2) == 0 ? v.getOpposite() : v;
                    boolean side = blocks.contains(cursor.setWithOffset(b, du));
                    if (side != blocks.contains(cursor.setWithOffset(b, dv))) { continue; }
                    // No neighbours: outer corner. Two neighbours and no diagonal: inner corner.
                    if (side && blocks.contains(cursor.setWithOffset(b, du).move(dv))) { continue; }
                    out.add(new Edge(b.relative(u, i & 1).relative(v, i >> 1), axis));
                }
            }
        }
        return out;
    }
}
