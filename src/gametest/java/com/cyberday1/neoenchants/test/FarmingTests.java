package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.fakePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

final class FarmingTests {
    private static final BlockPos CENTER = new BlockPos(7, 2, 7);

    private FarmingTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("soft_step", "empty", FarmingTests::softStep);
        catalog.add("cultivator_area", "mid", FarmingTests::area);
        catalog.add("cultivator_limits", "mid", FarmingTests::limits);
        catalog.add("cultivator_veto", "mid", FarmingTests::veto);
        catalog.add("cultivator_claim_profile", "mid", FarmingTests::claimProfile);
    }

    static void softStep(GameTestHelper h) {
        withPlayer(h, p -> {
            for (int i = 0; i < 65; i++) {
                p.tick(); // wait out spawn invulnerability
            }
            h.setBlock(AT, Blocks.FARMLAND);
            h.setBlock(AT.above(), Blocks.WHEAT);
            ItemStack boots = tool(h, Items.IRON_BOOTS, ModEnchantments.SOFT_STEP, 1);
            p.setItemSlot(EquipmentSlot.FEET, boots);
            float health = p.getHealth();
            Blocks.FARMLAND.fallOn(h.getLevel(), h.getBlockState(AT), h.absolutePos(AT), p, 9.0F);
            h.assertTrue(h.getBlockState(AT).is(Blocks.FARMLAND) && h.getBlockState(AT.above()).is(Blocks.WHEAT), "crop trampled");
            h.assertTrue(p.getHealth() < health, "Soft Step cancelled fall damage");
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            p.setItemInHand(InteractionHand.MAIN_HAND, boots);
            Blocks.FARMLAND.fallOn(h.getLevel(), h.getBlockState(AT), h.absolutePos(AT), p, 2.0F);
            h.assertTrue(h.getBlockState(AT).is(Blocks.DIRT), "unenchanted boots protected the field");
            clearWorld(h);
        });
    }

    private static ItemStack hoe(GameTestHelper h, int rank) {
        return rank == 0 ? new ItemStack(Items.IRON_HOE) : tool(h, Items.IRON_HOE, ModEnchantments.CULTIVATOR, rank);
    }

    private static void reset(GameTestHelper h) {
        clearWorld(h);
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                h.setBlock(CENTER.offset(x, 1, z), Blocks.AIR);
                h.setBlock(CENTER.offset(x, 0, z), Blocks.DIRT);
            }
        }
    }

    private static int tilled(GameTestHelper h) {
        int total = 0;
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (h.getBlockState(CENTER.offset(x, 0, z)).is(Blocks.FARMLAND)) {
                    total++;
                }
            }
        }
        return total;
    }

    private static void till(GameTestHelper h, ServerPlayer p, ItemStack hoe, InteractionHand hand) {
        BlockPos pos = h.absolutePos(CENTER);
        p.setItemInHand(hand, hoe);
        p.gameMode.useItemOn(p, h.getLevel(), hoe, hand, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    static void area(GameTestHelper h) {
        withPlayer(h, p -> {
            for (int rank : new int[] {0, 1, 2, 3, 4, 10}) {
                reset(h);
                ItemStack hoe = hoe(h, rank);
                till(h, p, hoe, rank == 2 || rank == 4 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                int radius = Math.min(rank, 4);
                int size = 2 * radius + 1;
                h.assertTrue(tilled(h) == size * size && hoe.getDamageValue() == size * size, "area or wear at " + rank);
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        h.assertTrue(h.getBlockState(CENTER.offset(x, 0, z)).is(Blocks.FARMLAND), "hole at " + x + ", " + z);
                    }
                }
            }
            reset(h);
            h.setBlock(CENTER.west(), Blocks.ROOTED_DIRT);
            h.setBlock(CENTER.east(), Blocks.COARSE_DIRT);
            h.setBlock(CENTER.north(), Blocks.GRASS_BLOCK);
            h.setBlock(CENTER.south(), Blocks.DIRT_PATH);
            h.setBlock(CENTER.north().east().above(), Blocks.DIRT);
            h.setBlock(CENTER.south().west(), Blocks.STONE);
            ItemStack hoe = hoe(h, 1);
            till(h, p, hoe, InteractionHand.MAIN_HAND);
            h.assertTrue(tilled(h) == 5 && hoe.getDamageValue() == 7, "mixed soil or wear");
            h.assertTrue(h.getBlockState(CENTER.west()).is(Blocks.DIRT) && h.getBlockState(CENTER.east()).is(Blocks.DIRT)
                && world(h, Items.HANGING_ROOTS) == 1, "double till or wrong roots");
            h.assertTrue(h.getBlockState(CENTER.north().east().above()).is(Blocks.DIRT)
                && h.getBlockState(CENTER.north().east()).is(Blocks.DIRT), "touched covered or raised soil");
            clearWorld(h);
        });
    }

    static void limits(GameTestHelper h) {
        withPlayer(h, p -> {
            reset(h);
            p.setShiftKeyDown(true);
            till(h, p, hoe(h, 2), InteractionHand.MAIN_HAND);
            h.assertTrue(tilled(h) == 1, "expanded while sneaking");
            p.setShiftKeyDown(false);
            till(h, p, hoe(h, 2), InteractionHand.MAIN_HAND);
            h.assertTrue(tilled(h) == 1, "expanded from existing farmland");
            reset(h);
            com.cyberday1.neoenchants.common.ShapeSetting.precision(p, true);
            till(h, p, hoe(h, 2), InteractionHand.MAIN_HAND);
            h.assertTrue(tilled(h) == 1, "expanded in precision mode");
            com.cyberday1.neoenchants.common.ShapeSetting.precision(p, false);
            reset(h);
            ItemStack worn = hoe(h, 4);
            worn.setDamageValue(worn.getMaxDamage() - 4);
            till(h, p, worn, InteractionHand.MAIN_HAND);
            h.assertTrue(tilled(h) == 3 && !worn.isEmpty() && worn.getMaxDamage() - worn.getDamageValue() == 1, "reserve lost");
            reset(h);
            ServerPlayer machine = fakePlayer(h.getLevel());
            machine.setGameMode(GameType.SURVIVAL);
            try {
                till(h, machine, hoe(h, 2), InteractionHand.MAIN_HAND);
                h.assertTrue(tilled(h) == 1, "machine expanded");
            } finally {
                machine.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        });
    }

    /** Exercise all 81 positions with a protection listener denying two columns. */
    static void claimProfile(GameTestHelper h) {
        withPlayer(h, p -> {
            reset(h);
            int[] hooks = {0};
            int edge = h.absolutePos(CENTER).getX() + 3;
            Consumer<PlayerInteractEvent.RightClickBlock> claim = e -> {
                if (e.getEntity() != p) { return; }
                hooks[0]++;
                if (e.getPos().getX() >= edge) { e.setCanceled(true); }
            };
            ItemStack hoe = hoe(h, 4);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerInteractEvent.RightClickBlock.class, claim);
            try {
                long start = System.nanoTime();
                till(h, p, hoe, InteractionHand.MAIN_HAND);
                long us = (System.nanoTime() - start) / 1000;
                h.assertTrue(hooks[0] == 81 && tilled(h) == 63 && hoe.getDamageValue() == 63, "claim count or tilling wear");
                com.mojang.logging.LogUtils.getLogger().info("NeoEnchants Cultivator IV: 81 interactions, 18 claim vetoes, {} us", us);
            } finally {
                NeoForge.EVENT_BUS.unregister(claim);
            }
        });
    }

    static void veto(GameTestHelper h) {
        withPlayer(h, p -> {
            reset(h);
            BlockPos origin = h.absolutePos(CENTER);
            BlockPos roots = h.absolutePos(CENTER.east());
            BlockPos denied = h.absolutePos(CENTER.west());
            boolean[] denyOrigin = {true};
            Consumer<BlockEvent.EntityPlaceEvent> placement = e -> {
                if (e.getEntity() == p && (e.getPos().equals(roots) || denyOrigin[0] && e.getPos().equals(origin))) {
                    e.setCanceled(true);
                }
            };
            Consumer<PlayerInteractEvent.RightClickBlock> click = e -> {
                if (e.getEntity() == p && e.getPos().equals(denied)) {
                    e.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, placement);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerInteractEvent.RightClickBlock.class, click);
            try {
                ItemStack hoe = hoe(h, 1);
                h.setBlock(CENTER, Blocks.ROOTED_DIRT);
                till(h, p, hoe, InteractionHand.MAIN_HAND);
                h.assertTrue(h.getBlockState(CENTER).is(Blocks.ROOTED_DIRT), "vetoed origin became " + h.getBlockState(CENTER));
                h.assertTrue(tilled(h) == 0, "vetoed origin tilled " + tilled(h));
                h.assertTrue(worldItems(h) == 0, "vetoed origin dropped " + worldItems(h));
                h.assertTrue(hoe.getDamageValue() == 0, "vetoed origin cost " + hoe.getDamageValue());
                denyOrigin[0] = false;
                h.setBlock(CENTER, Blocks.DIRT);
                h.setBlock(CENTER.east(), Blocks.ROOTED_DIRT);
                till(h, p, hoe, InteractionHand.MAIN_HAND);
                h.assertTrue(tilled(h) == 7, "neighbor veto tilled " + tilled(h));
                h.assertTrue(worldItems(h) == 0, "vetoed neighbor dropped " + worldItems(h));
                h.assertTrue(hoe.getDamageValue() == 7, "neighbor veto left damage " + hoe.getDamageValue());
                h.assertTrue(h.getBlockState(CENTER.east()).is(Blocks.ROOTED_DIRT) && h.getBlockState(CENTER.west()).is(Blocks.DIRT),
                    "neighbor interaction or placement veto ignored");
            } finally {
                NeoForge.EVENT_BUS.unregister(placement);
                NeoForge.EVENT_BUS.unregister(click);
                clearWorld(h);
            }
        });
    }
}
