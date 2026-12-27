package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.effect.Concussion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class ConcussionTests {
    private static final BlockPos CENTER = new BlockPos(7, 4, 7);

    private ConcussionTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("concussion_smash", "mid", ConcussionTests::smash);
        catalog.add("concussion_targets", "mid", ConcussionTests::targets);
        catalog.add("concussion_duration", "mid", ConcussionTests::duration);
        catalog.add("concussion_ai_step", "mid", ConcussionTests::aiStep);
        catalog.add("concussion_roar", "mid", ConcussionTests::roar);
    }

    private static Mob spawn(GameTestHelper h, String id, BlockPos pos) {
        var type = BuiltInRegistries.ENTITY_TYPE.stream()
            .filter(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString().equals("minecraft:" + id)).findFirst().orElseThrow();
        return (Mob) h.spawn(type, pos);
    }

    private static boolean paused(Mob mob) {
        return ((Concussion.Staggered) mob).neoenchants$staggered();
    }

    private static void hit(GameTestHelper h, ServerPlayer p, Mob victim, int rank, float fall) {
        ItemStack mace = rank == 0 ? new ItemStack(Items.MACE) : tool(h, Items.MACE, ModEnchantments.CONCUSSION, rank);
        p.setItemInHand(InteractionHand.MAIN_HAND, mace);
        p.setPos(victim.getX(), victim.getY() + 1, victim.getZ() - 1);
        p.fallDistance = fall;
        p.attack(victim);
    }

    private static void smash(GameTestHelper h) {
        withPlayer(h, player -> {
            Mob hostile = spawn(h, "husk", CENTER.east());
            float hp = hostile.getHealth();
            Mob victim = spawn(h, "cow", CENTER);
            hit(h, player, victim, 2, 0);
            h.assertTrue(!paused(hostile), "ground hit staggered");
            victim.discard();
            victim = spawn(h, "cow", CENTER);
            //? if >=26.3 {
            /*victim.setPermanentlyInvulnerable(true);
            *///?} else {
            victim.setInvulnerable(true);
            //?}
            hit(h, player, victim, 2, 3);
            h.assertTrue(!paused(hostile), "failed attack staggered");
            victim.discard();
            victim = spawn(h, "cow", CENTER);
            hit(h, player, victim, 0, 3);
            h.assertTrue(!paused(hostile) && hostile.getDeltaMovement().y > 0, "plain smash changed");
            victim.discard();
            victim = spawn(h, "cow", CENTER);
            hostile.setDeltaMovement(Vec3.ZERO);
            hostile.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            hostile.startUsingItem(InteractionHand.MAIN_HAND);
            h.assertTrue(hostile.isUsingItem(), "bow setup");
            hit(h, player, victim, 1, 3);
            h.assertTrue(paused(hostile) && !hostile.isUsingItem() && !hostile.isNoAi(), "attack not interrupted");
            h.assertTrue(hostile.getHealth() == hp && hostile.getDeltaMovement().y > 0, "extra damage or missing knockback");
        });
    }

    private static void targets(GameTestHelper h) {
        withPlayer(h, player -> {
            Mob victim = spawn(h, "cow", CENTER);
            Mob ally = spawn(h, "husk", CENTER.west());
            Mob neutral = spawn(h, "enderman", CENTER.south());
            Mob boss = spawn(h, "wither", CENTER.north());
            Mob pet = spawn(h, "wolf", CENTER.west(2));
            Mob far = spawn(h, "husk", CENTER.east(4));
            Creeper creeper = (Creeper) spawn(h, "creeper", CENTER.east(3));
            creeper.setSwellDir(1);
            //? if >=1.21.11 {
            /*var slow = MobEffects.SLOWNESS;
            *///?} else {
            var slow = MobEffects.MOVEMENT_SLOWDOWN;
            //?}
            creeper.addEffect(new MobEffectInstance(slow, 500, 4));
            var board = h.getLevel().getScoreboard();
            var team = board.addPlayerTeam("ne_cc_" + player.getId());
            try {
                board.addPlayerToTeam(player.getScoreboardName(), team);
                board.addPlayerToTeam(ally.getScoreboardName(), team);
                hit(h, player, victim, 2, 3);
                h.assertTrue(paused(creeper) && creeper.getSwellDir() < 0, "creeper still priming");
                h.assertTrue(creeper.getEffect(slow).getDuration() == 500 && creeper.getEffect(slow).getAmplifier() == 4, "potion changed");
                h.assertTrue(!paused(victim) && !paused(ally) && !paused(neutral) && !paused(boss)
                    && !paused(pet) && !paused(far), "invalid target staggered");
            } finally {
                board.removePlayerTeam(team);
                boss.discard();
            }
        });
    }

    private static boolean melee(GameTestHelper h, Mob attacker) {
        Mob cow = spawn(h, "cow", CENTER);
        float hp = cow.getHealth();
        //? if >=1.21.11 {
        /*attacker.doHurtTarget(h.getLevel(), cow);
        *///?} else {
        attacker.doHurtTarget(cow);
        //?}
        cow.discard();
        return cow.getHealth() < hp;
    }

    private static Mob stagger(GameTestHelper h, ServerPlayer p, int rank, BlockPos pos) {
        Mob mob = spawn(h, "husk", pos.east());
        Mob victim = spawn(h, "cow", pos);
        hit(h, p, victim, rank, 3);
        victim.discard();
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);
        return mob;
    }

    /** Exercise the real Mob.serverAiStep mixin without relying on the world's entity tick order. */
    private static final class TestMob extends Mob {
        private int steps;

        TestMob(ServerLevel level) {
            //? if >=26.2 {
            /*super(net.minecraft.world.entity.EntityTypes.PIG, level);
            *///?} else {
            super(net.minecraft.world.entity.EntityType.PIG, level);
            //?}
        }

        void runStep() { super.serverAiStep(); }

        //? if >=1.21.2 {
        /*@Override protected void customServerAiStep(ServerLevel level) { steps++; }
        *///?} else {
        @Override protected void customServerAiStep() { steps++; }
        //?}
    }

    private static void aiStep(GameTestHelper h) {
        TestMob mob = new TestMob(h.getLevel());
        mob.runStep();
        h.assertTrue(mob.steps == 1, "control AI step did not run");
        ((Concussion.Staggered) (Mob) mob).neoenchants$staggerUntil(h.getLevel().getGameTime() + 1);
        mob.runStep();
        h.assertTrue(mob.steps == 1, "AI ran during stagger");
        h.runAfterDelay(1, () -> {
            mob.runStep();
            h.assertTrue(mob.steps == 2, "AI did not resume");
            h.succeed();
        });
    }

    /** Event 39 starts vanilla's 40-tick stun followed by a roar with a 10-tick wind-up. */
    private static void roar(GameTestHelper h) {
        for (int trial = 0; trial < 2; trial++) {
            var ravager = (Ravager) spawn(h, "ravager", CENTER);
            ravager.setNoGravity(true);
            ravager.setNoAi(true);
            ravager.handleEntityEvent((byte) 39);
            for (int i = 0; i < 49; i++) {
                ravager.aiStep();
            }
            h.assertTrue(ravager.getRoarTick() == 11, "ravager did not prepare a roar");
            Mob target = spawn(h, "husk", CENTER.east(3));
            target.setDeltaMovement(Vec3.ZERO);
            float health = target.getHealth();
            if (trial == 1) {
                ((Concussion.Staggered) ravager).neoenchants$staggerUntil(h.getLevel().getGameTime() + 10);
            }
            ravager.aiStep();
            h.assertTrue((target.getHealth() < health) == (trial == 0), "incorrect roar damage");
            h.assertTrue((target.getDeltaMovement().x > 0) == (trial == 0), "incorrect roar knockback");
            target.discard();
            ravager.discard();
        }
        h.succeed();
    }

    private static void duration(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h);
        Mob one;
        Mob two;
        try {
            one = stagger(h, player, 1, CENTER.west(4));
            two = stagger(h, player, 2, CENTER.east(4));
            h.assertTrue(paused(one) && paused(two) && !melee(h, one), "melee during stagger");
        } finally {
            removePlayer(player);
        }
        h.runAfterDelay(9, () -> h.assertTrue(paused(one) && paused(two), "expired before 10 ticks"));
        h.runAfterDelay(10, () -> h.assertTrue(!paused(one) && melee(h, one) && paused(two), "level I duration or recovery"));
        h.runAfterDelay(19, () -> h.assertTrue(paused(two) && !melee(h, two), "level II ended early"));
        h.runAfterDelay(20, () -> {
            h.assertTrue(!paused(two) && !two.isNoAi() && melee(h, two), "level II failed to recover");
            h.succeed();
        });
    }
}
