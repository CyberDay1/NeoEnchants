package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.AIRBRAKE;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static net.minecraft.world.entity.EquipmentSlot.CHEST;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class AirbrakeTests {
    private AirbrakeTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("airbrake_glide", "mid", AirbrakeTests::glide);
        catalog.add("airbrake_controls", "mid", AirbrakeTests::controls);
    }

    private static void launch(GameTestHelper h, ServerPlayer p) {
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 10, 4))));
        p.setYRot(0);
        p.setXRot(0);
        p.setOnGround(false);
        p.setShiftKeyDown(true);
        p.setItemSlot(CHEST, tool(h, Items.ELYTRA, AIRBRAKE, 1));
        p.startFallFlying();
        motions(p); // discard login packets
    }

    private static List<Vec3> motions(ServerPlayer p) {
        EmbeddedChannel channel = (EmbeddedChannel) p.connection.getConnection().channel();
        channel.flushOutbound();
        List<Vec3> sent = new ArrayList<>();
        Object message;
        while ((message = channel.readOutbound()) != null) {
            if (message instanceof ClientboundSetEntityMotionPacket packet) {
                //? if >=1.21.11 {
                /*if (packet.id() == p.getId()) sent.add(packet.movement());
                *///?} else {
                if (packet.getId() == p.getId()) {
                    sent.add(new Vec3(packet.getXa(), packet.getYa(), packet.getZa()));
                }
                //?}
            }
        }
        return sent;
    }

    private static void glide(GameTestHelper h) {
        withPlayer(h, p -> {
            launch(h, p);
            p.setDeltaMovement(0.3, -0.2, 1.4);
            double firstSpeed = p.getDeltaMovement().horizontalDistance();
            for (int i = 0; i < 6; i++) {
                p.tickCount++;
                if (i == 3) {
                    p.setItemSlot(CHEST, tool(h, Items.ELYTRA, AIRBRAKE, 2));
                }
                Vec3 start = p.position();
                p.travel(Vec3.ZERO); // real elytra travel, before the client reports its new position
                Vec3 moved = p.position().subtract(start);
                h.assertTrue(moved.y < 0 && moved.horizontalDistance() > 0.1, "expected a descending glide");
                double fall = p.fallDistance;
                p.setDeltaMovement(Vec3.ZERO); // dedicated server velocity can differ from client movement
                p.setKnownMovement(moved);
                p.setKnownMovement(moved); // two movement reports in one server tick
                List<Vec3> sent = motions(p);
                h.assertTrue(sent.size() == 1, "expected one Airbrake packet, got " + sent.size());
                Vec3 next = sent.getFirst();
                double scale = i < 3 ? 0.92 : 0.84;
                h.assertTrue(next.distanceTo(moved.multiply(scale, 1, scale)) < 0.00025, "wrong rank, heading or descent " + next);
                h.assertTrue(p.isFallFlying() && p.fallDistance == fall && p.getKnownMovement().equals(moved), "changed flight state or fall tracking");
                p.setDeltaMovement(next); // apply the velocity packet as the owner does before the next frame
            }
            h.assertTrue(p.getDeltaMovement().horizontalDistance() < firstSpeed * 0.6, "no sustained deceleration");
            p.tickCount++;
            p.setShiftKeyDown(false);
            p.setKnownMovement(p.getDeltaMovement());
            h.assertTrue(motions(p).isEmpty(), "braking continued after release");

            p.setShiftKeyDown(true);
            Vec3 descent = new Vec3(-0.8, -0.3, 0.6);
            for (int rank : new int[] {3, 4, 255}) {
                p.tickCount++;
                p.setItemSlot(CHEST, tool(h, Items.ELYTRA, AIRBRAKE, rank));
                p.setKnownMovement(descent);
                p.setKnownMovement(descent);
                List<Vec3> sent = motions(p);
                double scale = rank == 3 ? 0.80 : 0.76;
                h.assertTrue(sent.size() == 1 && sent.getFirst().distanceTo(descent.multiply(scale, 1, scale)) < 0.00025,
                    "wrong horizontal brake or extra packet at level " + rank);
            }
        });
    }

    private static void controls(GameTestHelper h) {
        withPlayer(h, p -> {
            launch(h, p);
            Vec3 glide = new Vec3(0.6, -0.4, 0.8);
            p.setItemSlot(EquipmentSlot.OFFHAND, p.getItemBySlot(CHEST));
            p.setItemSlot(CHEST, new ItemStack(Items.ELYTRA));
            p.setKnownMovement(glide);
            h.assertTrue(motions(p).isEmpty(), "plain wings or carried enchantment braked");
            ItemStack wings = tool(h, Items.ELYTRA, AIRBRAKE, 2);
            p.setItemSlot(CHEST, wings);
            wings.setDamageValue(wings.getMaxDamage() - 1);
            p.setKnownMovement(glide);
            h.assertTrue(motions(p).isEmpty(), "broken wings braked");
            wings.setDamageValue(0);
            p.setKnownMovement(new Vec3(0, -0.8, 0));
            p.setKnownMovement(new Vec3(0.5, -4.2, 0));
            h.assertTrue(motions(p).isEmpty(), "stationary or steep fall received a velocity correction");
            p.setOnGround(true);
            p.setKnownMovement(glide);
            p.setOnGround(false);
            p.stopFallFlying();
            p.setKnownMovement(glide);
            h.assertTrue(motions(p).isEmpty(), "grounded or ordinary fall braked");
            p.startFallFlying();
            p.setKnownMovement(glide);
            h.assertTrue(motions(p).size() == 1, "ignored valid glide after controls");
        });
    }
}
