package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.animal.wolf.Wolf;
*///?} else {
import net.minecraft.world.entity.animal.Wolf;
//?}
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class WolfGuardTests {
    private static final BlockPos OWNER = new BlockPos(2, 2, 7);

    private WolfGuardTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("wolf_heel", "mid", WolfGuardTests::heel);
        catalog.add("wolf_retreat", "mid", WolfGuardTests::retreat);
        catalog.add("wolf_repair", "mid", WolfGuardTests::repair);
        catalog.add("wolf_break", "mid", WolfGuardTests::armorBreak);
    }

    private static Wolf pet(GameTestHelper h, ServerPlayer p) {
        for (int x = 1; x <= 14; x++) {
            for (int z = 5; z <= 9; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(OWNER)));
        //? if >=26.2 {
        /*Wolf wolf = h.spawn(net.minecraft.world.entity.EntityTypes.WOLF, OWNER.east());
        *///?} else {
        Wolf wolf = h.spawn(net.minecraft.world.entity.EntityType.WOLF, OWNER.east());
        //?}
        wolf.setBaby(false);
        wolf.tame(p);
        wolf.setPos(p.position().add(1, 0, 0));
        wolf.setOnGround(true);
        return wolf;
    }

    private static LivingEntity target(GameTestHelper h, ServerPlayer p) {
        //? if >=26.2 {
        /*LivingEntity target = h.spawn(net.minecraft.world.entity.EntityTypes.PIG, OWNER.east(8));
        *///?} else {
        LivingEntity target = h.spawn(net.minecraft.world.entity.EntityType.PIG, OWNER.east(8));
        //?}
        target.setPos(p.position().add(8, 0, 0));
        return target;
    }

    private static void use(ServerPlayer p, Wolf wolf, ItemStack stack) {
        p.setItemInHand(MAIN_HAND, stack);
        //? if >=1.21.11 {
        /*p.interactOn(wolf, MAIN_HAND, wolf.getBoundingBox().getCenter().subtract(wolf.position()));
        *///?} else {
        p.interactOn(wolf, MAIN_HAND);
        //?}
    }

    private static void damage(Wolf wolf, LivingEntity source) {
        //? if >=1.21.11 {
        /*wolf.hurtServer((net.minecraft.server.level.ServerLevel) wolf.level(), wolf.damageSources().mobAttack(source), 1);
        *///?} else {
        wolf.hurt(wolf.damageSources().mobAttack(source), 1);
        //?}
    }

    private static void heel(GameTestHelper h) {
        withPlayer(h, p -> {
            Wolf wolf = pet(h, p);
            LivingEntity enemy = target(h, p);
            use(p, wolf, tool(h, Items.WOLF_ARMOR, ModEnchantments.HEEL, 1));
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == enemy, "Heel blocked combat at exactly eight blocks");
            enemy.setPos(p.position().add(8.01, 0, 0));
            wolf.aiStep();
            h.assertTrue(wolf.getTarget() == null, "continued chasing a fleeing target");
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == null, "reacquired a distant target");
            wolf.setPos(p.position().add(9, 0, 0));
            enemy.setPos(p.position().add(7, 0, 0));
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == null, "wolf outside owner radius started a chase");
        });
    }

    private static void retreat(GameTestHelper h) {
        withPlayer(h, p -> {
            Wolf wolf = pet(h, p);
            LivingEntity enemy = target(h, p);
            ItemStack armor = tool(h, Items.WOLF_ARMOR, ModEnchantments.RETREAT, 1);
            int threshold = armor.getMaxDamage() - armor.getMaxDamage() / 4;
            armor.setDamageValue(threshold - 1);
            use(p, wolf, armor);
            wolf.setPos(p.position().add(6, 0, 0));
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == enemy, "retreated above the threshold");
            damage(wolf, enemy);
            h.assertTrue(wolf.getBodyArmorItem().getDamageValue() == threshold && wolf.getTarget() == null,
                "did not disengage on crossing the threshold");
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == null, "retreating wolf reacquired a target");
            wolf.setOnGround(true);
            wolf.goalSelector.tick();
            h.assertTrue(!wolf.getNavigation().isDone() && p.blockPosition().equals(wolf.getNavigation().getTargetPos()),
                "no return path inside the vanilla follow distance");
            wolf.setOrderedToSit(true);
            wolf.goalSelector.tick();
            h.assertTrue(wolf.isOrderedToSit() && wolf.getNavigation().isDone(), "return ignored a sit order");
        });
    }

    private static void repair(GameTestHelper h) {
        withPlayer(h, p -> {
            Wolf wolf = pet(h, p);
            LivingEntity enemy = target(h, p);
            ItemStack armor = tool(h, Items.WOLF_ARMOR, ModEnchantments.HEEL, 1, ModEnchantments.RETREAT, 1);
            int damage = armor.getMaxDamage() - armor.getMaxDamage() / 4;
            armor.setDamageValue(damage);
            ItemStack expected = armor.copy();
            use(p, wolf, armor);
            h.assertTrue(inv(p, Items.WOLF_ARMOR) == 0 && ItemStack.isSameItemSameComponents(wolf.getBodyArmorItem(), expected),
                "survival equip duplicated or changed armor");
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == null, "Heel overrode Retreat");
            wolf.setOrderedToSit(true);
            wolf.setInSittingPose(true);
            use(p, wolf, new ItemStack(Items.ARMADILLO_SCUTE));
            expected.setDamageValue(damage - expected.getMaxDamage() / 8);
            h.assertTrue(inv(p, Items.ARMADILLO_SCUTE) == 0 && ItemStack.isSameItemSameComponents(wolf.getBodyArmorItem(), expected),
                "scute repair lost enchantments or did not consume one scute");
            wolf.setOrderedToSit(false);
            wolf.setInSittingPose(false);
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == enemy, "repair did not end Retreat");
            wolf.setTarget(null);
            enemy.setPos(p.position().add(10, 0, 0));
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == null, "repair disabled Heel");
            use(p, wolf, new ItemStack(Items.SHEARS));
            h.assertTrue(wolf.getBodyArmorItem().isEmpty() && world(h, Items.WOLF_ARMOR) == 1 && inv(p, Items.WOLF_ARMOR) == 0
                && h.getEntities(Mc.ITEM_ENTITY).stream().anyMatch(e -> ItemStack.isSameItemSameComponents(e.getItem(), expected)),
                "shearing lost, changed or duplicated armor");
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == enemy, "shearing left a restriction behind");
            clearWorld(h);
        });
    }

    private static void armorBreak(GameTestHelper h) {
        withPlayer(h, p -> {
            Wolf wolf = pet(h, p);
            LivingEntity enemy = target(h, p);
            ItemStack armor = tool(h, Items.WOLF_ARMOR, ModEnchantments.RETREAT, 1);
            armor.setDamageValue(armor.getMaxDamage() - 1);
            use(p, wolf, armor);
            wolf.setOrderedToSit(true);
            damage(wolf, enemy);
            h.assertTrue(wolf.isOrderedToSit() && wolf.getBodyArmorItem().isEmpty() && world(h, Items.WOLF_ARMOR) == 0,
                "armor break changed a sit order or returned broken gear");
            wolf.setOrderedToSit(false);
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == null, "breaking armor sent the wolf back into combat");
            ItemStack plain = new ItemStack(Items.WOLF_ARMOR);
            plain.setDamageValue(plain.getMaxDamage() - 1);
            use(p, wolf, plain);
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == enemy, "plain replacement armor still caused Retreat");
            wolf.setTarget(null);
            use(p, wolf, new ItemStack(Items.SHEARS));
            wolf.setTarget(enemy);
            h.assertTrue(wolf.getTarget() == enemy && wolf.getBodyArmorItem().isEmpty()
                && world(h, Items.WOLF_ARMOR) == 1 && inv(p, Items.WOLF_ARMOR) == 0,
                "same-tick replacement and shearing revived Retreat or lost the replacement");
            clearWorld(h);
            for (boolean wait : new boolean[] {false, true}) {
                replacementBreak(h, p, enemy, wait);
            }
        });
    }

    private static void replacementBreak(GameTestHelper h, ServerPlayer p, LivingEntity enemy, boolean wait) {
        Wolf wolf = pet(h, p);
        ItemStack retreat = tool(h, Items.WOLF_ARMOR, ModEnchantments.RETREAT, 1);
        retreat.setDamageValue(retreat.getMaxDamage() - 1);
        use(p, wolf, retreat);
        damage(wolf, enemy);
        h.assertTrue(wolf.getBodyArmorItem().isEmpty(), "Retreat armor did not break");
        // Wait out the first hit's invulnerability while the wolf is still unarmored.
        for (int i = 0; i < 14; i++) { wolf.tick(); }
        wolf.setTarget(enemy);
        h.assertTrue(wolf.getTarget() == null, "broken Retreat did not persist while unarmored");
        wolf.setPos(p.position().add(1, 0, 0));
        ItemStack plain = new ItemStack(Items.WOLF_ARMOR);
        plain.setDamageValue(plain.getMaxDamage() - 1);
        use(p, wolf, plain);
        h.assertTrue(wolf.getBodyArmorItem().is(Items.WOLF_ARMOR), "replacement was not equipped");
        if (wait) { wolf.tick(); }
        damage(wolf, enemy);
        h.assertTrue(wolf.getBodyArmorItem().isEmpty(), "replacement did not break");
        wolf.setTarget(enemy);
        h.assertTrue(wolf.getTarget() == enemy, "plain armor break revived Retreat, intervening AI tick: " + wait);
        wolf.discard();
    }
}
