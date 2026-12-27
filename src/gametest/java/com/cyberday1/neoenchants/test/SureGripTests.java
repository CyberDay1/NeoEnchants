package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.effect.SureGrip;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

final class SureGripTests {
    private static final BlockPos FEET = new BlockPos(2, 2, 2);

    private SureGripTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("sure_grip_climb", "empty", SureGripTests::climb);
        catalog.add("sure_grip_transitions", "empty", SureGripTests::transitions);
    }

    private static float speed(ServerPlayer p) {
        return p.getDestroySpeed(Blocks.STONE.defaultBlockState());
    }

    private static float setup(GameTestHelper h, ServerPlayer p) {
        h.setBlock(FEET.west(), Blocks.STONE);
        h.setBlock(FEET.below(), Blocks.STONE);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)).add(0, 0.25, 0));
        p.setItemInHand(InteractionHand.MAIN_HAND, tool(h, Items.IRON_PICKAXE, Enchantments.EFFICIENCY, 3));
        p.setOnGround(true);
        float normal = speed(p);
        p.setOnGround(false);
        h.assertTrue(normal > 1 && close(speed(p) * 5, normal), "airborne fixture");
        return normal;
    }

    private static boolean close(float a, float b) {
        return Math.abs(a - b) < 0.0001F;
    }

    private static void enter(GameTestHelper h, ServerPlayer p, BlockState block) {
        // Move into the new block so the entity refreshes its cached in-block state.
        Vec3 pos = p.position();
        p.setPos(pos.add(1, 0, 0));
        h.setBlock(FEET, block);
        p.setPos(pos);
    }

    private static void climb(GameTestHelper h) {
        withPlayer(h, p -> {
            float normal = setup(h, p);
            p.setItemSlot(EquipmentSlot.LEGS, tool(h, Items.IRON_LEGGINGS, ModEnchantments.SURE_GRIP, 1));
            h.assertTrue(close(speed(p) * 5, normal), "free air got Sure Grip");
            for (var block : List.of(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST),
                Blocks.VINE.defaultBlockState().setValue(VineBlock.WEST, true), Blocks.SCAFFOLDING.defaultBlockState(),
                Blocks.TWISTING_VINES.defaultBlockState())) {
                enter(h, p, block);
                h.assertTrue(p.onClimbable() && close(speed(p), normal), "wrong climbing speed on " + block);
                SureGrip.tick(p);
                SureGrip.tick(p);
                h.assertTrue(close(speed(p), normal), "bonus stacked on " + block);
                p.setOnGround(true);
                h.assertTrue(close(speed(p), normal), "extra speed on landing");
                SureGrip.tick(p);
                h.assertTrue(close(speed(p), normal), "grounded bonus on " + block);
                p.setOnGround(false);
            }
        });
    }

    private static void transitions(GameTestHelper h) {
        withPlayer(h, p -> {
            float normal = setup(h, p);
            enter(h, p, Blocks.SCAFFOLDING.defaultBlockState());
            ItemStack legs = tool(h, Items.IRON_LEGGINGS, ModEnchantments.SURE_GRIP, 1);
            p.setItemInHand(InteractionHand.OFF_HAND, legs.copy());
            h.assertTrue(close(speed(p) * 5, normal), "held leggings applied");
            p.setItemSlot(EquipmentSlot.LEGS, legs);
            SureGrip.tick(p);
            h.assertTrue(p.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) == 5, "missing synced modifier");
            Consumer<PlayerEvent.BreakSpeed> veto = event -> {
                if (event.getEntity() == p) {
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.BreakSpeed.class, veto);
            try {
                h.assertTrue(speed(p) <= 0, "canceled break speed was restored");
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            p.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            h.assertTrue(close(speed(p) * 5, normal), "stale speed on gear change");
            SureGrip.tick(p);
            h.assertTrue(p.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) == 1, "left a modifier after removing leggings");
            p.setItemSlot(EquipmentSlot.LEGS, legs);
            SureGrip.tick(p);
            p.setPos(p.position().add(1, 0, 0));
            h.assertTrue(close(speed(p) * 5, normal), "carried the bonus into a jump");
            SureGrip.tick(p);
            h.assertTrue(close(speed(p) * 5, normal), "air speed did not reset");
        });
    }
}
