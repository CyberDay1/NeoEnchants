package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.PRESERVATION;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.holder;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.pig;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

final class PreservationTests {
    private PreservationTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("preservation_wear", "empty", PreservationTests::wear);
        catalog.add("preservation_mining_repair", "empty", PreservationTests::miningRepair);
        catalog.add("preservation_attacks", "empty", PreservationTests::attacks);
        catalog.add("preservation_interactions", "empty", PreservationTests::interactions);
        catalog.add("preservation_projectiles", "empty", PreservationTests::projectiles);
    }

    private static ItemStack worn(GameTestHelper h, Item item, int left) {
        ItemStack stack = tool(h, item, PRESERVATION, 1);
        stack.setDamageValue(stack.getMaxDamage() - left);
        return stack;
    }

    private static int left(ItemStack stack) {
        return stack.isEmpty() ? 0 : stack.getMaxDamage() - stack.getDamageValue();
    }

    private static void wear(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack axe = worn(h, Items.IRON_AXE, 5);
            p.setItemInHand(MAIN_HAND, axe);
            axe.hurtAndBreak(2, p, EquipmentSlot.MAINHAND);
            h.assertTrue(left(axe) == 3, "normal wear changed");
            axe.hurtAndBreak(6, p, EquipmentSlot.MAINHAND);
            h.assertTrue(left(axe) == 1, "multi-point wear broke the axe");
            axe.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            h.assertTrue(left(axe) == 1, "last point spent");
            ItemStack plain = new ItemStack(Items.IRON_AXE);
            plain.setDamageValue(plain.getMaxDamage() - 1);
            p.setItemInHand(MAIN_HAND, plain);
            plain.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            h.assertTrue(plain.isEmpty(), "plain axe preserved");
        });
    }

    private static void miningRepair(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack pick = worn(h, Items.IRON_PICKAXE, 2);
            pick.enchant(holder(h, ModEnchantments.VEIN_MINE), 1);
            pick.enchant(holder(h, Enchantments.MENDING), 1);
            h.setBlock(AT, Blocks.IRON_ORE);
            h.setBlock(AT.east(), Blocks.IRON_ORE);
            breakExisting(h, p, AT, pick, null);
            BlockPos next = h.absolutePos(AT.east());
            h.assertTrue(left(pick) == 1 && h.getBlockState(AT).isAir() && h.getBlockState(AT.east()).is(Blocks.IRON_ORE), "last paid break");
            h.assertTrue(!p.gameMode.destroyBlock(next) && h.getBlockState(AT.east()).is(Blocks.IRON_ORE), "worn pick still mined");

            AnvilMenu anvil = new AnvilMenu(1, p.getInventory());
            anvil.getSlot(0).set(pick.copy());
            anvil.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
            ItemStack repaired = anvil.getSlot(2).getItem();
            h.assertTrue(left(repaired) > 1 && EnchantmentLimits.itemLevel(h.getLevel(), PRESERVATION, repaired) == 1, "anvil repair failed");
            new ExperienceOrb(h.getLevel(), p.getX(), p.getY(), p.getZ(), 2).playerTouch(p);
            h.assertTrue(left(pick) > 1 && p.gameMode.destroyBlock(next) && h.getBlockState(AT.east()).isAir(), "Mending did not reactivate pick");
            h.assertTrue(world(h, Items.RAW_IRON) == 2, "denied break affected drops");
            clearWorld(h);

            p.setGameMode(GameType.CREATIVE);
            p.setItemInHand(MAIN_HAND, worn(h, Items.IRON_PICKAXE, 1));
            h.setBlock(AT, Blocks.STONE);
            h.assertTrue(p.gameMode.destroyBlock(h.absolutePos(AT)) && h.getBlockState(AT).isAir(), "creative mining blocked");
        });
    }

    private static void attacks(GameTestHelper h) {
        withPlayer(h, p -> {
            LivingEntity target = pig(h);
            float before = target.getHealth();
            //? if >=1.21.11 {
            /*p.setItemInHand(MAIN_HAND, worn(h, Items.IRON_SPEAR, 1));
            h.assertTrue(!p.stabAttack(EquipmentSlot.MAINHAND, target, 3, true, false, false), "worn spear stabbed");
            *///?}
            ItemStack sword = worn(h, Items.IRON_SWORD, 1);
            p.setItemInHand(MAIN_HAND, sword);
            p.attack(target);
            h.assertTrue(target.getHealth() == before, "worn weapon hit");
            sword.setDamageValue(sword.getMaxDamage() - 2);
            p.setItemInHand(OFF_HAND, worn(h, Items.IRON_AXE, 1));
            p.attack(target);
            h.assertTrue(target.getHealth() < before && left(sword) == 1, "repaired sword or unrelated offhand blocked attack");
            target.discard();
        });
    }

    private static void useOn(GameTestHelper h, ServerPlayer p, InteractionHand hand) {
        BlockPos pos = h.absolutePos(AT);
        p.gameMode.useItemOn(p, h.getLevel(), p.getItemInHand(hand), hand, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void interactions(GameTestHelper h) {
        withPlayer(h, p -> {
            h.setBlock(AT, Blocks.DIRT);
            ItemStack hoe = worn(h, Items.IRON_HOE, 1);
            hoe.enchant(holder(h, ModEnchantments.CULTIVATOR), 1);
            p.setItemInHand(OFF_HAND, hoe);
            useOn(h, p, OFF_HAND);
            h.assertTrue(h.getBlockState(AT).is(Blocks.DIRT), "worn hoe tilled");
            p.setItemInHand(MAIN_HAND, worn(h, Items.IRON_AXE, 1));
            h.setBlock(AT, Blocks.OAK_LOG);
            useOn(h, p, MAIN_HAND);
            h.assertTrue(h.getBlockState(AT).is(Blocks.OAK_LOG), "worn axe stripped wood");
            h.setBlock(AT, Blocks.OAK_TRAPDOOR);
            useOn(h, p, MAIN_HAND);
            h.assertTrue(h.getBlockState(AT).getValue(BlockStateProperties.OPEN), "trapdoor use blocked");
            h.setBlock(AT, Blocks.DIRT);
            p.setItemInHand(OFF_HAND, new ItemStack(Items.IRON_HOE));
            useOn(h, p, OFF_HAND);
            h.assertTrue(h.getBlockState(AT).is(Blocks.FARMLAND), "worn main hand blocked offhand tilling");
        });
    }

    private static void projectiles(GameTestHelper h) {
        withPlayer(h, p -> {
            p.setItemInHand(MAIN_HAND, new ItemStack(Items.ARROW));
            ItemStack bow = worn(h, Items.BOW, 1);
            p.setItemInHand(OFF_HAND, bow);
            p.gameMode.useItem(p, h.getLevel(), bow, OFF_HAND);
            h.assertTrue(!p.isUsingItem(), "worn bow drew an arrow");
            bow.setDamageValue(0);
            p.gameMode.useItem(p, h.getLevel(), bow, OFF_HAND);
            h.assertTrue(p.isUsingItem(), "repaired bow would not draw");
            bow.setDamageValue(bow.getMaxDamage() - 1);
            h.assertTrue(EventHooks.onItemUseTick(p, bow, p.getUseItemRemainingTicks()) < 0 && !p.isUsingItem(), "worn bow stayed in use");

            ItemStack crossbow = worn(h, Items.CROSSBOW, 1);
            //? if >=26 {
            /*var rocket = new net.minecraft.world.item.ItemStackTemplate(Items.FIREWORK_ROCKET);
            *///?} else {
            var rocket = new ItemStack(Items.FIREWORK_ROCKET);
            //?}
            crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(rocket));
            p.setItemInHand(OFF_HAND, crossbow);
            p.gameMode.useItem(p, h.getLevel(), crossbow, OFF_HAND);
            h.assertTrue(CrossbowItem.isCharged(crossbow), "worn crossbow discharged");
            crossbow.setDamageValue(crossbow.getMaxDamage() - 2);
            p.gameMode.useItem(p, h.getLevel(), crossbow, OFF_HAND);
            h.assertTrue(!CrossbowItem.isCharged(crossbow) && left(crossbow) == 1, "rocket failed or destroyed the crossbow");
            h.getLevel().getEntitiesOfClass(FireworkRocketEntity.class, p.getBoundingBox().inflate(2), e -> e.getOwner() == p)
                .forEach(FireworkRocketEntity::discard);
        });
    }
}
