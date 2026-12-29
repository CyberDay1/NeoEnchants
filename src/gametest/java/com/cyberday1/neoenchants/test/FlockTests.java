package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.fakePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
//? if >=1.21.11 {
/*import net.minecraft.world.entity.animal.sheep.Sheep;
*///?} else {
import net.minecraft.world.entity.animal.Sheep;
//?}
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class FlockTests {
    private static final BlockPos CENTER = new BlockPos(7, 2, 7);

    private FlockTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("flock_caps", "mid", FlockTests::caps);
        catalog.add("flock_eligibility", "mid", FlockTests::eligibility);
        catalog.add("flock_veto", "mid", FlockTests::veto);
        //? if <26.3 {
        try {
            var type = Class.forName(PlayerInteractEvent.class.getName() + "$EntityInteractSpecific")
                .asSubclass(PlayerInteractEvent.class);
            catalog.add("flock_specific_veto", "mid", h -> specificVeto(h, type));
        } catch (ClassNotFoundException merged) {
            // Newer 26.2 builds dispatch just the shared event tested above.
        }
        //?}
    }

    private static Sheep sheep(GameTestHelper h, int x, int z) {
        BlockPos pos = CENTER.offset(x, 0, z);
        //? if >=26.2 {
        /*Sheep sheep = h.spawn(net.minecraft.world.entity.EntityTypes.SHEEP, pos);
        *///?} else {
        Sheep sheep = h.spawn(net.minecraft.world.entity.EntityType.SHEEP, pos);
        //?}
        sheep.setBaby(false);
        sheep.setColor(DyeColor.RED);
        sheep.setSheared(false);
        return sheep;
    }

    private static ItemStack shears(GameTestHelper h, int rank) {
        return rank == 0 ? new ItemStack(Items.SHEARS) : tool(h, Items.SHEARS, ModEnchantments.FLOCK, rank);
    }

    private static void use(GameTestHelper h, ServerPlayer player, Sheep first, InteractionHand hand, ItemStack tool) {
        BlockPos pos = h.absolutePos(CENTER);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setItemInHand(hand, tool);
        //? if >=1.21.11 {
        /*player.interactOn(first, hand, first.getBoundingBox().getCenter().subtract(first.position()));
        *///?} else {
        player.interactOn(first, hand);
        //?}
    }

    private static void caps(GameTestHelper h) {
        withPlayer(h, p -> {
            List<Sheep> flock = new ArrayList<>();
            for (int z : new int[] {1, 2, -1, -2}) {
                for (int x = -2; x <= 2; x++) {
                    flock.add(sheep(h, x, z));
                }
            }
            for (int rank : new int[] {0, 1, 2, 3, 4, 10}) {
                clearWorld(h);
                flock.forEach(s -> s.setSheared(false));
                ItemStack tool = shears(h, rank);
                use(h, p, flock.get(2), rank == 2 || rank == 4 ? OFF_HAND : MAIN_HAND, tool);
                int expected = rank == 0 ? 1 : Math.min(16, 4 * rank);
                long count = flock.stream().filter(Sheep::isSheared).count();
                h.assertTrue(flock.get(2).isSheared() && count == expected, "Flock " + rank + " sheared " + count);
                h.assertTrue(tool.getDamageValue() == expected, "wear " + tool.getDamageValue());
                //? if >=26.2 {
                /*int wool = world(h, Items.WOOL.pick(DyeColor.RED));
                *///?} else {
                int wool = world(h, Items.RED_WOOL);
                //?}
                h.assertTrue(wool >= expected && wool <= expected * 3 && wool == worldItems(h), "wool drops " + wool);
            }
            flock.forEach(s -> s.setSheared(false));
            ItemStack worn = shears(h, 4);
            worn.setDamageValue(worn.getMaxDamage() - 4);
            use(h, p, flock.get(2), MAIN_HAND, worn);
            h.assertTrue(!worn.isEmpty() && worn.getMaxDamage() - worn.getDamageValue() == 1
                && flock.stream().filter(Sheep::isSheared).count() == 3, "failed to reserve final durability");
            clearWorld(h);
        });
    }

    private static void eligibility(GameTestHelper h) {
        withPlayer(h, p -> {
            Sheep first = sheep(h, 0, 1);
            Sheep adult = sheep(h, -1, 1);
            Sheep lamb = sheep(h, -1, 0);
            Sheep blue = sheep(h, 1, 1);
            Sheep far = sheep(h, 0, 4);
            Sheep hidden = sheep(h, 2, 0);
            Sheep bare = sheep(h, 0, 2);
            lamb.setBaby(true);
            blue.setColor(DyeColor.BLUE);
            bare.setSheared(true);
            h.setBlock(CENTER.east(), Blocks.STONE);
            h.setBlock(CENTER.east().above(), Blocks.STONE);
            ItemStack tool = shears(h, 2);
            use(h, p, bare, MAIN_HAND, tool);
            h.assertTrue(!first.isSheared() && !adult.isSheared() && tool.getDamageValue() == 0, "chain on failed interaction");
            use(h, p, first, MAIN_HAND, tool);
            h.assertTrue(first.isSheared() && adult.isSheared() && tool.getDamageValue() == 2, "eligible sheep missed");
            h.assertTrue(!blue.isSheared() && !lamb.isSheared(), "other color or lamb sheared");
            h.assertTrue(!far.isSheared() && !hidden.isSheared(), "sheared out of reach or through wall");
            first.setSheared(false);
            adult.setSheared(false);
            p.setShiftKeyDown(true);
            use(h, p, first, MAIN_HAND, tool);
            h.assertTrue(first.isSheared() && !adult.isSheared(), "sneak chained");
            first.setSheared(false);
            p.setShiftKeyDown(false);
            com.cyberday1.neoenchants.common.ShapeSetting.precision(p, true);
            use(h, p, first, MAIN_HAND, tool);
            h.assertTrue(first.isSheared() && !adult.isSheared(), "precision chained");
            first.setSheared(false);
            ServerPlayer fake = fakePlayer(h.getLevel());
            fake.setGameMode(GameType.SURVIVAL);
            try {
                use(h, fake, first, MAIN_HAND, shears(h, 2));
                h.assertTrue(first.isSheared() && !adult.isSheared(), "fake player chained");
            } finally {
                fake.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
                clearWorld(h);
            }
        });
    }

    //? if <26.3 {
    private static <T extends PlayerInteractEvent> void specificVeto(GameTestHelper h, Class<T> event) {
        withPlayer(h, p -> {
            Sheep first = sheep(h, 0, 1);
            Sheep neighbor = sheep(h, 0, 2);
            ItemStack tool = shears(h, 2);
            int[] calls = {0};
            Consumer<T> veto = e -> {
                if (e.getEntity() == p) {
                    calls[0]++;
                    ((net.neoforged.bus.api.ICancellableEvent) e).setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, event, veto);
            try {
                use(h, p, first, MAIN_HAND, tool);
                h.assertTrue(calls[0] == 1 && first.isSheared() && !neighbor.isSheared() && tool.getDamageValue() == 1,
                    "specific veto ignored or delivered more than once");
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
                clearWorld(h);
            }
        });
    }
    //?}

    private static void veto(GameTestHelper h) {
        withPlayer(h, p -> {
            Sheep denied = sheep(h, 0, 1);
            Sheep first = sheep(h, 0, 2);
            List<Sheep> others = List.of(sheep(h, 1, 1), sheep(h, -1, 1), sheep(h, -2, 1));
            ItemStack tool = shears(h, 1);
            int[] vetoes = {0};
            Consumer<PlayerInteractEvent.EntityInteract> veto = e -> {
                if (e.getEntity() == p && e.getTarget() == denied) {
                    vetoes[0]++;
                    e.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerInteractEvent.EntityInteract.class, veto);
            try {
                use(h, p, denied, MAIN_HAND, tool);
                h.assertTrue(!denied.isSheared() && tool.getDamageValue() == 0 && worldItems(h) == 0, "origin veto ignored");
                use(h, p, first, MAIN_HAND, tool);
                h.assertTrue(vetoes[0] == 2 && !denied.isSheared(), "neighbor veto ignored");
                h.assertTrue(first.isSheared() && others.stream().allMatch(Sheep::isSheared)
                    && tool.getDamageValue() == 4, "veto spent a sheep or durability");
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
                clearWorld(h);
            }
        });
    }
}
