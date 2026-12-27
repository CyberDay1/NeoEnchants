//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

final class MooringTests {
    private static final EntityType<?> GHAST = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace("happy_ghast")).orElseThrow();
    private static final Item HARNESS = BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace("blue_harness")).orElseThrow();

    private MooringTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("mooring_park", "mid", MooringTests::park);
        catalog.add("mooring_passengers", "mid", MooringTests::passengers);
        catalog.add("mooring_release", "mid", MooringTests::release);
        catalog.add("mooring_reload", "mid", MooringTests::reload);
    }

    private static void use(ServerPlayer p, HappyGhast ghast, ItemStack held) {
        p.setItemInHand(MAIN_HAND, held);
        p.interactOn(ghast, MAIN_HAND, ghast.getBoundingBox().getCenter().subtract(ghast.position()));
    }

    private static HappyGhast ride(GameTestHelper h, ServerPlayer p, boolean enchanted) {
        HappyGhast ghast = (HappyGhast) h.spawn(GHAST, new BlockPos(7, 4, 7));
        ghast.setBaby(false);
        ghast.tickCount = 61;
        p.setPos(ghast.position().add(4, 0, 0));
        ItemStack harness = enchanted ? tool(h, HARNESS, ModEnchantments.MOORING, 1) : new ItemStack(HARNESS);
        ItemStack expected = harness.copy();
        use(p, ghast, harness);
        h.assertTrue(inv(p, HARNESS) == 0 && ItemStack.isSameItemSameComponents(ghast.getBodyArmorItem(), expected),
            "survival equip lost or changed the harness");
        use(p, ghast, ItemStack.EMPTY);
        h.assertTrue(ghast.getControllingPassenger() == p, "could not steer the newly equipped ghast");
        return ghast;
    }

    private static void leave(ServerPlayer p, HappyGhast ghast) {
        p.stopRiding();
        // Standing on top would keep even a plain harness still.
        p.setPos(ghast.position().add(4, 0, 0));
    }

    private static void tick(HappyGhast ghast, int count) {
        for (int i = 0; i < count; i++) {
            ghast.tickCount++;
            ghast.tick();
        }
    }

    private static void park(GameTestHelper h) {
        withPlayer(h, p -> {
            HappyGhast ghast = ride(h, p, true);
            Vec3 anchor = ghast.position();
            ghast.setDeltaMovement(0.2, -0.1, 0.1);
            leave(p, ghast);
            tick(ghast, 15);
            ghast.getMoveControl().setWantedPosition(anchor.x + 5, anchor.y, anchor.z, 1);
            ghast.setDeltaMovement(0.1, 0, 0);
            tick(ghast, 10);
            h.assertTrue(ghast.staysStill() && ghast.position().distanceToSqr(anchor) < 1.0E-8,
                "the parked ghast drifted after the dismount timeout");
            use(p, ghast, ItemStack.EMPTY);
            h.assertTrue(ghast.getControllingPassenger() == p && !ghast.staysStill(),
                "remount did not immediately restore steering");
            leave(p, ghast);
        });
    }

    private static void passengers(GameTestHelper h) {
        withPlayer(h, p -> {
            HappyGhast ghast = ride(h, p, true);
            ServerPlayer other = survivalPlayer(h);
            try {
                other.setPos(ghast.position().add(-4, 0, 0));
                use(other, ghast, ItemStack.EMPTY);
                h.assertTrue(ghast.getPassengers().size() == 2, "second rider could not board");
                leave(p, ghast);
                tick(ghast, 15);
                h.assertTrue(ghast.getControllingPassenger() == other, "parked while another rider remained");
                leave(other, ghast);
                tick(ghast, 15);
                h.assertTrue(ghast.staysStill(), "last rider did not park the ghast");
            } finally {
                removePlayer(other);
            }
        });
    }

    private static void release(GameTestHelper h) {
        withPlayer(h, p -> {
            HappyGhast ghast = ride(h, p, true);
            leave(p, ghast);
            tick(ghast, 15);
            use(p, ghast, new ItemStack(Items.SHEARS));
            h.assertTrue(ghast.getBodyArmorItem().isEmpty() && world(h, HARNESS) == 1, "shearing did not return one harness");
            var drop = h.getEntities(Mc.ITEM_ENTITY).stream().filter(e -> e.getItem().is(HARNESS)).findFirst().orElseThrow();
            ItemStack harness = drop.getItem().copy();
            drop.discard();
            use(p, ghast, harness);
            tick(ghast, 15);
            h.assertTrue(!ghast.staysStill() && EnchantmentLimits.itemLevel(h.getLevel(), ModEnchantments.MOORING, ghast.getBodyArmorItem()) == 1,
                "replacing a sheared harness revived a prior mooring");
            use(p, ghast, ItemStack.EMPTY);
            h.assertTrue(ghast.getControllingPassenger() == p, "could not board again");
            leave(p, ghast);
            tick(ghast, 15);
            h.assertTrue(ghast.staysStill(), "replacement did not park on a new dismount");
            ghast.getBodyArmorItem().set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            tick(ghast, 15);
            h.assertTrue(!ghast.staysStill(), "disenchanting a harness failed to release the ghast");
        });
    }

    private static void reload(GameTestHelper h) {
        withPlayer(h, p -> {
            HappyGhast ghast = ride(h, p, true);
            leave(p, ghast);
            tick(ghast, 15);
            Vec3 anchor = ghast.position();
            var registries = h.getLevel().registryAccess();
            var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
            ghast.saveWithoutId(saved);
            ghast.discard();
            HappyGhast restored = (HappyGhast) GHAST.create(h.getLevel(), EntitySpawnReason.LOAD);
            restored.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved.buildResult()));
            h.assertTrue(h.getLevel().addFreshEntity(restored), "reloaded ghast did not spawn");
            tick(restored, 80);
            h.assertTrue(restored.staysStill() && restored.position().distanceToSqr(anchor) < 1.0E-8,
                "lost mooring after vanilla's load grace period");
            restored.discard();
            HappyGhast plain = ride(h, p, false);
            leave(p, plain);
            h.assertTrue(plain.staysStill(), "vanilla dismount timeout removed");
            tick(plain, 15);
            h.assertTrue(!plain.staysStill(), "plain harness stayed parked");
        });
    }
}
*///?}
