package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.test.PlayerFixtures.Login;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.animal.equine.AbstractHorse;
*///?} else {
import net.minecraft.world.entity.animal.horse.AbstractHorse;
//?}
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

final class BulwarkTests {
    private static final BlockPos CENTER = new BlockPos(7, 6, 7);

    private BulwarkTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("bulwark_blast", "mid", BulwarkTests::blast);
        catalog.add("bulwark_limits", "mid", BulwarkTests::limits);
        catalog.add("bulwark_allies", "mid", BulwarkTests::allies);
        catalog.add("bulwark_range", "mid", BulwarkTests::range);
        catalog.add("bulwark_slopes", "mid", BulwarkTests::slopes);
        catalog.add("bulwark_pets", "mid", BulwarkTests::pets);
    }

    private static Vec3 at(GameTestHelper h) {
        return Vec3.atBottomCenterOf(h.absolutePos(CENTER));
    }

    private static Mob spawn(GameTestHelper h, String id, double side, double behind) {
        var type = BuiltInRegistries.ENTITY_TYPE.stream()
            .filter(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString().equals("minecraft:" + id)).findFirst().orElseThrow();
        Mob mob = (Mob) h.spawn(type, CENTER);
        mob.setPos(at(h).add(side, 0, -behind));
        return mob;
    }

    private static void ready(GameTestHelper h, ServerPlayer player) {
        player.setNoGravity(true);
        player.setPos(at(h));
        // Wait out join protection, as a connected survival player would.
        //? if >=1.21.11 {
        /*player.connection.markClientLoaded();
        *///?} else {
        for (int i = 0; i < 60; i++) {
            player.tick();
        }
        //?}
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setHealth(100);
    }

    private static ItemStack shield(GameTestHelper h, ServerPlayer player, int rank, boolean warm, boolean reverse) {
        ready(h, player);
        var hand = rank == 1 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack shield = rank == 0 ? new ItemStack(Items.SHIELD) : tool(h, Items.SHIELD, ModEnchantments.BULWARK, rank);
        player.setItemInHand(hand, shield);
        player.startUsingItem(hand);
        if (warm) {
            for (int i = 0; i < 6; i++) {
                player.doTick();
            }
        }
        player.setPos(at(h));
        player.setYRot(reverse ? 180 : 0);
        player.setYHeadRot(player.getYRot());
        h.assertTrue(player.isBlocking() == warm, "shield warmup");
        return shield;
    }

    /** Measure real health loss against each target's own post-armor damage, before Bulwark. */
    private static void explode(GameTestHelper h, Map<LivingEntity, Float> expected) {
        explode(h, expected, 3);
    }

    private static void explode(GameTestHelper h, Map<LivingEntity, Float> expected, float power) {
        explode(h, expected, power, at(h).add(0, 0, 2.5));
    }

    private static void explode(GameTestHelper h, Map<LivingEntity, Float> expected, float power, Vec3 center) {
        var damage = new IdentityHashMap<LivingEntity, Float>();
        for (LivingEntity target : expected.keySet()) {
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            target.setHealth(100);
        }
        Consumer<LivingDamageEvent.Pre> record = e -> damage.put(e.getEntity(), e.getNewDamage());
        // Reproduce a blast that visits the sheltered mobs before the shield holder.
        Consumer<ExplosionEvent.Detonate> order = e -> e.getAffectedEntities().sort(
            (a, b) -> Boolean.compare(a instanceof ServerPlayer, b instanceof ServerPlayer));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDamageEvent.Pre.class, record);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ExplosionEvent.Detonate.class, order);
        try {
            h.getLevel().explode(null, h.getLevel().damageSources().badRespawnPointExplosion(center), null,
                center, power, false, Level.ExplosionInteraction.NONE);
        } finally {
            NeoForge.EVENT_BUS.unregister(record);
            NeoForge.EVENT_BUS.unregister(order);
        }
        expected.forEach((entity, scale) -> {
            float baseline = damage.getOrDefault(entity, 0F);
            float actual = 100 - entity.getHealth();
            h.assertTrue(baseline > 0 && Math.abs(actual - baseline * scale) < 0.001F,
                entity + " took " + actual + ", expected " + baseline + " x " + scale);
        });
    }

    private static void blast(GameTestHelper h) {
        int wear = 0;
        for (int rank = 0; rank <= 2; rank++) {
            Mob villager = spawn(h, "villager", 0, 1.5);
            try (var login = new Login(h)) {
                ServerPlayer player = login.player;
                ItemStack shield = shield(h, player, rank, true, false);
                explode(h, Map.of(villager, rank == 0 ? 1F : rank == 1 ? 0.5F : 0.25F));
                if (rank == 0) {
                    wear = shield.getDamageValue();
                }
                h.assertTrue(wear > 0 && shield.getDamageValue() == wear && player.getHealth() == 100, "shield wear or block changed");
                h.assertTrue(villager.getDeltaMovement().z < 0, "blast knockback removed");
            } finally {
                villager.discard();
            }
        }
        h.succeed();
    }

    private static void range(GameTestHelper h) {
        for (int rank : new int[] {2, 3, 4, 255}) {
            int reach = rank == 2 ? 3 : rank == 3 ? 4 : 5;
            Mob edge = spawn(h, "villager", 0, reach);
            Mob outside = spawn(h, "villager", 0, reach + 0.25);
            Mob side = spawn(h, "villager", 1.5, 2);
            try (var login = new Login(h)) {
                shield(h, login.player, rank, true, false);
                // The outermost control must still be hit by the blast, 7.75 blocks from its center.
                explode(h, Map.of(edge, 0.25F, outside, 1F, side, 1F), 4.5F);
            } finally {
                edge.discard();
                outside.discard();
                side.discard();
            }
        }
        h.succeed();
    }

    private static void slopes(GameTestHelper h) {
        for (int up : new int[] {-1, 1}) {
            Mob aligned = spawn(h, "villager", 0, 1);
            Mob flat = spawn(h, "villager", 0, 1);
            aligned.setPos(at(h).add(0, -up, -1));
            try (var login = new Login(h)) {
                ItemStack shield = shield(h, login.player, 2, true, false);
                explode(h, Map.of(aligned, 0.25F, flat, 1F), 3, at(h).add(0, up * 2, 2));
                h.assertTrue(login.player.getHealth() == 100 && shield.getDamageValue() > 0, "sloped blast was not blocked");
            } finally {
                aligned.discard();
                flat.discard();
            }
        }
        h.succeed();
    }

    private static void pets(GameTestHelper h) {
        for (int rank : new int[] {0, 1, 2}) {
            TamableAnimal armored = (TamableAnimal) spawn(h, "wolf", 0, 1);
            TamableAnimal bare = (TamableAnimal) spawn(h, "wolf", 0, 1);
            AbstractHorse horse = (AbstractHorse) spawn(h, "horse", 0, 2);
            AbstractHorse llama = (AbstractHorse) spawn(h, "llama", 0, 2);
            Mob wild = spawn(h, "horse", 0, 2);
            try (var login = new Login(h)) {
                ServerPlayer guard = login.player;
                shield(h, guard, rank, true, false);
                armored.tame(guard);
                bare.tame(guard);
                horse.tameWithName(guard);
                llama.tameWithName(guard);
                ItemStack armor = new ItemStack(Items.WOLF_ARMOR);
                armored.setItemSlot(EquipmentSlot.BODY, armor);
                float before = armored.getHealth();
                float scale = rank == 0 ? 1F : rank == 1 ? 0.5F : 0.25F;
                explode(h, Map.of(bare, scale, horse, scale, llama, scale, wild, 1F));
                int expectedWear = (int) Math.ceil(100 - bare.getHealth());
                h.assertTrue(expectedWear > 0 && armor.getDamageValue() == expectedWear && armored.getHealth() == before,
                    "wolf armor took " + armor.getDamageValue() + " wear, expected " + expectedWear + " at rank " + rank);
                h.assertTrue(armored.getDeltaMovement().z < 0, "armored wolf lost blast knockback");
            } finally {
                armored.discard();
                bare.discard();
                horse.discard();
                llama.discard();
                wild.discard();
            }
        }
        h.succeed();
    }

    private static void limits(GameTestHelper h) {
        for (String scenario : new String[]{"raising", "away", "veto", "break"}) {
            Mob villager = spawn(h, "villager", 0, 1.5);
            try (var login = new Login(h)) {
                ServerPlayer player = login.player;
                Consumer<LivingShieldBlockEvent> veto = e -> {
                    if (e.getEntity() == player && "veto".equals(scenario)) {
                        e.setBlocked(false);
                    }
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingShieldBlockEvent.class, veto);
                try {
                    ItemStack shield = shield(h, player, 2, !"raising".equals(scenario), "away".equals(scenario));
                    boolean breaks = "break".equals(scenario);
                    if (breaks) {
                        shield.setDamageValue(shield.getMaxDamage() - 1);
                    }
                    explode(h, Map.of(villager, breaks ? 0.25F : 1F));
                    h.assertTrue(breaks ? shield.isEmpty() : player.getHealth() < 100 && shield.getDamageValue() == 0,
                        "unexpected shield result for " + scenario);
                } finally {
                    NeoForge.EVENT_BUS.unregister(veto);
                }
            } finally {
                villager.discard();
            }
        }
        h.succeed();
    }

    private static void allies(GameTestHelper h) {
        List<ServerPlayer> allies;
        try (var guest = new Login(h); var main = new Login(h); var off = new Login(h)) {
            ServerPlayer friend = guest.player;
            ServerPlayer first = main.player;
            ServerPlayer second = off.player;
            allies = List.of(friend, first, second);
            ready(h, friend);
            friend.setPos(at(h).add(0, 0, -2));
            shield(h, first, 1, true, false);
            shield(h, second, 2, true, false);
            TamableAnimal pet = (TamableAnimal) spawn(h, "wolf", 0.25, 1.5);
            pet.tame(first);
            explode(h, Map.of(
                friend, 0.25F, pet, 0.25F, spawn(h, "villager", 0, 3), 0.25F,
                spawn(h, "villager", 0, 3.25), 1F, spawn(h, "villager", 1.5, 1), 1F,
                spawn(h, "villager", 0, -1), 1F, spawn(h, "wolf", 0, 1), 1F,
                spawn(h, "husk", 0, 1), 1F));
        }
        for (ServerPlayer player : allies) {
            var channel = (EmbeddedChannel) player.connection.getConnection().channel();
            h.assertTrue(!channel.isOpen() && channel.inboundMessages().isEmpty() && channel.outboundMessages().isEmpty(),
                "test player channel left open or queued packets retained");
        }
        h.succeed();
    }
}
