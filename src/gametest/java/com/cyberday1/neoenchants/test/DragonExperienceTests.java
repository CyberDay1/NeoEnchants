package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.hold;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.assertXpAt;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.Kills;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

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

        void advance() {
            super.tickDeath();
        }

        void hitBy(ServerPlayer player, float damage) {
            var source = damageSources().playerAttack(player);
            //? if >=1.21.2 {
            /*hurt((ServerLevel) level(), head, source, damage);
            *///?} else {
            hurt(head, source, damage);
            //?}
        }
    }

    private static TestDragon restored(GameTestHelper h, TestDragon original) {
        var copy = new TestDragon(h.getLevel());
        //? if >=1.21.9 {
        /*var reporter = net.minecraft.util.ProblemReporter.DISCARDING;
        var registry = h.getLevel().registryAccess();
        var saved = net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, registry);
        original.saveWithoutId(saved);
        copy.load(net.minecraft.world.level.storage.TagValueInput.create(reporter, registry, saved.buildResult()));
        *///?} else {
        copy.load(original.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        //?}
        h.assertTrue(copy.isDeadOrDying() && copy.dragonDeathTime == original.dragonDeathTime
            && copy.getUUID().equals(original.getUUID()), "dying dragon was not restored");
        return copy;
    }

    /** Count actual pickups, including every value in a merged orb. Bypass only the pickup cooldown. */
    private static int collect(GameTestHelper h, ServerPlayer player) {
        Vec3 start = player.position();
        int before = player.totalExperience;
        for (var orb : h.getEntities(Mc.XP_ORB)) {
            player.setPos(orb.position());
            for (int i = 0; i < 16 && !orb.isRemoved(); i++) {
                player.takeXpDelay = 0;
                orb.playerTouch(player);
            }
            h.assertTrue(orb.isRemoved(), "another player could not collect the full dragon award");
        }
        player.setPos(start);
        return player.totalExperience - before;
    }

    /** The first player deals most of the damage. Only the finishing weapon determines rank and routing. */
    static void sharedFight(GameTestHelper h) {
        withPlayer(h, first -> {
            try (var login = new PlayerFixtures.Login(h)) {
                var killer = login.player;
                for (int rank : new int[] {0, 4, 10}) {
                    // An unbound first fight gives the vanilla 12,000 XP schedule without creating an exit portal.
                    //? if >=26 {
                    /*var fight = net.minecraft.world.level.dimension.end.EnderDragonFight.createDefault();
                    *///?} else {
                    var fight = new net.minecraft.world.level.dimension.end.EndDragonFight(h.getLevel(), 0L,
                        net.minecraft.world.level.dimension.end.EndDragonFight.Data.DEFAULT);
                    //?}
                    var dragon = new TestDragon(h.getLevel());
                    dragon.setDragonFight(fight);
                    dragon.setPos(h.absoluteVec(new Vec3(5.5, 2.5, 5.5)));
                    dragon.setHealth(20);
                    first.setPos(h.absoluteVec(new Vec3(3.5, 2.5, 5.5)));
                    killer.setPos(h.absoluteVec(new Vec3(7.5, 2.5, 5.5)));
                    hold(first, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 2, ModEnchantments.INTUITION, rank == 10 ? 4 : 10));
                    hold(killer, rank == 0 ? new ItemStack(Items.IRON_SWORD)
                        : tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 2, ModEnchantments.INTUITION, rank));
                    int firstBefore = first.totalExperience;
                    int killerBefore = killer.totalExperience;
                    dragon.hitBy(first, 16);
                    h.assertTrue(dragon.getHealth() == 4, "the first player did not wound the dragon");
                    // A stronger hit during the damage cooldown deals only the difference.
                    dragon.hitBy(killer, 20);
                    h.assertTrue(dragon.isDeadOrDying() && h.getEntities(Mc.XP_ORB).isEmpty(), "wrong death or early dragon XP");
                    hold(killer, first.getMainHandItem().copy());
                    dragon.dragonDeathTime = 154;
                    int total = switch (rank) { case 0 -> 12000; case 4 -> 24000; default -> 42000; };
                    for (int tick = 155; tick <= 200; tick++) {
                        if (tick == 155 || tick == 156) {
                            dragon = restored(h, dragon);
                            dragon.setDragonFight(fight);
                            killer.setPos(killer.position().add(1, 0, 0));
                        }
                        Vec3 origin = dragon.position();
                        dragon.advance();
                        int expected = tick == 200 ? total * 28 / 100 : tick % 5 == 0 ? total * 8 / 100 : 0;
                        if (expected > 0) {
                            // At tick 200 the final two awards straddle a 0.1-block upward move.
                            assertXpAt(h, rank == 0 ? origin.lerp(dragon.position(), 0.5) : killer.position());
                        }
                        int paid = collect(h, tick == 155 ? first : killer);
                        h.assertTrue(paid == expected, "Intuition " + rank + " paid " + paid + " instead of " + expected + " at tick " + tick);
                    }
                    int shared = first.totalExperience - firstBefore;
                    int remaining = killer.totalExperience - killerBefore;
                    h.assertTrue(shared == total * 8 / 100 && shared + remaining == total && dragon.isRemoved(),
                        "incorrect shared fight payout " + shared + " + " + remaining);
                    LogUtils.getLogger().info("NeoEnchants first dragon, last hit Intuition {}: earlier player collected {}, killer collected {}",
                        rank, shared, remaining);
                }
            } finally {
                h.getEntities(Mc.XP_ORB).forEach(ExperienceOrb::discard);
            }
        });
    }

    /** Save just before the first award, then again after it. The dragon must never replay the first tranche. */
    static void reload(GameTestHelper h) {
        withPlayer(h, other -> {
            var original = new TestDragon(h.getLevel());
            Vec3 origin = h.absoluteVec(new Vec3(2.5, 2.5, 2.5));
            original.setPos(origin);
            original.setHealth(0);
            original.dragonDeathTime = 154;
            other.setPos(h.absoluteVec(new Vec3(7.5, 2.5, 7.5)));
            hold(other, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 2, ModEnchantments.INTUITION, 10));
            try (var login = new PlayerFixtures.Login(h)) {
                var killer = login.player;
                killer.setPos(h.absoluteVec(new Vec3(10.5, 2.5, 10.5)));
                hold(killer, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 2, ModEnchantments.INTUITION, 4));
                Kills.died(original, h.getLevel().damageSources().playerAttack(killer));
                hold(killer, ItemStack.EMPTY);
                TestDragon copy = restored(h, original);
                copy.advance();
                assertXpAt(h, killer.position());
                h.assertTrue(h.getEntities(Mc.XP_ORB).stream().mapToInt(ExperienceOrb::getValue).sum() == 80,
                    "the first restored award lost Intuition");
                h.getEntities(Mc.XP_ORB).forEach(ExperienceOrb::discard);
                TestDragon remaining = restored(h, copy);
                killer.setPos(h.absoluteVec(new Vec3(9.5, 2.5, 10.5)));
                List<Integer> awards = new ArrayList<>();
                Consumer<LivingExperienceDropEvent> read = e -> {
                    if (e.getEntity() == remaining) { awards.add(e.getDroppedExperience()); }
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingExperienceDropEvent.class, read);
                try {
                    for (int tick = 156; tick <= 200; tick++) {
                        remaining.advance();
                        if (tick % 5 == 0) { assertXpAt(h, killer.position()); }
                        else { h.assertTrue(h.getEntities(Mc.XP_ORB).isEmpty(), "replayed an award at tick " + tick); }
                        h.getEntities(Mc.XP_ORB).forEach(ExperienceOrb::discard);
                    }
                    h.assertTrue(awards.equals(List.of(80, 80, 80, 80, 80, 80, 80, 80, 80, 200)),
                        "wrong remaining dragon awards " + awards);
                } finally {
                    NeoForge.EVENT_BUS.unregister(read);
                }
            } finally {
                h.getEntities(Mc.XP_ORB).forEach(ExperienceOrb::discard);
            }
            TestDragon offline = restored(h, original);
            h.assertTrue(Kills.xpPosition(offline, origin).equals(origin) && Kills.xp(offline, 40) == 80,
                "offline killer's award was redirected to the other player or lost Intuition");
        });
    }

    static void savedPolicy(GameTestHelper h) {
        TestDragon original = new TestDragon(h.getLevel());
        original.setHealth(0);
        original.dragonDeathTime = 154;
        original.getPersistentData().putInt("neoenchants:dragon_intuition", 10);
        TestDragon copy = restored(h, original);
        h.assertTrue(Kills.xp(copy, 40) == (GameTestCatalog.restrictedPolicy() ? 80 : 140), "ignored current dragon rank cap");
        Kills.died(copy, h.getLevel().damageSources().generic());
        h.assertTrue(Kills.xp(restored(h, copy), 40) == 40, "reward survived replacement with a plain death");
        h.succeed();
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
