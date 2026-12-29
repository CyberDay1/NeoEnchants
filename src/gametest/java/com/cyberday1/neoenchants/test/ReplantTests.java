package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.HarvesterTests.assertOneSeedEach;
import static com.cyberday1.neoenchants.test.HarvesterTests.hoe;
import static com.cyberday1.neoenchants.test.HarvesterTests.plantField;
import static com.cyberday1.neoenchants.test.HarvesterTests.wheat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A placement listener runs with the new crop staged but no seed charged yet. */
final class ReplantTests {
    private enum Change { DIMENSION, DISCONNECT, RESPAWN, MOVE, SWAP, RANK, MODE, BUILD, NEARBY }

    private ReplantTests() {}

    static void register(GameTestCatalog catalog) {
        for (Change change : Change.values()) {
            catalog.add("harvester_place_" + change.name().toLowerCase(Locale.ROOT), "mid", h -> interrupt(h, change));
        }
    }

    private static void interrupt(GameTestHelper h, Change change) {
        var row = box(3, 2, 4, 5, 2, 4);
        plantField(h, row, c -> wheat(7));
        var positions = row.stream().map(h::absolutePos).toList();
        var origin = positions.getFirst();
        var server = h.getLevel().getServer();
        var tool = hoe(h, true);
        var attempted = new ArrayList<BlockPos>();
        var p = PlayerFixtures.survivalPlayer(h);
        ServerPlayer[] current = {p};
        Consumer<BlockEvent.EntityPlaceEvent> listener = event -> {
            if (event.getEntity() != p || event.getPlacedBlock() != wheat(0)) { return; }
            attempted.add(event.getPos());
            if (attempted.size() != 2) { return; }
            switch (change) {
                case DIMENSION -> PlayerFixtures.travelTo(p, server.getLevel(Level.NETHER), new BlockPos(origin.getX(), 80, origin.getZ()));
                case DISCONNECT -> p.connection.getConnection().channel().close().syncUninterruptibly();
                case RESPAWN -> current[0] = server.getPlayerList().respawn(p, true, Entity.RemovalReason.CHANGED_DIMENSION);
                case MOVE -> p.setPos(Vec3.atCenterOf(origin.south(20)));
                case SWAP -> PlayerFixtures.hold(p, tool.copy());
                case RANK -> tool.remove(DataComponents.ENCHANTMENTS);
                case MODE -> p.setGameMode(GameType.CREATIVE);
                case BUILD -> p.getAbilities().mayBuild = false;
                case NEARBY -> p.setPos(Vec3.atCenterOf(origin.south()));
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, listener);
        try {
            p.setPos(Vec3.atCenterOf(origin));
            var result = breakExisting(h, p, row.getFirst(), tool, null);
            boolean nearby = change == Change.NEARBY;
            h.assertTrue(result.pre().extra().size() == 2 && attempted.equals(positions.subList(0, nearby ? 3 : 2)),
                "unexpected placement attempts after " + change + " " + attempted);
            for (int i = 0; i < row.size(); i++) {
                var state = h.getBlockState(row.get(i));
                h.assertTrue(i == 0 || nearby ? state == wheat(0) : state.isAir(), "wrong crop after " + change + " at " + row.get(i));
            }
            assertOneSeedEach(h, result, nearby ? positions : List.of(origin), Items.WHEAT_SEEDS);
            h.assertTrue(world(h, Items.WHEAT) == row.size() && world(h, Items.WHEAT_SEEDS) == result.post().count(Items.WHEAT_SEEDS),
                "lost harvest or seed refund after " + change);
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
            PlayerFixtures.removePlayer(current[0]);
            clearWorld(h);
        }
        h.succeed();
    }
}
