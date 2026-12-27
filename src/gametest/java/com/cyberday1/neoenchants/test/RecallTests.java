package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;

import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
*///?} else {
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
//?}
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class RecallTests {
    private RecallTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("recall_flight", "mid", RecallTests::flight);
        catalog.add("recall_controls", "mid", RecallTests::controls);
        catalog.add("recall_sneak_edge", "mid", RecallTests::sneakEdge);
    }

    private static ItemStack both(GameTestHelper h) {
        return tool(h, Items.TRIDENT, Enchantments.LOYALTY, 3, ModEnchantments.RECALL, 1);
    }

    private static void position(GameTestHelper h, ServerPlayer p) {
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 7))));
    }

    private static ThrownTrident launch(GameTestHelper h, ServerPlayer p, ItemStack stack) {
        ThrownTrident t = new ThrownTrident(h.getLevel(), p, stack);
        t.setPos(p.getEyePosition().add(3, 0, 0));
        t.setDeltaMovement(1, 0, 0);
        h.getLevel().addFreshEntity(t);
        return t;
    }

    private static LivingEntity pig(GameTestHelper h, Vec3 pos) {
        //? if >=26.2 {
        /*LivingEntity pig = h.spawn(net.minecraft.world.entity.EntityTypes.PIG, AT);
        *///?} else {
        LivingEntity pig = h.spawn(net.minecraft.world.entity.EntityType.PIG, AT);
        //?}
        pig.setPos(pos.add(0, -0.4, 0));
        return pig;
    }

    /** Real survival throw, switched hand, creatures on both paths, full inventory, then one successful pickup. */
    private static void flight(GameTestHelper h) {
        withPlayer(h, p -> {
            position(h, p);
            ItemStack held = both(h);
            held.setDamageValue(10);
            p.setItemInHand(InteractionHand.MAIN_HAND, held);
            ((TridentItem) Items.TRIDENT).releaseUsing(held, h.getLevel(), p, 0);
            var shots = h.getLevel().getEntitiesOfClass(ThrownTrident.class, p.getBoundingBox().inflate(3));
            h.assertTrue(shots.size() == 1 && inv(p, Items.TRIDENT) == 0, "trident was not thrown");
            ThrownTrident t = shots.getFirst();
            ItemStack thrown = t.getWeaponItem().copy();
            h.assertTrue(thrown.getDamageValue() == 11, "throw wear");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            t.setPos(p.getEyePosition().add(4, 0, 0));
            t.setDeltaMovement(2, 0, 0);
            t.tick();
            LivingEntity ahead = pig(h, t.position().add(1.5, 0, 0));
            LivingEntity behind = pig(h, p.getEyePosition().add(3, 0, 0));
            double x = t.getX();
            p.setShiftKeyDown(true);
            t.tick();
            h.assertTrue(t.isNoPhysics() && t.getX() < x, "outbound motion did not reverse");
            for (int i = 0; i < 30 && t.position().distanceToSqr(p.getEyePosition()) > 1; i++) {
                t.tick();
            }
            h.assertTrue(t.position().distanceToSqr(p.getEyePosition()) <= 1, "trident missed its owner");
            h.assertTrue(ahead.getHealth() == ahead.getMaxHealth() && behind.getHealth() == behind.getMaxHealth(), "recall hurt a bystander");
            for (int i = 0; i < 36; i++) {
                p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            }
            t.playerTouch(p);
            h.assertTrue(!t.isRemoved() && inv(p, Items.TRIDENT) == 0, "full inventory lost the trident");
            p.getInventory().setItem(10, ItemStack.EMPTY);
            t.playerTouch(p);
            h.assertTrue(t.isRemoved() && inv(p, Items.TRIDENT) == 1 && world(h, Items.TRIDENT) == 0
                && ItemStack.isSameItemSameComponents(p.getInventory().getItem(10), thrown), "wrong number or contents of returned tridents");
        });
    }

    private static void controls(GameTestHelper h) {
        withPlayer(h, p -> {
            position(h, p);
            p.setItemInHand(InteractionHand.MAIN_HAND, both(h));
            ThrownTrident normal = launch(h, p, tool(h, Items.TRIDENT, Enchantments.LOYALTY, 3));
            ThrownTrident alone = launch(h, p, tool(h, Items.TRIDENT, ModEnchantments.RECALL, 1));
            ThrownTrident blocked = launch(h, p, both(h));
            blocked.pickup = AbstractArrow.Pickup.DISALLOWED;
            p.setShiftKeyDown(true);
            normal.tick();
            alone.tick();
            blocked.tick();
            h.assertTrue(!normal.isNoPhysics() && !alone.isNoPhysics() && !blocked.isNoPhysics(), "recalled an ineligible throw");
            alone.discard();
            blocked.discard();
            h.setBlock(new BlockPos(8, 3, 7), Blocks.STONE);
            for (int i = 0; i < 12 && !normal.isNoPhysics(); i++) {
                normal.tick();
            }
            h.assertTrue(normal.isNoPhysics(), "ordinary Loyalty did not return after hitting a block");
            normal.discard();
        });
    }

    private static void sneakEdge(GameTestHelper h) {
        withPlayer(h, owner -> {
            position(h, owner);
            ServerPlayer other = survivalPlayer(h);
            try {
                owner.setShiftKeyDown(true);
                ThrownTrident t = launch(h, owner, both(h));
                t.tick();
                h.assertTrue(!t.isNoPhysics(), "throwing while crouched immediately recalled");
                owner.setShiftKeyDown(false);
                other.setShiftKeyDown(true);
                t.tick();
                h.assertTrue(!t.isNoPhysics(), "wrong player recalled");
                owner.setShiftKeyDown(true);
                t.tick();
                h.assertTrue(t.isNoPhysics(), "a fresh press after release did not recall");
                t.playerTouch(other);
                h.assertTrue(!t.isRemoved() && inv(other, Items.TRIDENT) == 0, "wrong player picked it up");
                t.discard();
            } finally {
                removePlayer(other);
            }
        });
    }
}
