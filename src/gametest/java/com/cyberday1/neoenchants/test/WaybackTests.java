package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.rejoinPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.travelTo;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

final class WaybackTests {
    private WaybackTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("wayback_travel", "empty", WaybackTests::travel);
        catalog.add("wayback_existing_targets", "empty", WaybackTests::existingTargets);
        catalog.add("wayback_cleanup", "empty", WaybackTests::cleanup);
        catalog.add("wayback_end_return", "empty", WaybackTests::endReturn);
    }

    private static ItemStack compass(GameTestHelper h) {
        return tool(h, Items.COMPASS, ModEnchantments.WAYBACK, 1);
    }

    private static void target(GameTestHelper h, ItemStack stack, ServerLevel level, BlockPos pos) {
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        LodestoneTracker expected = new LodestoneTracker(Optional.of(GlobalPos.of(level.dimension(), pos)), false);
        h.assertTrue(expected.equals(tracker) && expected.equals(tracker.tick(level)), "wrong Wayback target: " + tracker);
    }

    /** Real dimension changes dispatch the event after arrival, including the return trip. */
    private static void travel(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack carried = compass(h);
            carried.setCount(2);
            carried.set(DataComponents.CUSTOM_NAME, Component.literal("South gate"));
            p.getInventory().setItem(14, carried);
            p.setItemInHand(InteractionHand.OFF_HAND, compass(h));
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
            p.getInventory().setItem(15, tool(h, Items.RECOVERY_COMPASS, ModEnchantments.WAYBACK, 1));
            ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
            BlockPos there = new BlockPos(1000, 95, 1000);
            travelTo(p, nether, there);
            target(h, p.getOffhandItem(), nether, there);
            target(h, p.getInventory().getItem(14), nether, there);
            travelTo(p, nether, there.east(3));
            target(h, p.getOffhandItem(), nether, there);
            BlockPos back = h.absolutePos(AT);
            travelTo(p, h.getLevel(), back);
            target(h, p.getOffhandItem(), h.getLevel(), back);
            ItemStack returned = p.getInventory().getItem(14);
            target(h, returned, h.getLevel(), back);
            h.assertTrue(returned.getCount() == 2 && "South gate".equals(returned.getHoverName().getString()), "stack or name changed");
            h.assertTrue(!p.getMainHandItem().has(DataComponents.LODESTONE_TRACKER)
                && !p.getInventory().getItem(15).has(DataComponents.LODESTONE_TRACKER), "unrelated compass changed");
        });
    }

    private static ItemStack grind(ServerPlayer player, ItemStack stack) {
        GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory());
        menu.getSlot(0).set(stack.copy());
        return menu.getSlot(2).getItem();
    }

    /** A vanilla lodestone or another mod's untracked point takes precedence, even after Wayback previously owned it. */
    private static void existingTargets(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack held = compass(h);
            p.setItemInHand(InteractionHand.MAIN_HAND, held);
            EventHooks.firePlayerChangedDimensionEvent(p, Level.NETHER, p.level().dimension());
            target(h, held, h.getLevel(), p.blockPosition());
            ItemStack other = held.copy();
            LodestoneTracker foreign = new LodestoneTracker(Optional.of(GlobalPos.of(Level.NETHER, BlockPos.ZERO)), false);
            other.set(DataComponents.LODESTONE_TRACKER, foreign);
            p.getInventory().setItem(10, other);
            ItemStack untouched = compass(h);
            untouched.set(DataComponents.LODESTONE_TRACKER, foreign);
            p.getInventory().setItem(11, untouched);
            BlockPos stone = h.absolutePos(AT);
            h.setBlock(AT, Blocks.LODESTONE);
            held.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false)));
            LodestoneTracker real = new LodestoneTracker(Optional.of(GlobalPos.of(p.level().dimension(), stone)), true);
            h.assertTrue(real.equals(held.get(DataComponents.LODESTONE_TRACKER)), "lodestone fixture failed");
            EventHooks.firePlayerChangedDimensionEvent(p, Level.END, p.level().dimension());
            for (ItemStack stack : java.util.List.of(held, other, untouched)) {
                LodestoneTracker expected = stack == held ? real : foreign;
                h.assertTrue(expected.equals(stack.get(DataComponents.LODESTONE_TRACKER)) && !stack.has(DataComponents.CUSTOM_DATA),
                    "foreign binding replaced or marker retained");
                h.assertTrue(expected.equals(grind(p, stack).get(DataComponents.LODESTONE_TRACKER)), "grindstone cleared foreign tracker");
            }
        });
    }

    private static void cleanup(GameTestHelper h) {
        withPlayer(h, p -> {
            ItemStack held = compass(h);
            held.set(DataComponents.CUSTOM_NAME, Component.literal("Campsite"));
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putInt("pack:note", 42));
            CustomData before = held.get(DataComponents.CUSTOM_DATA);
            p.setItemInHand(InteractionHand.MAIN_HAND, held);
            EventHooks.firePlayerChangedDimensionEvent(p, Level.NETHER, p.level().dimension());
            target(h, held, h.getLevel(), p.blockPosition());
            ItemStack stripped = held.copy();
            stripped.remove(DataComponents.ENCHANTMENTS);
            ItemStack foreign = stripped.copy();
            var replacement = new LodestoneTracker(Optional.of(GlobalPos.of(Level.END, BlockPos.ZERO)), false);
            foreign.set(DataComponents.LODESTONE_TRACKER, replacement);
            p.getInventory().setItem(10, stripped);
            p.getInventory().setItem(11, foreign);
            p.getInventory().tick();
            h.assertTrue(!stripped.has(DataComponents.LODESTONE_TRACKER) && before.equals(stripped.get(DataComponents.CUSTOM_DATA)),
                "external disenchantment left a Wayback tracker or lost custom data");
            h.assertTrue(replacement.equals(foreign.get(DataComponents.LODESTONE_TRACKER)) && before.equals(foreign.get(DataComponents.CUSTOM_DATA)),
                "external disenchantment cleared someone else's tracker or kept stale metadata");
            ItemStack output = grind(p, held);
            target(h, held, h.getLevel(), p.blockPosition());
            CommandTests.run(h, p.createCommandSourceStack(), 2, "neoenchants remove wayback");
            for (ItemStack stack : java.util.List.of(output, p.getMainHandItem())) {
                h.assertTrue(stack.is(Items.COMPASS) && !stack.isEnchanted() && !stack.has(DataComponents.LODESTONE_TRACKER), "stale target after removal");
                h.assertTrue("Campsite".equals(stack.getHoverName().getString()) && before.equals(stack.get(DataComponents.CUSTOM_DATA)), "unrelated data changed");
            }
        });
    }

    private static void endReturn(GameTestHelper h) {
        ServerPlayer p = survivalPlayer(h);
        try {
            p.getInventory().setItem(14, compass(h));
            p = h.getLevel().getServer().getPlayerList().respawn(p, true, Entity.RemovalReason.CHANGED_DIMENSION);
            BlockPos arrival = p.blockPosition();
            target(h, p.getInventory().getItem(14), h.getLevel(), arrival);
            p.setPos(arrival.getX() + 4, arrival.getY(), arrival.getZ());
            p = rejoinPlayer(h, p);
            target(h, p.getInventory().getItem(14), h.getLevel(), arrival);
            p.setPos(arrival.getX() + 8, arrival.getY(), arrival.getZ());
            EventHooks.firePlayerChangedDimensionEvent(p, Level.NETHER, p.level().dimension());
            target(h, p.getInventory().getItem(14), h.getLevel(), p.blockPosition());
        } finally {
            removePlayer(p);
        }
        h.succeed();
    }
}
