//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.common.ModEnchantments.AIR_RESERVES;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.AT;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static net.minecraft.world.effect.MobEffects.BREATH_OF_THE_NAUTILUS;
import static net.minecraft.world.entity.EquipmentSlot.BODY;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

final class AirReservesTests {
    private AirReservesTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("air_reserves_dive", "empty", AirReservesTests::dive);
        catalog.add("air_reserves_zombie", "empty", AirReservesTests::zombie);
        catalog.add("air_reserves_controls", "empty", AirReservesTests::controls);
        catalog.add("air_reserves_existing", "empty", AirReservesTests::existing);
    }

    private static AbstractNautilus ride(GameTestHelper h, ServerPlayer p, String id, ItemStack armor) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.stream()
            .filter(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString().equals("minecraft:" + id)).findFirst().orElseThrow();
        AbstractNautilus mount = (AbstractNautilus) h.spawn(type, AT);
        mount.tame(p);
        mount.setNoAi(true);
        mount.setItemSlot(BODY, armor);
        h.assertTrue(p.startRiding(mount), "failed to ride " + id);
        mount.tick();
        h.assertTrue(duration(p) == 60, "vanilla mounted Breath changed");
        return mount;
    }

    private static int duration(ServerPlayer p) {
        MobEffectInstance current = p.getEffect(BREATH_OF_THE_NAUTILUS);
        return current == null ? 0 : current.getDuration();
    }

    private static void dive(GameTestHelper h) {
        withPlayer(h, p -> {
            ride(h, p, "nautilus", tool(h, Items.COPPER_NAUTILUS_ARMOR, AIR_RESERVES, 1));
            p.setAirSupply(87);
            p.stopRiding();
            h.assertTrue(!p.isPassenger() && duration(p) == 200 && p.getAirSupply() == 87, "wrong rank I duration or air refill");

            BlockPos pool = new BlockPos(3, 1, 3);
            for (int y = 0; y < 3; y++) h.setBlock(pool.above(y), Blocks.WATER);
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(pool)));
            for (int i = 0; i < 200; i++) p.baseTick();
            h.assertTrue(!p.hasEffect(BREATH_OF_THE_NAUTILUS) && p.getAirSupply() == 87, "Breath did not pause air for exactly 200 ticks");
            p.baseTick();
            h.assertTrue(p.getAirSupply() == 86, "air consumption did not resume underwater");
        });
    }

    private static void zombie(GameTestHelper h) {
        withPlayer(h, p -> {
            for (int rank : new int[] {2, 3, 4, 5, 255}) {
                var mount = ride(h, p, "zombie_nautilus", tool(h, Items.NETHERITE_NAUTILUS_ARMOR, AIR_RESERVES, rank));
                p.setAirSupply(73);
                p.stopRiding();
                h.assertTrue(!p.isPassenger() && duration(p) == Math.min(rank, 5) * 200 && p.getAirSupply() == 73,
                    "wrong Breath duration or air supply at level " + rank);
                p.removeEffect(BREATH_OF_THE_NAUTILUS);
                mount.discard();
            }
        });
    }

    private static void controls(GameTestHelper h) {
        withPlayer(h, p -> {
            AbstractNautilus mount = ride(h, p, "nautilus", tool(h, Items.GOLDEN_NAUTILUS_ARMOR, AIR_RESERVES, 2));
            Consumer<EntityMountEvent> veto = event -> {
                if (event.isDismounting() && event.getEntityMounting() == p) event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, EntityMountEvent.class, veto);
            try {
                p.stopRiding();
                h.assertTrue(p.getVehicle() == mount && duration(p) == 60, "vetoed dismount extended Breath");
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            mount.setItemSlot(BODY, new ItemStack(Items.GOLDEN_NAUTILUS_ARMOR));
            p.stopRiding();
            h.assertTrue(!p.isPassenger() && duration(p) == 60, "plain armor extended Breath");
            h.assertTrue(p.startRiding(mount), "failed to remount");
            mount.setItemSlot(BODY, tool(h, Items.WOLF_ARMOR, AIR_RESERVES, 255));
            p.stopRiding();
            h.assertTrue(duration(p) == 60, "an unsupported body item extended Breath");
        });
    }

    private static void existing(GameTestHelper h) {
        withPlayer(h, p -> {
            AbstractNautilus mount = ride(h, p, "nautilus", tool(h, Items.IRON_NAUTILUS_ARMOR, AIR_RESERVES, 2));
            p.addEffect(new MobEffectInstance(BREATH_OF_THE_NAUTILUS, 4, 2, false, false, false));
            p.stopRiding();
            MobEffectInstance stronger = p.getEffect(BREATH_OF_THE_NAUTILUS);
            h.assertTrue(duration(p) == 4 && stronger.getAmplifier() == 2 && !stronger.isVisible() && !stronger.showIcon(),
                "overwrote or extended stronger Breath");
            for (int i = 0; i < 4; i++) p.baseTick();
            h.assertTrue(duration(p) == 396 && p.getEffect(BREATH_OF_THE_NAUTILUS).getAmplifier() == 0, "missing weaker reserve after stronger Breath");
            p.addEffect(new MobEffectInstance(BREATH_OF_THE_NAUTILUS, 800, 0));
            h.assertTrue(p.startRiding(mount, true, true), "failed to remount");
            p.stopRiding();
            h.assertTrue(duration(p) == 800, "shortened or stacked a longer effect");
        });
    }
}
*///?}
