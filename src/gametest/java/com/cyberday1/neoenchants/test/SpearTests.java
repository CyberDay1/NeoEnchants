//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.BRACE;
import static com.cyberday1.neoenchants.common.ModEnchantments.ENDER_PULL;
import static com.cyberday1.neoenchants.common.ModEnchantments.INTUITION;
import static com.cyberday1.neoenchants.common.ModEnchantments.PRESERVATION;
import static com.cyberday1.neoenchants.common.ModEnchantments.SHORT_GRIP;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;
import static net.minecraft.world.entity.EquipmentSlot.MAINHAND;
import static net.minecraft.world.entity.EquipmentSlot.OFFHAND;

import com.cyberday1.neoenchants.common.Kills;
import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

final class SpearTests {
    private SpearTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("spear_short_grip", "mid", SpearTests::shortGrip);
        catalog.add("spear_short_grip_limits", "mid", SpearTests::limits);
        catalog.add("spear_short_grip_boundary", "mid", SpearTests::jabBoundary);
        catalog.add("spear_brace", "mid", SpearTests::brace);
        catalog.add("spear_brace_speed", "mid", SpearTests::braceSpeed);
        catalog.add("spear_brace_controls", "mid", SpearTests::controls);
        catalog.add("spear_brace_resistance", "mid", SpearTests::braceResistance);
        catalog.add("spear_brace_pursuit", "mid", SpearTests::bracePursuit);
        catalog.add("spear_charge_rewards", "mid", SpearTests::chargeRewards);
        catalog.add("spear_charge_preservation", "mid", SpearTests::chargePreservation);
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

    // Measure contact with the front face, not the mob's center. Forward motion extends the vanilla ray.
    private static void jabBoundary(GameTestHelper h) {
        withPlayer(h, p -> {
            for (double speed : new double[] {0, 0.5}) {
                for (double distance : new double[] {2 - 1.0 / 1024, 2, 2 + 1.0 / 1024}) {
                    ItemStack spear = tool(h, Items.IRON_SPEAR, SHORT_GRIP, 1);
                    equip(h, p, spear);
                    p.setKnownMovement(new Vec3(0, 0, speed));
                    Mob mob = target(h, p, "zombie", distance);
                    mob.setPos(mob.position().add(0, 0, mob.getBbWidth() / 2.0));
                    h.assertTrue(mob.getBoundingBox().minZ - p.getEyePosition().z == distance, "incorrect jab fixture");
                    jab(p);
                    boolean hit = distance < 2;
                    h.assertTrue((mob.getHealth() < 100) == hit && spear.getDamageValue() == (hit ? 1 : 0),
                        "jab at " + distance + " blocks with forward motion " + speed);
                    mob.discard();
                }
            }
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

    // Drive the normal use tick, including its choice of slot, and swap out the spear inside the damage event.
    private static void chargeRewards(GameTestHelper h) {
        withPlayer(h, p -> {
            for (var hand : List.of(MAIN_HAND, OFF_HAND)) {
                for (boolean enchanted : List.of(false, true)) {
                    var spear = enchanted ? tool(h, Items.IRON_SPEAR, INTUITION, 4, ENDER_PULL, 2) : new ItemStack(Items.IRON_SPEAR);
                    var pick = enchanted ? new ItemStack(Items.IRON_PICKAXE) : tool(h, Items.IRON_PICKAXE, INTUITION, 4, ENDER_PULL, 2);
                    equip(h, p, hand == MAIN_HAND ? spear : pick);
                    p.setItemInHand(OFF_HAND, hand == MAIN_HAND ? pick : spear);
                    p.startUsingItem(hand);
                    h.assertTrue(p.getUseItem() == spear, "wrong spear in use");
                    Mob victim = incoming(h, p, "zombie");
                    victim.setHealth(1);
                    int before = EnchantmentFixtures.inv(p, Items.DIAMOND);
                    var replacement = pick.copy();
                    Consumer<LivingIncomingDamageEvent> swap = event -> {
                        if (event.getEntity() == victim) {
                            h.assertTrue(event.getSource().getWeaponItem() == spear, "damage resolved against the other hand");
                            p.setItemInHand(hand, replacement);
                        }
                    };
                    Consumer<LivingDropsEvent> drops = event -> {
                        if (event.getEntity() == victim) {
                            event.getDrops().clear();
                            event.getDrops().add(new ItemEntity(h.getLevel(), victim.getX(), victim.getY(), victim.getZ(),
                                new ItemStack(Items.DIAMOND)));
                        }
                    };
                    NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, swap);
                    NeoForge.EVENT_BUS.addListener(LivingDropsEvent.class, drops);
                    try {
                        spear.onUseTick(h.getLevel(), p, spear.getUseDuration(p) - 20);
                        h.assertTrue(victim.isDeadOrDying() && spear.getDamageValue() == 1 && pick.getDamageValue() == 0
                            && p.getItemInHand(hand) == replacement && replacement.getDamageValue() == 0, "charge wear in " + hand);
                        h.assertTrue(Kills.xp(victim, 10) == (enchanted ? 20 : 10)
                            && Kills.xpPosition(victim, victim.position()).equals(enchanted ? p.position() : victim.position())
                            && EnchantmentFixtures.inv(p, Items.DIAMOND) - before == (enchanted ? 1 : 0)
                            && EnchantmentFixtures.world(h, Items.DIAMOND) == (enchanted ? 0 : 1), "wrong charge rewards in " + hand);
                        h.assertTrue(p.getWeaponItem() == p.getMainHandItem(), "charge context leaked");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(swap);
                        NeoForge.EVENT_BUS.unregister(drops);
                        p.stopUsingItem();
                        victim.discard();
                        EnchantmentFixtures.clearWorld(h);
                    }
                }
            }
        });
    }

    private static void chargePreservation(GameTestHelper h) {
        withPlayer(h, p -> {
            for (var slot : List.of(MAINHAND, OFFHAND)) {
                var spear = tool(h, Items.IRON_SPEAR, PRESERVATION, 1);
                var pick = tool(h, Items.IRON_PICKAXE, PRESERVATION, 1);
                spear.setDamageValue(spear.getMaxDamage() - 2);
                pick.setDamageValue(pick.getMaxDamage() - 1);
                equip(h, p, slot == MAINHAND ? spear : pick);
                p.setItemInHand(OFF_HAND, slot == MAINHAND ? pick : spear);
                var first = incoming(h, p, "zombie");
                h.assertTrue(p.stabAttack(slot, first, 10, true, false, false) && first.getHealth() < 100
                    && spear.getDamageValue() == spear.getMaxDamage() - 1, "unrelated worn item blocked charge");
                first.discard();
                var next = incoming(h, p, "zombie");
                h.assertTrue(!p.stabAttack(slot, next, 10, true, false, false) && next.getHealth() == 100
                    && !spear.isEmpty() && !pick.isEmpty(), "worn spear struck again");
                next.discard();
            }
        });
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

    // Compare the same rush with a plain spear, including a fully resistant Warden and an actual boss.
    private static void braceResistance(GameTestHelper h) {
        withPlayer(h, p -> {
            for (String id : List.of("ravager", "warden", "wither")) {
                float controlHealth = 0;
                double controlVertical = 0;
                for (boolean braced : List.of(false, true)) {
                    var spear = braced ? tool(h, Items.IRON_SPEAR, BRACE, 1) : new ItemStack(Items.IRON_SPEAR);
                    equip(h, p, spear);
                    p.startUsingItem(MAIN_HAND);
                    Mob mob = incoming(h, p, id);
                    try {
                        double resistance = mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                        h.assertTrue(id.equals("wither") || resistance >= (id.equals("warden") ? 1.0 : 0.75),
                            "unexpected knockback resistance on " + id);
                        mob.setDeltaMovement(0.1, 0.2, -1.25);
                        charge(p, 20);
                        Vec3 velocity = mob.getDeltaMovement();
                        h.assertTrue(mob.getHealth() < 100 && spear.getDamageValue() == 1, "charge failed against " + id);
                        if (!braced) {
                            h.assertTrue(velocity.z < 0, "plain spear stopped " + id);
                            controlHealth = mob.getHealth();
                            controlVertical = velocity.y;
                        } else {
                            h.assertTrue(velocity.horizontalDistanceSqr() == 0 && velocity.y == controlVertical
                                && mob.getHealth() == controlHealth, "Brace changed damage, vertical motion or failed to stop " + id);
                            LogUtils.getLogger().info("NeoEnchants Brace stopped {} at resistance {}, damage {}, vertical velocity {}",
                                id, resistance, 100 - controlHealth, velocity.y);
                        }
                    } finally {
                        p.stopUsingItem();
                        mob.discard();
                    }
                }
            }
        });
    }

    // The vanilla melee goal checks the level clock before starting. Even a single filtered test needs 20 ticks.
    private static void bracePursuit(GameTestHelper h) {
        h.runAfterDelay(21, () -> withPlayer(h, p -> {
            for (int x = 2; x <= 7; x++) {
                for (int z = 1; z <= 11; z++) {
                    h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                }
            }
            equip(h, p, tool(h, Items.IRON_SPEAR, BRACE, 1));
            p.setPos(p.position().add(0, 1, 0));
            p.setOnGround(true);
            p.startUsingItem(MAIN_HAND);
            Mob ravager = incoming(h, p, "ravager", 0.35);
            try {
                ravager.setPos(p.position().add(0, 0, 3));
                ravager.setOnGround(true);
                ravager.setYRot(180);
                ravager.setNoAi(false);
                ravager.setTarget(p);
                var path = ravager.getNavigation();
                h.assertTrue(path.moveTo(p, 1.0) && !path.isDone(), "ravager did not start pursuit");
                charge(p, 20);
                h.assertTrue(ravager.getHealth() < 100 && ravager.getDeltaMovement().horizontalDistanceSqr() == 0
                    && path.isDone() && ravager.getTarget() == p, "Brace failed to interrupt only the current rush");
                double stoppedAt = ravager.getZ();
                int ticks = 0;
                // Drive the mob's real AI without giving it another target or issuing a second movement order.
                while (ticks < 10 && ravager.getZ() >= stoppedAt - 0.01) {
                    ravager.tick();
                    ticks++;
                }
                h.assertTrue(ravager.getTarget() == p && !path.isDone() && ravager.getZ() < stoppedAt - 0.01,
                    "ravager could not resume pursuit after Brace");
                LogUtils.getLogger().info("NeoEnchants Brace: ravager resumed pursuit after {} AI ticks", ticks);
            } finally {
                p.stopUsingItem();
                ravager.discard();
            }
        }));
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
