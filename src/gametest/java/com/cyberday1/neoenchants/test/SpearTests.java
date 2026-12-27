//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.BRACE;
import static com.cyberday1.neoenchants.common.ModEnchantments.SHORT_GRIP;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.entity.EquipmentSlot.MAINHAND;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

final class SpearTests {
    private SpearTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("spear_short_grip", "mid", SpearTests::shortGrip);
        catalog.add("spear_short_grip_limits", "mid", SpearTests::limits);
        catalog.add("spear_brace", "mid", SpearTests::brace);
        catalog.add("spear_brace_speed", "mid", SpearTests::braceSpeed);
        catalog.add("spear_brace_controls", "mid", SpearTests::controls);
    }

    private static void equip(GameTestHelper h, ServerPlayer p, ItemStack spear) {
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 4))));
        p.setYRot(0);
        p.setYHeadRot(0);
        p.setXRot(0);
        p.setOnGround(true);
        p.setShiftKeyDown(true);
        p.setKnownMovement(Vec3.ZERO);
        p.setItemInHand(MAIN_HAND, spear);
    }

    private static Mob target(GameTestHelper h, ServerPlayer p, String id, double distance) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.stream()
            .filter(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString().equals("minecraft:" + id)).findFirst().orElseThrow();
        Mob mob = (Mob) h.spawn(type, AT);
        mob.setNoAi(true);
        mob.setPos(p.getEyePosition().add(0, -0.4, distance));
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        return mob;
    }

    private static void jab(ServerPlayer p) {
        p.getMainHandItem().get(DataComponents.PIERCING_WEAPON).attack(p, MAINHAND);
    }

    private static void shortGrip(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack spear = tool(h, Items.IRON_SPEAR, SHORT_GRIP, 1, Enchantments.LUNGE, 1);
            equip(h, p, spear);
            Mob far = target(h, p, "zombie", 3.75);
            Mob middle = target(h, p, "zombie", 2.7);
            Mob second = target(h, p, "zombie", 1.6);
            Mob nearest = target(h, p, "zombie", 0.8);
            jab(p);
            h.assertTrue(nearest.getHealth() < 100 && second.getHealth() == 100 && middle.getHealth() == 100 && far.getHealth() == 100,
                "Short Grip must hit only the closest target");
            h.assertTrue(spear.getDamageValue() == 1 && p.cannotAttackWithItem(spear, 0), "wrong short jab wear or cooldown");
            h.assertTrue(p.getDeltaMovement().horizontalDistanceSqr() == 0, "short jab triggered Lunge");
            p.setShiftKeyDown(false);
            jab(p);
            h.assertTrue(middle.getHealth() < 100 && far.getHealth() < 100 && second.getHealth() == 100, "standing piercing changed");
            h.assertTrue(spear.getDamageValue() == 4, "standing Lunge or normal wear suppressed");
        });
    }

    private static void limits(GameTestHelper h) {
        withPlayer(h, p -> {
            equip(h, p, new ItemStack(Items.IRON_SPEAR));
            Mob close = target(h, p, "zombie", 1.55);
            jab(p);
            h.assertTrue(close.getHealth() == 100, "plain spear acquired Short Grip");
            ItemStack spear = tool(h, Items.IRON_SPEAR, SHORT_GRIP, 1, Enchantments.LUNGE, 1);
            p.setItemInHand(MAIN_HAND, spear);
            h.setBlock(new BlockPos(4, 2, 5), Blocks.STONE);
            jab(p);
            h.assertTrue(close.getHealth() == 100 && spear.getDamageValue() == 0, "wall penetration or Lunge on a miss");
            h.setBlock(new BlockPos(4, 2, 5), Blocks.AIR);
            close.discard();
            Mob far = target(h, p, "zombie", 2.5);
            p.setKnownMovement(new Vec3(0, 0, 0.5));
            jab(p);
            h.assertTrue(far.getHealth() == 100 && spear.getDamageValue() == 0, "movement extended short jab beyond two blocks");
        });
    }

    private static Mob incoming(GameTestHelper h, ServerPlayer p, String id) {
        return incoming(h, p, id, 1.25);
    }

    private static Mob incoming(GameTestHelper h, ServerPlayer p, String id, double motion) {
        Mob mob = target(h, p, id, 3.0 + motion);
        // KineticWeapon uses measured displacement over two ticks, independently of current velocity.
        mob.baseTick();
        mob.setPos(mob.position().add(0, 0, -motion));
        mob.baseTick();
        mob.setDeltaMovement(0, 0, -motion);
        return mob;
    }

    private static void charge(ServerPlayer p, int ticks) {
        ItemStack spear = p.getUseItem();
        spear.get(DataComponents.KINETIC_WEAPON).damageEntities(spear, spear.getUseDuration(p) - ticks, p, MAINHAND);
    }

    private static void brace(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack spear = tool(h, Items.IRON_SPEAR, BRACE, 1, SHORT_GRIP, 1);
            equip(h, p, spear);
            p.startUsingItem(MAIN_HAND);
            Mob first = incoming(h, p, "zombie");
            charge(p, 1);
            h.assertTrue(first.getHealth() == 100 && first.getDeltaMovement().z < 0, "Brace bypassed wind-up");
            charge(p, 20);
            h.assertTrue(first.getHealth() < 100 && first.getDeltaMovement().horizontalDistanceSqr() == 0, "failed to stop the first rush");
            first.discard();
            Mob next = incoming(h, p, "zombie");
            charge(p, 21);
            h.assertTrue(next.getHealth() == first.getHealth() && next.getDeltaMovement().z < 0, "additional damage or two stops in one charge");
            h.assertTrue(spear.getDamageValue() == 2, "additional charge hits or wear");
            next.discard();
            p.stopUsingItem();
            p.startUsingItem(MAIN_HAND);
            Mob fresh = incoming(h, p, "zombie");
            charge(p, 20);
            h.assertTrue(fresh.getHealth() < 100 && fresh.getDeltaMovement().horizontalDistanceSqr() == 0, "fresh charge did not rearm Brace");
            p.stopUsingItem();
        });
    }

    // Straddle the iron spear's 4.6 blocks/second relative speed requirement.
    private static void braceSpeed(GameTestHelper h) {
        withPlayer(h, p -> {
            var spear = tool(h, Items.IRON_SPEAR, BRACE, 1);
            equip(h, p, spear);
            p.startUsingItem(MAIN_HAND);
            Mob slow = incoming(h, p, "zombie", 4.0 / 20);
            charge(p, 20);
            h.assertTrue(slow.getHealth() == 100 && slow.getDeltaMovement().z < 0 && spear.getDamageValue() == 0,
                "Brace bypassed the normal speed requirement");
            slow.discard();
            Mob fast = incoming(h, p, "zombie", 6.0 / 20);
            charge(p, 21);
            h.assertTrue(fast.getHealth() < 100 && fast.getDeltaMovement().horizontalDistanceSqr() == 0
                && spear.getDamageValue() == 1, "a slow approach consumed Brace before the rush");
            p.stopUsingItem();
        });
    }

    private static void controls(GameTestHelper h) {
        withPlayer(h, p -> {
            equip(h, p, tool(h, Items.IRON_SPEAR, BRACE, 1));
            p.startUsingItem(MAIN_HAND);
            Mob passive = incoming(h, p, "pig");
            charge(p, 20);
            h.assertTrue(passive.getHealth() < 100 && passive.getDeltaMovement().z < 0, "Brace caught a passive mob");
            passive.discard();
            p.setShiftKeyDown(false);
            Mob standing = incoming(h, p, "zombie");
            charge(p, 21);
            h.assertTrue(standing.getHealth() < 100 && standing.getDeltaMovement().z < 0, "Brace triggered while standing");
            standing.discard();
            p.setShiftKeyDown(true);
            p.setKnownMovement(new Vec3(0.1, 0, 0));
            Mob moving = incoming(h, p, "zombie");
            charge(p, 22);
            h.assertTrue(moving.getHealth() < 100 && moving.getDeltaMovement().z < 0, "Brace triggered while strafing");
            moving.discard();
            p.setKnownMovement(Vec3.ZERO);
            Mob outOfRange = incoming(h, p, "zombie");
            outOfRange.setPos(outOfRange.position().add(0, 0, 3));
            charge(p, 23);
            h.assertTrue(outOfRange.getHealth() == 100 && outOfRange.getDeltaMovement().z < 0, "Brace bypassed reach");
            Mob protectedMob = incoming(h, p, "zombie");
            int[] attempts = {0};
            Consumer<LivingIncomingDamageEvent> veto = event -> {
                if (event.getEntity() == protectedMob) {
                    attempts[0]++;
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingIncomingDamageEvent.class, veto);
            try {
                charge(p, 24);
                h.assertTrue(attempts[0] == 1 && protectedMob.getHealth() == 100 && protectedMob.getDeltaMovement().z < 0,
                    "Brace ignored a damage veto");
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            protectedMob.discard();
            Mob actual = incoming(h, p, "zombie");
            charge(p, 25);
            h.assertTrue(actual.getHealth() < 100 && actual.getDeltaMovement().z == 0, "ineligible target spent Brace");
            p.stopUsingItem();
        });
    }
}
*///?}
