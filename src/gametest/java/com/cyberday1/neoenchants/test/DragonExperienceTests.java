package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.hold;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.assertXpAt;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.Kills;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Exercise the vanilla death tick and its XP mixin without adding a dragon to the level. */
final class DragonExperienceTests {
    private DragonExperienceTests() {}

    private static final class TestDragon extends EnderDragon {
        TestDragon(ServerLevel level) {
            //? if >=26.2 {
            /*super(net.minecraft.world.entity.EntityTypes.ENDER_DRAGON, level);
            *///?} else {
            super(net.minecraft.world.entity.EntityType.ENDER_DRAGON, level);
            //?}
        }

        void firstAward() {
            // Tick 155 pays 8% of 500 XP outside an End fight. Stop before particles and the final death event.
            dragonDeathTime = 154;
            super.tickDeath();
        }
    }

    static void award(GameTestHelper h) {
        withPlayer(h, player -> {
            Vec3 origin = h.absoluteVec(new Vec3(2.5, 2.5, 2.5));
            Vec3 destination = h.absoluteVec(new Vec3(10.5, 2.5, 10.5));
            player.setPos(destination.x, destination.y, destination.z);
            for (int rank = 1; rank <= 2; rank++) {
                var dragon = new TestDragon(h.getLevel());
                dragon.setPos(origin.x, origin.y, origin.z);
                hold(player, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, rank, ModEnchantments.INTUITION, 4));
                Kills.died(dragon, h.getLevel().damageSources().playerAttack(player));
                hold(player, ItemStack.EMPTY);
                try {
                    dragon.firstAward();
                    assertXpAt(h, rank == 2 ? destination : origin);
                    int xp = h.getEntities(Mc.XP_ORB).stream().mapToInt(ExperienceOrb::getValue).sum();
                    h.assertTrue(xp == 80, "Intuition IV should double a 40 XP dragon award, got " + xp);
                } finally {
                    h.getEntities(Mc.XP_ORB).forEach(ExperienceOrb::discard);
                    Kills.died(dragon, h.getLevel().damageSources().generic());
                }
            }
        });
    }
}
