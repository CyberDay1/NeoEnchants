package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.fakePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.hold;
import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.assertXpAt;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.holder;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.pig;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;

import com.cyberday1.neoenchants.common.Kills;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.mixin.ItemEntityAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
//? if >=1.21.11 {
/*import net.minecraft.util.TriState;
*///?} else {
import net.neoforged.neoforge.common.util.TriState;
//?}

/** Intuition and Ender-Pull on mob kills. A stand-in mod sets every victim's drops to 3 diamonds and its XP. */
final class KillTests {
    private KillTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("kill_supported_items", "empty", KillTests::supportedItems);
        catalog.add("kill_reserved_drops", "empty", KillTests::reservedDrops);
        catalog.add("kill_claimed_drops", "empty", KillTests::claimedDrops);
        catalog.add("kill_pickup_departure", "empty", KillTests::pickupDeparture);
        catalog.add("kill_pickup_changes", "empty", KillTests::pickupChanges);
        catalog.add("kill_riptide", "empty", KillTests::riptide);
        catalog.add("kill_final_drops", "empty", KillTests::finalDrops);
        catalog.add("kill_melee", "empty", KillTests::melee);
        catalog.add("kill_projectiles", "empty", KillTests::projectiles);
        catalog.add("kill_pull_xp", "mid", KillTests::pullXp);
        catalog.add("kill_delayed_rewards", "mid", KillTests::delayedRewards);
        catalog.add("kill_dragon_experience", "mid", DragonExperienceTests::award);
        catalog.add("kill_dragon_reload", "mid", DragonExperienceTests::reload);
        catalog.add("kill_dragon_shared_fight", "mid", DragonExperienceTests::sharedFight);
        catalog.add("policy_saved_dragon", "mid", DragonExperienceTests::savedPolicy);
        catalog.add("kill_rockets_and_thorns", "empty", KillTests::rocketsAndThorns);
        catalog.add("policy_saved_rocket", "empty", KillTests::savedRocket);
        catalog.add("kill_overflow_and_cancel", "empty", KillTests::overflowAndCancel);
        catalog.add("kill_not_players", "empty", KillTests::notPlayers);
    }

    static void supportedItems(GameTestHelper h) {
        List<Item> yes = new ArrayList<>(List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.TRIDENT, Items.MACE, Items.BOW, Items.CROSSBOW,
            Items.IRON_PICKAXE, Items.IRON_SHOVEL, Items.IRON_HOE));
        //? if >=1.21.11 {
        /*yes.add(Items.IRON_SPEAR);
        *///?}
        for (var key : List.of(ModEnchantments.INTUITION, ModEnchantments.ENDER_PULL, ModEnchantments.PRESERVATION)) {
            for (Item i : yes) {
                h.assertTrue(holder(h, key).value().canEnchant(new ItemStack(i)), key + " not on " + i);
            }
            for (Item i : List.of(Items.STICK, Items.FISHING_ROD, Items.IRON_HELMET)) {
                h.assertTrue(!holder(h, key).value().canEnchant(new ItemStack(i)), key + " on " + i);
            }
        }
        for (Item i : List.of(Items.TURTLE_HELMET, Items.DIAMOND_HELMET)) {
            h.assertTrue(holder(h, ModEnchantments.CAVESIGHT).value().canEnchant(new ItemStack(i)), "Cavesight not on " + i);
        }
        for (Item i : List.of(Items.IRON_CHESTPLATE, Items.IRON_PICKAXE)) {
            h.assertTrue(!holder(h, ModEnchantments.CAVESIGHT).value().canEnchant(new ItemStack(i)), "Cavesight on " + i);
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- helpers

    /** What one kill gave: XP after every handler, diamonds taken and left in the world. */
    private record Loot(int xp, int inv, int ground) {}

    private static boolean cancelDrops;

    private static Loot kill(GameTestHelper h, ServerPlayer p, LivingEntity victim, DamageSource source, int xp) {
        return kill(h, p, victim, source, xp, null);
    }

    private static Loot kill(GameTestHelper h, ServerPlayer p, LivingEntity victim, DamageSource source, int xp, Vec3 expected) {
        clearWorld(h);
        int before = inv(p, Items.DIAMOND);
        int[] got = {-1};
        Consumer<LivingDropsEvent> loot = e -> {
            if (e.getEntity() != victim) { return; }
            e.getDrops().clear();
            e.getDrops().add(new ItemEntity(h.getLevel(), victim.getX(), victim.getY(), victim.getZ(), new ItemStack(Items.DIAMOND, 3)));
            if (cancelDrops) {
                e.setCanceled(true);
            }
        };
        Consumer<LivingExperienceDropEvent> set = e -> {
            if (e.getEntity() == victim) {
                e.setDroppedExperience(xp);
            }
        };
        Consumer<LivingExperienceDropEvent> read = e -> {
            if (e.getEntity() == victim) {
                got[0] = e.getDroppedExperience();
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDropsEvent.class, loot);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingExperienceDropEvent.class, set);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingExperienceDropEvent.class, read); // after ours
        try {
            if (victim instanceof ServerPlayer) {
                victim.die(source); // still spawn-protected
            }
            //? if >=1.21.2 {
            /*else victim.hurtServer(h.getLevel(), source, 1000);
            *///?} else {
            else {
                victim.hurt(source, 1000);
            }
            //?}
        } finally {
            NeoForge.EVENT_BUS.unregister(loot);
            NeoForge.EVENT_BUS.unregister(set);
            NeoForge.EVENT_BUS.unregister(read);
        }
        h.assertTrue(victim.isDeadOrDying() || victim instanceof ServerPlayer, "victim survived");
        Loot out = new Loot(got[0], inv(p, Items.DIAMOND) - before, world(h, Items.DIAMOND));
        if (expected != null) {
            assertXpAt(h, expected);
        }
        clearWorld(h);
        return out;
    }

    private static void is(GameTestHelper h, String what, Loot loot, int xp, int inv, int ground) {
        h.assertTrue(loot.equals(new Loot(xp, inv, ground)), what + ": " + loot);
    }

    private static ItemStack both(GameTestHelper h, Item item) {
        return tool(h, item, ModEnchantments.INTUITION, 4, ModEnchantments.ENDER_PULL, 1);
    }

    private static DamageSource melee(GameTestHelper h, ServerPlayer p) {
        return h.getLevel().damageSources().playerAttack(p);
    }

    // ---------------------------------------------------------------- tests

    static void pullXp(GameTestHelper h) {
        withPlayer(h, p -> {
            Vec3 at = Vec3.atCenterOf(h.absolutePos(new BlockPos(10, 2, 10)));
            p.setPos(at.x, at.y, at.z);
            for (int rank = 1; rank <= 2; rank++) {
                var mob = pig(h);
                var bow = tool(h, Items.BOW, ModEnchantments.ENDER_PULL, rank);
                var arrow = ((ArrowItem) Items.ARROW).createArrow(h.getLevel(), new ItemStack(Items.ARROW), p, bow);
                hold(p, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 3 - rank));
                var source = h.getLevel().damageSources().arrow(arrow, p);
                is(h, "bow " + rank, kill(h, p, mob, source, 5, rank == 2 ? at : mob.position()), 5, 3, 0);
            }
            hold(p, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 2, ModEnchantments.INTUITION, 4));
            is(h, "both", kill(h, p, pig(h), melee(h, p), 5, at), 10, 3, 0);
        });
    }

    /** Some mobs pay out in stages. Later awards still belong to the killing blow. */
    private static void delayedRewards(GameTestHelper h) {
        var victim = pig(h);
        Vec3 origin = victim.position();
        ServerPlayer p = survivalPlayer(h);
        try {
            hold(p, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 2, ModEnchantments.INTUITION, 4));
            is(h, "first award", kill(h, p, victim, melee(h, p), 5), 10, 3, 0);
            hold(p, ItemStack.EMPTY);
            p.setPos(origin.x + 3, origin.y, origin.z);
            h.assertTrue(Kills.xp(victim, 3) == 6 && Kills.xp(victim, 0) == 0, "later award used the current weapon");
            h.assertTrue(Kills.xpPosition(victim, origin).equals(p.position()), "later award ignored player movement");
        } finally {
            removePlayer(p);
        }
        h.assertTrue(Kills.xpPosition(victim, origin).equals(origin), "pulled an award to an offline player");
        h.succeed();
    }

    private static void reservedDrops(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, both(h, Items.IRON_SWORD));
            var victim = pig(h);
            try {
                var reserved = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIAMOND));
                reserved.setTarget(java.util.UUID.randomUUID());
                var locked = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIAMOND));
                locked.setNeverPickUp();
                var delayed = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIAMOND));
                delayed.setPickUpDelay(600);
                var custom = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIAMOND));
                custom.getPersistentData().putInt("test", 42);
                var free = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.EMERALD));
                free.setDefaultPickUpDelay();
                List<ItemEntity> drops = new ArrayList<>(List.of(reserved, locked, delayed, custom, free));
                Kills.drops(victim, melee(h, p), drops);
                h.assertTrue(drops.equals(List.of(reserved, locked, delayed, custom)) && reserved.getTarget() != null
                    && locked.hasPickUpDelay() && ((ItemEntityAccessor) delayed).neoenchants$pickupDelay() == 600,
                    "changed restricted mob drops or skipped ordinary delayed loot");
                h.assertTrue(inv(p, Items.DIAMOND) == 0 && inv(p, Items.EMERALD) == 1, "wrong mob pickup");
            } finally {
                victim.discard();
            }
        });
    }

    private static void claimedDrops(GameTestHelper h) {
        withPlayer(h, p -> {
            for (var sword : List.of(new ItemStack(Items.IRON_SWORD), both(h, Items.IRON_SWORD))) {
                hold(p, sword);
                var victim = pig(h);
                Consumer<LivingDropsEvent> listener = event -> {
                    if (event.getEntity() != victim) { return; }
                    ItemEntity item = event.getDrops().iterator().next();
                    item.setNoPickUpDelay();
                    item.playerTouch(p);
                    h.assertTrue(item.isRemoved(), "fixture did not collect the mob drop");
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDropsEvent.class, listener);
                try {
                    var loot = kill(h, p, victim, melee(h, p), 5);
                    h.assertTrue(loot.inv() == 3 && loot.ground() == 0, "a collected mob drop paid twice " + loot);
                } finally {
                    NeoForge.EVENT_BUS.unregister(listener);
                }
            }
        });
    }

    private static void pickupChanges(GameTestHelper h) {
        BlockRewardTests.checkPickupChanges(h, (p, drops) -> {
            hold(p, both(h, Items.IRON_SWORD));
            var victim = pig(h);
            try {
                drops.forEach(ItemEntity::setDefaultPickUpDelay);
                Kills.drops(victim, melee(h, p), drops);
                drops.forEach(item -> h.assertTrue(h.getLevel().addFreshEntity(item), "duplicate mob drop"));
            } finally {
                victim.discard();
            }
        });
    }

    /** Both a removed player and a closed connection must stop the current transfer and every later drop. */
    private static void pickupDeparture(GameTestHelper h) {
        for (boolean block : List.of(false, true)) {
            for (var decision : TriState.values()) {
                for (boolean partial : List.of(false, true)) {
                    departingPickup(h, block, decision, partial, false);
                    departingPickup(h, block, decision, partial, true);
                }
            }
        }
        h.succeed();
    }

    private static void departingPickup(GameTestHelper h, boolean block, TriState decision, boolean partial, boolean close) {
        try (var login = new PlayerFixtures.Login(h)) {
            var p = login.player;
            var diamonds = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIAMOND, 3));
            var emerald = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.EMERALD));
            diamonds.setDefaultPickUpDelay();
            emerald.setDefaultPickUpDelay();
            var drops = new ArrayList<>(List.of(diamonds, emerald));
            int[] calls = {0};
            Consumer<ItemEntityPickupEvent.Pre> leave = e -> {
                if (e.getPlayer() != p || ++calls[0] != 1) { return; }
                if (partial) { e.getItemEntity().getItem().shrink(1); }
                e.setCanPickup(decision);
                if (close) { p.connection.getConnection().channel().close().syncUninterruptibly(); }
                else { h.getLevel().getServer().getPlayerList().remove(p); }
            };
            NeoForge.EVENT_BUS.addListener(ItemEntityPickupEvent.Pre.class, leave);
            try {
                int expected = partial ? 2 : 3;
                String scenario = (block ? "block " : "mob ") + decision + (partial ? " partial" : " whole") + (close ? " closed" : " removed");
                if (block) {
                    EnchantmentFixtures.breakWith(h, p, EnchantmentFixtures.AT, Blocks.STONE, both(h, Items.IRON_PICKAXE), s -> {
                        s.drops.clear();
                        for (ItemEntity item : drops) {
                            Sessions.captureItem(s.level, s.origin, s.originState, item.getItem());
                        }
                    });
                    h.assertTrue(world(h, Items.DIAMOND) == expected && world(h, Items.EMERALD) == 1,
                        "lost remainder or next drop " + scenario);
                } else {
                    hold(p, both(h, Items.IRON_SWORD));
                    var victim = pig(h);
                    try {
                        Kills.drops(victim, melee(h, p), drops);
                    } finally {
                        victim.discard();
                    }
                    h.assertTrue(drops.equals(List.of(diamonds, emerald)) && diamonds.getItem().getCount() == expected
                        && emerald.getItem().getCount() == 1 && ((ItemEntityAccessor) diamonds).neoenchants$pickupDelay() == 10
                        && ((ItemEntityAccessor) emerald).neoenchants$pickupDelay() == 10, "changed overflow or delay " + scenario);
                }
                h.assertTrue(calls[0] == 1 && inv(p, Items.DIAMOND) == 0 && inv(p, Items.EMERALD) == 0,
                    "retried or paid a disconnected player " + scenario);
            } finally {
                NeoForge.EVENT_BUS.unregister(leave);
                clearWorld(h);
            }
        }
    }

    private static void riptide(GameTestHelper h) {
        withPlayer(h, p -> {
            for (var hand : InteractionHand.values()) {
                var trident = tool(h, Items.TRIDENT, Enchantments.RIPTIDE, 1, ModEnchantments.PRESERVATION, 1,
                    ModEnchantments.INTUITION, 4, ModEnchantments.ENDER_PULL, 2);
                var pick = tool(h, Items.IRON_PICKAXE, ModEnchantments.PRESERVATION, 1);
                pick.setDamageValue(pick.getMaxDamage() - 1);
                boolean main = hand == InteractionHand.MAIN_HAND;
                p.setItemInHand(main ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, pick);
                p.setItemInHand(hand, trident);
                trident.setDamageValue(trident.getMaxDamage() - 2);
                // Vanilla pays launch wear before starting the spin.
                trident.hurtAndBreak(1, p, main ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                p.startAutoSpinAttack(20, 8.0F, trident);
                var victim = pig(h);
                victim.setHealth(0.1F);
                var replacement = new ItemStack(Items.IRON_SWORD);
                Consumer<LivingIncomingDamageEvent> swap = event -> {
                    if (event.getEntity() == victim) { p.setItemInHand(hand, replacement); }
                };
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, swap);
                try {
                    p.attack(victim);
                    h.assertTrue(victim.isDeadOrDying() && p.getItemInHand(hand) == replacement && replacement.getDamageValue() == 0,
                        "a legal spin was blocked or charged its replacement in " + hand);
                    h.assertTrue(trident.getDamageValue() == trident.getMaxDamage() - 1 && !trident.isEmpty()
                        && Kills.xp(victim, 10) == 20 && Kills.xpPosition(victim, victim.position()).equals(p.position()),
                        "lost the admitted trident or its rewards in " + hand);
                } finally {
                    NeoForge.EVENT_BUS.unregister(swap);
                    victim.discard();
                    clearWorld(h);
                }
            }
        });
    }

    private static void finalDrops(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, both(h, Items.IRON_SWORD));
            Consumer<LivingDropsEvent> edit = e -> {
                if (e.getSource().getEntity() != p) { return; }
                h.assertTrue(!e.getDrops().isEmpty(), "pulled mob loot before dispatch finished");
                e.getDrops().iterator().next().getItem().setCount(2);
            };
            Consumer<LivingDropsEvent> veto = e -> {
                if (e.getSource().getEntity() == p) { e.setCanceled(true); }
            };
            for (var order : List.of(List.of(edit, veto), List.of(veto, edit), List.of(edit))) {
                order.forEach(listener -> NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingDropsEvent.class, listener));
                try {
                    is(h, "final mob drops", kill(h, p, pig(h), melee(h, p), 5), 10, order.contains(veto) ? 0 : 2, 0);
                } finally {
                    order.forEach(NeoForge.EVENT_BUS::unregister);
                }
            }
        });
    }

    static void melee(GameTestHelper h) {
        withPlayer(h, p -> {
            hold(p, both(h, Items.IRON_SWORD));
            is(h, "both", kill(h, p, pig(h), melee(h, p), 5), 10, 3, 0);
            hold(p, tool(h, Items.IRON_SWORD));
            is(h, "plain sword", kill(h, p, pig(h), melee(h, p), 5), 5, 0, 3);
            hold(p, tool(h, Items.MACE, ModEnchantments.INTUITION, 2));
            is(h, "Intuition only", kill(h, p, pig(h), melee(h, p), 4), 6, 0, 3);
            hold(p, tool(h, Items.IRON_SWORD, ModEnchantments.ENDER_PULL, 1));
            is(h, "Ender-Pull only", kill(h, p, pig(h), melee(h, p), 5), 5, 3, 0);

            hold(p, tool(h, Items.IRON_SWORD, ModEnchantments.INTUITION, 1));
            boolean low = false;
            boolean high = false;
            for (int i = 0; i < 60; i++) { // 2 x 1.25 = 2.5
                int xp = kill(h, p, pig(h), melee(h, p), 2).xp();
                h.assertTrue(xp == 2 || xp == 3, "2.5 rolled " + xp);
                low |= xp == 2;
                high |= xp == 3;
            }
            h.assertTrue(low && high, "fraction not rolled");
        });
    }

    /** The weapon that fired counts, not what is in hand when it lands. */
    static void projectiles(GameTestHelper h) {
        withPlayer(h, p -> {
            var sources = h.getLevel().damageSources();
            for (Item bow : List.of(Items.BOW, Items.CROSSBOW)) {
                hold(p, new ItemStack(Items.STICK));
                var arrow = ((ArrowItem) Items.ARROW).createArrow(h.getLevel(), new ItemStack(Items.ARROW), p, both(h, bow));
                is(h, "enchanted " + bow, kill(h, p, pig(h), sources.arrow(arrow, p), 5), 10, 3, 0);
                hold(p, both(h, Items.IRON_SWORD));
                var plain = ((ArrowItem) Items.ARROW).createArrow(h.getLevel(), new ItemStack(Items.ARROW), p, new ItemStack(bow));
                is(h, "plain " + bow, kill(h, p, pig(h), sources.arrow(plain, p), 5), 5, 0, 3);
            }
            hold(p, ItemStack.EMPTY);
            Entity trident = ((ProjectileItem) Items.TRIDENT).asProjectile(h.getLevel(), Vec3.ZERO, both(h, Items.TRIDENT), Direction.UP);
            is(h, "trident", kill(h, p, pig(h), sources.trident(trident, p), 5), 10, 3, 0);
        });
    }

    private static FireworkRocketEntity fire(GameTestHelper h, ServerPlayer p, ItemStack crossbow) {
        //? if >=26 {
        /*var rocket = new net.minecraft.world.item.ItemStackTemplate(Items.FIREWORK_ROCKET);
        *///?} else {
        var rocket = new ItemStack(Items.FIREWORK_ROCKET);
        //?}
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(rocket));
        p.setItemInHand(InteractionHand.OFF_HAND, crossbow);
        ((CrossbowItem) Items.CROSSBOW).performShooting(h.getLevel(), p, InteractionHand.OFF_HAND, crossbow, 1.6F, 0, null);
        return h.getLevel().getEntitiesOfClass(FireworkRocketEntity.class, p.getBoundingBox().inflate(2),
            e -> e.isAlive() && e.getOwner() == p).stream().findFirst().orElseThrow();
    }

    static void rocketsAndThorns(GameTestHelper h) {
        withPlayer(h, p -> {
            var sources = h.getLevel().damageSources();
            Vec3 at = h.absoluteVec(new Vec3(2.5, 1, 2.5));
            p.setPos(at.x, at.y, at.z);
            hold(p, new ItemStack(Items.STICK));
            FireworkRocketEntity enchanted = fire(h, p, both(h, Items.CROSSBOW));
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            is(h, "enchanted firework", kill(h, p, pig(h), sources.fireworks(enchanted, p), 5), 10, 3, 0);
            enchanted.discard();
            FireworkRocketEntity plain = fire(h, p, new ItemStack(Items.CROSSBOW));
            hold(p, both(h, Items.IRON_SWORD));
            is(h, "plain firework", kill(h, p, pig(h), sources.fireworks(plain, p), 5), 5, 0, 3);
            plain.discard();
            is(h, "armor retaliation", kill(h, p, pig(h), sources.thorns(p), 5), 5, 0, 3);
        });
    }

    /** A rocket fired under a previous pack policy keeps its data, but the current cap controls its XP. */
    static void savedRocket(GameTestHelper h) {
        withPlayer(h, p -> {
            Vec3 at = h.absoluteVec(new Vec3(2.5, 1, 2.5));
            p.setPos(at.x, at.y, at.z);
            FireworkRocketEntity rocket = fire(h, p, new ItemStack(Items.CROSSBOW));
            rocket.getPersistentData().putInt("neoenchants:intuition", 10);
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            int expected = GameTestCatalog.restrictedPolicy() ? 8 : 14;
            is(h, "saved rocket", kill(h, p, pig(h), h.getLevel().damageSources().fireworks(rocket, p), 4), expected, 0, 3);
            rocket.discard();
        });
    }

    static void overflowAndCancel(GameTestHelper h) {
        withPlayer(h, p -> {
            for (int i = 1; i < 36; i++) {
                p.getInventory().setItem(i, i == 1 ? new ItemStack(Items.DIAMOND, 63) : new ItemStack(Items.DIRT, 64));
            }
            hold(p, both(h, Items.IRON_SWORD));
            is(h, "room for one", kill(h, p, pig(h), melee(h, p), 5), 10, 1, 2);
            is(h, "full", kill(h, p, pig(h), melee(h, p), 5), 10, 0, 3);
            p.getInventory().clearContent();
            hold(p, both(h, Items.IRON_SWORD));
            cancelDrops = true;
            try {
                is(h, "cancelled", kill(h, p, pig(h), melee(h, p), 5), 10, 0, 0);
            } finally {
                cancelDrops = false;
            }
        });
    }

    /** Killed players and fake-player killers are left alone. */
    static void notPlayers(GameTestHelper h) {
        ServerPlayer fake = fakePlayer(h.getLevel());
        fake.getInventory().clearContent();
        hold(fake, both(h, Items.IRON_SWORD));
        is(h, "fake player", kill(h, fake, pig(h), melee(h, fake), 5), 5, 0, 3);
        fake.getInventory().clearContent();
        withPlayer(h, p -> {
            hold(p, both(h, Items.IRON_SWORD));
            ServerPlayer victim = survivalPlayer(h);
            try {
                Vec3 at = h.absoluteVec(new Vec3(2.5, 2, 2.5));
                victim.setPos(at.x, at.y, at.z);
                //? if >=1.21.5 {
                /*victim.setLastHurtByPlayer(p, 100);
                *///?} else {
                victim.setLastHurtByPlayer(p);
                //?}
                victim.giveExperienceLevels(5);
                Loot loot = kill(h, p, victim, melee(h, p), 5);
                h.assertTrue(loot.inv() == 0 && loot.ground() == 3 && (loot.xp() == 5 || loot.xp() == -1), "killed player: " + loot);
            } finally {
                removePlayer(victim);
            }
            is(h, "control: pig", kill(h, p, pig(h), melee(h, p), 5), 10, 3, 0);
        });
    }
}
