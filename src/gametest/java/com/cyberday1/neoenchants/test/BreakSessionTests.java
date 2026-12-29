package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.fakePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.travelTo;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakWith;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Sessions;
import com.cyberday1.neoenchants.test.PlayerFixtures.Login;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Session boundaries for cancelled, nested and simulated breaks. */
final class BreakSessionTests {
    private BreakSessionTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("session_same_item_swap", "empty", BreakSessionTests::sameItemSwap);
        catalog.add("session_reserved_drops", "empty", BreakSessionTests::reservedDrops);
        catalog.add("session_final_drops", "empty", BreakSessionTests::finalDrops);
        catalog.add("session_cancelled", "empty", BreakSessionTests::sessionCancelled);
        catalog.add("session_dimension_change", "empty", BreakSessionTests::dimensionChange);
        catalog.add("session_nested_joins", "empty", BreakSessionTests::sessionNestedJoins);
        catalog.add("session_nested_players", "empty", BreakSessionTests::sessionNestedPlayers);
        catalog.add("session_removal", "empty", BreakSessionTests::sessionRemoval);
        catalog.add("fake_player_no_session", "empty", BreakSessionTests::fakePlayerNoSession);
    }

    /** A break that fails (adventure mode) closes its session without running any stage; nothing moves. Control: survival breaks. */
    private static void sessionCancelled(GameTestHelper h) {
        withPlayer(h, p -> {
            clearWorld(h);
            ItemStack all = tool(h, Items.IRON_PICKAXE, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1);
            p.setGameMode(GameType.ADVENTURE);
            Result r = breakWith(h, p, AT, Blocks.IRON_ORE, all.copy());
            h.assertTrue(!r.broke() && r.sessions() == 1 && !r.pre().broke(), "adventure break was not cancelled");
            h.assertTrue(r.post() == null, "stages ran for a cancelled break");
            h.assertTrue(h.getLevel().getBlockState(h.absolutePos(AT)).is(Blocks.IRON_ORE), "block gone");
            h.assertTrue(worldItems(h) == 0 && inv(p, Items.IRON_INGOT) == 0 && inv(p, Items.RAW_IRON) == 0, "items moved");
            p.setGameMode(GameType.SURVIVAL);
            Result ok = breakWith(h, p, AT, Blocks.IRON_ORE, all.copy());
            h.assertTrue(ok.broke() && ok.post() != null && inv(p, Items.IRON_INGOT) == 1, "control break failed");
            clearWorld(h);
        });
    }

    private static void sameItemSwap(GameTestHelper h) {
        withPlayer(h, p -> {
            clearWorld(h);
            BlockPos neighbor = AT.east();
            h.setBlock(neighbor, Blocks.IRON_ORE);
            ItemStack original = tool(h, Items.IRON_PICKAXE, ModEnchantments.VEIN_MINE, 2);
            ItemStack replacement = new ItemStack(Items.IRON_PICKAXE);
            Consumer<BlockDropsEvent> swap = event -> {
                if (event.getBreaker() == p && event.getPos().equals(h.absolutePos(AT))) {
                    p.setItemInHand(InteractionHand.MAIN_HAND, replacement);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, swap);
            try {
                var result = breakWith(h, p, AT, Blocks.IRON_ORE, original);
                h.assertTrue(result.broke() && p.getMainHandItem() == replacement, "same-item swap did not run");
                h.assertTrue(replacement.getDamageValue() == 0 && h.getBlockState(neighbor).is(Blocks.IRON_ORE)
                    && result.pre().extra().isEmpty(), "spent a replacement pickaxe on the original job");
            } finally {
                NeoForge.EVENT_BUS.unregister(swap);
                clearWorld(h);
            }
        });
    }

    private static void reservedDrops(GameTestHelper h) {
        withPlayer(h, p -> {
            clearWorld(h);
            UUID recipient = UUID.randomUUID();
            Consumer<BlockDropsEvent> reserve = event -> {
                if (event.getBreaker() != p) { return; }
                var pos = event.getPos();
                var reserved = new ItemEntity(h.getLevel(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, new ItemStack(Items.DIAMOND));
                reserved.setTarget(recipient);
                event.getDrops().add(reserved);
                var locked = new ItemEntity(h.getLevel(), reserved.getX(), reserved.getY(), reserved.getZ(), new ItemStack(Items.EMERALD));
                locked.setNeverPickUp();
                event.getDrops().add(locked);
            };
            NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, reserve);
            try {
                for (boolean pull : List.of(false, true)) {
                    clearWorld(h);
                    var pick = pull ? tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1) : tool(h, Items.IRON_PICKAXE);
                    var result = breakWith(h, p, AT, Blocks.IRON_ORE, pick);
                    h.assertTrue(result.pre().drops().size() == (pull ? 1 : 0) && result.pre().count(Items.RAW_IRON) == (pull ? 1 : 0)
                        && world(h, Items.RAW_IRON) == (pull ? 0 : 1),
                        "captured restricted items or missed ordinary drops");
                    var left = h.getEntities(Mc.ITEM_ENTITY);
                    h.assertTrue(left.stream().anyMatch(e -> e.getItem().is(Items.DIAMOND) && recipient.equals(e.getTarget())),
                        "original pickup target was lost");
                    h.assertTrue(left.stream().anyMatch(e -> e.getItem().is(Items.EMERALD) && e.hasPickUpDelay()),
                        "lost the permanently locked item");
                }
                h.assertTrue(inv(p, Items.RAW_IRON) == 1 && inv(p, Items.DIAMOND) == 0 && inv(p, Items.EMERALD) == 0,
                    "mixed pickup ignored restrictions");
            } finally {
                NeoForge.EVENT_BUS.unregister(reserve);
                clearWorld(h);
            }
        });
    }

    /** Two late mods can veto and edit the same reward, in either registration order. */
    private static void finalDrops(GameTestHelper h) {
        withPlayer(h, p -> {
            clearWorld(h);
            var pick = tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 2);
            Consumer<BlockDropsEvent> edit = e -> {
                if (e.getBreaker() != p) { return; }
                h.assertTrue(!e.getDrops().isEmpty(), "captured block drops before dispatch finished");
                e.getDrops().getFirst().setItem(new ItemStack(Items.EMERALD, 2));
                e.setDroppedExperience(7);
            };
            Consumer<BlockDropsEvent> veto = e -> {
                if (e.getBreaker() == p) { e.setCanceled(true); }
            };
            for (var order : List.of(List.of(edit, veto), List.of(veto, edit), List.of(edit))) {
                order.forEach(listener -> NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, BlockDropsEvent.class, listener));
                try {
                    var result = breakWith(h, p, AT, Blocks.DIAMOND_ORE, pick.copy());
                    if (order.contains(veto)) {
                        h.assertTrue(result.broke() && result.pre().drops().isEmpty() && result.pre().blockXp() == 0
                            && worldItems(h) == 0 && h.getEntities(Mc.XP_ORB).isEmpty()
                            && inv(p, Items.DIAMOND) == 0 && inv(p, Items.EMERALD) == 0, "cancelled block loot or XP leaked");
                    } else {
                        h.assertTrue(result.pre().blockXp() == 7 && inv(p, Items.EMERALD) == 2 && inv(p, Items.DIAMOND) == 0,
                            "final block reward edits were ignored");
                    }
                } finally {
                    order.forEach(NeoForge.EVENT_BUS::unregister);
                    clearWorld(h);
                }
            }
        });
    }

    private static void dimensionChange(GameTestHelper h) {
        withPlayer(h, p -> {
            clearWorld(h);
            ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
            ItemStack pick = tool(h, Items.IRON_PICKAXE, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 2);
            Result cut = breakWith(h, p, AT, Blocks.IRON_ORE, pick, s -> travelTo(p, nether, new BlockPos(0, 80, 0)));
            h.assertTrue(cut.broke() && p.level() == nether && cut.pre().count(Items.RAW_IRON) == 1, "invalid travel setup");
            h.assertTrue(cut.post() == null && inv(p, Items.IRON_INGOT) == 0 && inv(p, Items.RAW_IRON) == 0,
                "applied enchantments in a different level");
            h.assertTrue(world(h, Items.RAW_IRON) == 1 && worldItems(h) == 1, "missing or duplicated original ore");
            clearWorld(h);
        });
    }

    /** A nested destroyBlock joins the open session: one session, one spawn, both drops pulled. */
    private static void sessionNestedJoins(GameTestHelper h) {
        BlockPos second = new BlockPos(3, 1, 1);
        withPlayer(h, p -> {
            clearWorld(h);
            h.setBlock(second, Blocks.EMERALD_ORE);
            BlockPos b = h.absolutePos(second);
            Result r = breakWith(h, p, AT, Blocks.EMERALD_ORE, tool(h, Items.IRON_PICKAXE, ModEnchantments.ENDER_PULL, 1),
                s -> s.player.gameMode.destroyBlock(b));
            h.assertTrue(r.sessions() == 1, "sessions " + r.sessions());
            h.assertTrue(r.pre().count(Items.EMERALD) == 2 && inv(p, Items.EMERALD) == 2 && worldItems(h) == 0, "emeralds " + inv(p, Items.EMERALD));
            h.assertTrue(r.post().xp() == r.pre().blockXp() && r.pre().blockXp() >= 6, "xp of both blocks " + r.pre().blockXp());
            clearWorld(h);
        });
    }

    /** Re-entrant breaks from another player and a machine leave the first player's rewards alone. */
    private static void sessionNestedPlayers(GameTestHelper h) {
        withPlayer(h, p -> {
            ServerLevel level = h.getLevel();
            ServerPlayer fake = fakePlayer(level);
            try (var login = new Login(h)) {
                ServerPlayer other = login.player;
                clearWorld(h);
                h.setBlock(AT.east(), Blocks.IRON_ORE);
                h.setBlock(AT.south(), Blocks.EMERALD_ORE);
                h.setBlock(AT.above(), Blocks.DIAMOND_ORE);
                ItemStack pick = tool(h, Items.IRON_PICKAXE, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1);
                fake.setGameMode(GameType.SURVIVAL);
                fake.getInventory().clearContent();
                fake.setItemInHand(InteractionHand.MAIN_HAND, pick.copy());
                Result r = breakWith(h, p, AT, Blocks.STONE, pick, s -> {
                    if (s.player != p) { return; }
                    other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
                    other.gameMode.destroyBlock(h.absolutePos(AT.east()));
                    other.setItemInHand(InteractionHand.MAIN_HAND, pick.copy());
                    other.gameMode.destroyBlock(h.absolutePos(AT.above()));
                    fake.gameMode.destroyBlock(h.absolutePos(AT.south()));
                    h.assertTrue(Sessions.current() == s && s.blockXp == 0, "nested break leaked XP or displaced its parent");
                    // A direct foreign drop has no nested destroyBlock. Ownerless side drops still belong to the parent.
                    Block.dropResources(Blocks.IRON_ORE.defaultBlockState(), level, s.origin, null, other, other.getMainHandItem());
                    Block.dropResources(Blocks.OAK_LOG.defaultBlockState(), level, s.origin);
                });
                h.assertTrue(r.sessions() == 3, "expected one outer and two real nested sessions");
                h.assertTrue(world(h, Items.RAW_IRON) == 2 && inv(p, Items.IRON_INGOT) == 0, "foreign iron captured");
                h.assertTrue(inv(other, Items.DIAMOND) == 1 && inv(p, Items.DIAMOND) == 0, "second player's Ender-Pull");
                h.assertTrue(world(h, Items.EMERALD) == 1 && inv(fake, Items.EMERALD) == 0, "machine drops altered");
                h.assertTrue(inv(p, Items.STONE) == 1 && inv(p, Items.CHARCOAL) == 1, "parent or side drops lost");
            } finally {
                fake.getInventory().clearContent();
                clearWorld(h);
            }
        });
    }

    /** Removing a water source replaces it with itself. NeoForge accepts the request but reports no removal. */
    private static void sessionRemoval(GameTestHelper h) {
        withPlayer(h, p -> {
            clearWorld(h);
            ItemStack pick = tool(h, Items.IRON_PICKAXE, ModEnchantments.VEIN_MINE, 1);
            Result unchanged = breakWith(h, p, AT, Blocks.WATER, pick.copy());
            h.assertTrue(unchanged.broke() && !unchanged.pre().broke() && unchanged.post() == null
                && h.getBlockState(AT).is(Blocks.WATER), "unchanged source ran stages or changed the vanilla return");
            h.setBlock(AT, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
            Result wet = breakExisting(h, p, AT, pick.copy(), null);
            h.assertTrue(wet.pre().broke() && wet.post() != null && h.getBlockState(AT).is(Blocks.WATER), "waterlogged removal lost");
            h.setBlock(AT, Blocks.IRON_ORE);
            h.setBlock(AT.east(), Blocks.IRON_ORE);
            p.setItemInHand(InteractionHand.MAIN_HAND, pick.copy());
            boolean accepted = Sessions.wrapBreak(p, h.absolutePos(AT), () -> true);
            h.assertTrue(accepted && h.getBlockState(AT.east()).is(Blocks.IRON_ORE), "accepted request without removal mined a neighbor");
            p.setGameMode(GameType.CREATIVE);
            Result creative = breakExisting(h, p, AT, pick.copy(), null);
            h.assertTrue(creative.pre().broke() && creative.pre().extra().size() == 1 && h.getBlockState(AT.east()).isAir(),
                "creative removal failed");
            clearWorld(h);
        });
    }

    /** Fake players never open a session: their drops spawn as vanilla. Control: a real player with the same tool. */
    private static void fakePlayerNoSession(GameTestHelper h) {
        ServerPlayer fake = fakePlayer(h.getLevel());
        h.assertTrue(!LoaderHooks.isRealPlayer(fake), "fake player not detected");
        ItemStack all = tool(h, Items.IRON_PICKAXE, ModEnchantments.SMELTER, 1, ModEnchantments.ENDER_PULL, 1);
        clearWorld(h);
        fake.setGameMode(GameType.SURVIVAL);
        fake.getInventory().clearContent();
        Result r = breakWith(h, fake, AT, Blocks.IRON_ORE, all.copy());
        fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertTrue(r.broke() && r.sessions() == 0, "fake player: broke " + r.broke() + ", sessions " + r.sessions());
        h.assertTrue(world(h, Items.RAW_IRON) == 1 && world(h, Items.IRON_INGOT) == 0 && inv(fake, Items.RAW_IRON) == 0, "fake player drops altered");
        clearWorld(h);
        withPlayer(h, p -> {
            Result real = breakWith(h, p, AT, Blocks.IRON_ORE, all.copy());
            h.assertTrue(real.sessions() == 1 && inv(p, Items.IRON_INGOT) == 1 && worldItems(h) == 0, "control: real player");
        });
    }
}
