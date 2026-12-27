package com.cyberday1.neoenchants.common;

/** Gameplay limits shared across versions. Server work budgets live in PackConfig. */
public final class Tuning {
    /** Intuition: block and mob XP x (1 + this x level). */
    public static final double INTUITION_PER_LEVEL = 0.25;

    /** Vein Mine: blocks including the origin. The final entry also caps tunnel length calculations. */
    public static final int[] VEIN_CAPS = {8, 16, 32, 48, 64, 80, 96, 112, 128, 144};

    /** Vein Mine on stone, per level: 3x3 tunnel length, narrow tunnel length, stair steps. */
    public static final int TUNNEL_LENGTH = 1;
    public static final int NARROW_LENGTH = 3;
    public static final int STAIR_STEPS = 2;
    /** A shape leaves stone more than this many times as hard as the block that was mined. */
    public static final float TUNNEL_HARDNESS = 2;
    /** Scroll steps accepted per player per second. */
    public static final int SHAPE_CHANGES_PER_SECOND = 20;

    /** Harvester: crops harvested per break, origin included; crop positions scanned at most. */
    public static final int HARVEST_CAP = 128;
    public static final int HARVEST_SCAN = 1024;

    /** Lumberjack: over either cap the tree is not felled at all. */
    public static final int LJ_MAX_LOGS = 256;
    public static final int LJ_MAX_LEAVES = 1024;
    /** Level II scales both normal and big trees, keeping the existing scan budgets. */
    public static final int LJ_LEVEL_TWO_SIZE = 2;
    /** Maximum distance from the original cut while a queued operation is running. */
    static final int AREA_WORK_RADIUS = 16;
    /** Natural (non-persistent) leaves needed to count as a tree. */
    public static final int LJ_MIN_LEAVES = 5;
    /** Leaves this many steps from a log stay alive (vanilla decays at 7). */
    public static final int LJ_LEAF_REACH = 6;
    /** Leaf positions scanned at most while finding the canopy and neighbouring trees. */
    public static final int LJ_LEAF_SCAN = 8192;
    /** Layers from the cut upward that may touch terrain (slopes, roots). */
    public static final int LJ_GROUND_LAYERS = 2;
    /** Mangrove: how far below the trunk to look for soil through roots and water. */
    public static final int LJ_ROOT_DEPTH = 8;
    /** The same caps for #lumberjack_big_trees. */
    public static final int LJ_BIG_MAX_LOGS = 4096;
    public static final int LJ_BIG_MAX_LEAVES = 16384;
    public static final int LJ_BIG_LEAF_SCAN = 65536;
    /** Big trees: leaves only this tree keeps alive, per log. A build against a tree adds logs but no leaves. */
    public static final double LJ_BIG_LEAF_RATIO = 0.5;
    /** Big trees: this far out from the trunk and beyond, resting wood is roots, at most this high above the ground. */
    public static final int LJ_TRUNK_RADIUS = 4;
    public static final int[] LJ_ROOT_HEIGHTS = {4, 3, 2, 2, 2, 1};
    /** Big trees: resting columns this high are trunks; where trees touch, each gets its own. */
    public static final int LJ_TRUNK_HEIGHT = 5;
    /** Big trees: wood up to this high above the ground joins resting logs into one stump. */
    public static final int LJ_STUMP_HEIGHT = 2;
    /** Big trees: a stump that doesn't look natural keeps the wood within this many steps of it. */
    public static final int LJ_BUILD_CLAIM = 12;
    /** Big trees: wood looked at around the cut (to either side), and at most how much, to tell merged trees apart. */
    public static final int LJ_BIG_RADIUS = 40;
    public static final int LJ_BIG_SCAN = 24576;
    /** Big trees: loose branch ends of at most this many logs fall with the tree. */
    public static final int LJ_LOOSE_BRANCH = 128;

    /** Cavesight: eyes at least this many blocks below the surface. */
    public static final int CAVE_DEPTH = 8;
    /** Cavesight, in ticks: time between checks, and how long it stays on after leaving the underground. */
    public static final int CAVE_CHECK_INTERVAL = 10;
    public static final int CAVE_GRACE = 60;
    /** Cavesight, in ticks: effect length, renewed below the second. Clients flicker under 200, so allow for a full check interval. */
    public static final int CAVE_EFFECT = 400;
    public static final int CAVE_RENEW_BELOW = 220;

    private Tuning() {}
}
