package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

final class SmotheringTests {
    private static final BlockPos FEET = new BlockPos(2, 1, 2);

    private SmotheringTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("smothering_hold", "empty", SmotheringTests::hold);
        catalog.add("smothering_interruptions", "empty", SmotheringTests::interruptions);
        catalog.add("smothering_hazards", "empty", SmotheringTests::hazards);
    }

    private static void setup(GameTestHelper h, ServerPlayer p) {
        h.setBlock(FEET.below(), Blocks.STONE);
        h.setBlock(FEET.above(3), Blocks.STONE);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        // Start with a downward collision so the first travel step ends on the floor.
        p.setDeltaMovement(0, -0.08, 0);
        p.setItemSlot(EquipmentSlot.CHEST, tool(h, Items.IRON_CHESTPLATE, ModEnchantments.SMOTHERING, 1));
        p.setShiftKeyDown(true);
        p.igniteForTicks(500);
    }

    /** Drive the real player tick and its NeoForge post event, supplying the client's ground flag. */
    private static void tick(ServerPlayer p) {
        p.setOnGround(true);
        p.doTick();
    }

    private static void burning(GameTestHelper h, ServerPlayer p, int ticks, String reason) {
        for (int i = 1; i <= ticks; i++) {
            tick(p);
            h.assertTrue(p.isOnFire(), reason + " extinguished on tick " + i);
        }
    }

    private static void hold(GameTestHelper h) {
        withPlayer(h, p -> {
            // End the normal join protection so vanilla burn damage is observable.
            //? if >=1.21.11 {
            /*p.connection.markClientLoaded();
            *///?} else {
            for (int i = 0; i < 60; i++) {
                p.tick();
            }
            //?}
            setup(h, p);
            // Saturation can heal the burn before tick 29. Leave natural regeneration off for this player.
            p.getFoodData().setFoodLevel(10);
            float health = p.getHealth();
            boolean[] burned = {false};
            Consumer<LivingDamageEvent.Post> observe = event -> {
                if (event.getEntity() == p && event.getSource().is(DamageTypes.ON_FIRE)) {
                    burned[0] = true;
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDamageEvent.Post.class, observe);
            try {
                burning(h, p, 29, "early");
                h.assertTrue(burned[0] && p.getHealth() < health,
                    "expected burn damage during hold, event=" + burned[0] + ", health=" + health + " -> " + p.getHealth());
            } finally {
                NeoForge.EVENT_BUS.unregister(observe);
            }
            p.setYRot(90);
            tick(p);
            h.assertTrue(!p.isOnFire(), "still burning after 30 ticks");
            p.igniteForTicks(500);
            burning(h, p, 29, "reignition");
            p.clearFire();
            tick(p);
            p.igniteForTicks(500);
            burning(h, p, 29, "interrupted burn");
            tick(p);
            h.assertTrue(!p.isOnFire(), "second burn could not be smothered");
        });
    }

    private static void interruptions(GameTestHelper h) {
        withPlayer(h, p -> {
            setup(h, p);
            burning(h, p, 29, "initial hold");
            ItemStack plate = p.getItemBySlot(EquipmentSlot.CHEST);
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemInHand(InteractionHand.OFF_HAND, plate);
            burning(h, p, 32, "held chestplate");
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.setItemSlot(EquipmentSlot.CHEST, plate);
            burning(h, p, 29, "gear change");
            p.setShiftKeyDown(false);
            tick(p);
            p.setShiftKeyDown(true);
            burning(h, p, 29, "released sneak");
            // Merely clearing the ground flag leaves the player touching the floor and landing in the same tick.
            Vec3 floor = p.position();
            p.setPos(floor.add(0, 0.75, 0));
            p.setDeltaMovement(Vec3.ZERO);
            p.setOnGround(false);
            p.doTick();
            h.assertTrue(!p.onGround() && p.getY() > floor.y && p.isOnFire(), "failed to interrupt while airborne");
            p.setPos(floor);
            p.setDeltaMovement(0, -0.08, 0);
            burning(h, p, 29, "left ground");
            p.setPos(p.position().add(0.1, 0, 0));
            burning(h, p, 30, "moved within one block");
            tick(p);
            h.assertTrue(!p.isOnFire(), "failed to restart after movement");
        });
    }

    private static void hazards(GameTestHelper h) {
        withPlayer(h, p -> {
            setup(h, p);
            Vec3 center = p.position();
            p.setPos(center.add(0.35, 0, 0));
            h.setBlock(FEET.east().below(), Blocks.NETHERRACK);
            burning(h, p, 29, "before contact");
            h.setBlock(FEET.east(), Blocks.FIRE);
            burning(h, p, 1, "touching fire in the adjacent block");
            h.setBlock(FEET.east(), Blocks.AIR);
            burning(h, p, 29, "leaving fire");
            tick(p);
            h.assertTrue(!p.isOnFire(), "failed to recover after leaving fire");

            h.setBlock(FEET.below(), Blocks.SOUL_SOIL);
            for (var block : List.of(Blocks.SOUL_FIRE, Blocks.CAMPFIRE, Blocks.LAVA_CAULDRON, Blocks.LAVA)) {
                h.setBlock(FEET, block);
                double height = block == Blocks.CAMPFIRE ? 7.0 / 16 : block == Blocks.LAVA_CAULDRON ? 5.0 / 16 : 0;
                p.setPos(center.add(0, height, 0));
                p.igniteForTicks(500);
                burning(h, p, 32, "inside " + block);
                h.setBlock(FEET, Blocks.AIR);
            }
        });
    }
}
