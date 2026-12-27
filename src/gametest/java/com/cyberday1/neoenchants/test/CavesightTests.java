package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.PlayerFixtures.rejoinPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.removePlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.survivalPlayer;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;

import com.cyberday1.neoenchants.common.Cavesight;
import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Cavesight: where it works, and that it leaves other Night Vision alone. Light needs a few ticks after building. */
final class CavesightTests {
    private static final int LIGHT_DELAY = 40;
    private static final BlockPos CAVE = new BlockPos(3, 2, 3);
    private static final BlockPos OPEN = new BlockPos(3, 2, 10);

    private CavesightTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("cavesight_where", "big", GameTestCatalog.Environment.OPEN_SKY, CavesightTests::where);
        catalog.add("cavesight_dimensions", "empty", CavesightTests::dimensions);
        catalog.add("cavesight_effect", "big", GameTestCatalog.Environment.OPEN_SKY, CavesightTests::effect);
        catalog.add("cavesight_potions", "big", GameTestCatalog.Environment.OPEN_SKY, CavesightTests::potions);
        catalog.add("cavesight_relog", "big", GameTestCatalog.Environment.OPEN_SKY, CavesightTests::relog);
        catalog.add("cavesight_denied_renewal", "big", GameTestCatalog.Environment.OPEN_SKY, CavesightTests::deniedRenewal);
    }

    /** 3x3 stone pillar up to {@code top}, two blocks of air at {@code feet}, {@code above} filling the middle over them. */
    private static void pillar(ServerLevel level, BlockPos feet, int top, Block above) {
        for (int y = -1; y <= top; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    boolean mid = x == 0 && z == 0;
                    Block b = mid && (y == 0 || y == 1) ? (above == Blocks.WATER ? above : Blocks.AIR) : mid && y > 1 ? above : Blocks.STONE;
                    level.setBlock(feet.offset(x, y, z), b.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static boolean at(GameTestHelper h, BlockPos feet) {
        return Cavesight.underground(h.getLevel(), h.absolutePos(feet).above());
    }

    private static boolean dark(GameTestHelper h, BlockPos feet) {
        return h.getLevel().getBrightness(LightLayer.SKY, h.absolutePos(feet).above()) == 0;
    }

    static void where(GameTestHelper h) {
        BlockPos deep = new BlockPos(3, 2, 3);
        BlockPos edge = deep.east(5);
        BlockPos shallow = deep.east(10);
        BlockPos shaft = deep.east(15);
        BlockPos sea = deep.east(20);
        BlockPos leaves = deep.offset(20, 0, 10);
        pillar(h.getLevel(), h.absolutePos(deep), 14, Blocks.STONE);
        pillar(h.getLevel(), h.absolutePos(edge), 8, Blocks.STONE); // surface exactly 8 above the eyes
        pillar(h.getLevel(), h.absolutePos(shallow), 7, Blocks.STONE);
        pillar(h.getLevel(), h.absolutePos(shaft), 14, Blocks.AIR);
        pillar(h.getLevel(), h.absolutePos(sea), 24, Blocks.WATER);
        pillar(h.getLevel(), h.absolutePos(leaves), 24, Blocks.OAK_LEAVES);
        // Skylight propagates asynchronously across the six columns. Wait only for the fixture,
        // then check the enchantment once. The GameTest timeout bounds the wait.
        BlockPos eyes = h.absolutePos(deep).above();
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(dark(h, deep), "deep cave sky light " + h.getLevel().getBrightness(LightLayer.SKY, eyes));
            h.assertTrue(dark(h, edge) && dark(h, shallow), "stone shelters still lit");
            h.assertTrue(dark(h, sea) && dark(h, leaves), "water or leaf column still lit");
            h.assertTrue(!dark(h, shaft) && !dark(h, OPEN), "shaft or open ground still dark");
        }).thenExecute(() -> {
            int floorDepth = h.getLevel().getHeight(Heightmap.Types.OCEAN_FLOOR, eyes.getX(), eyes.getZ()) - eyes.getY();
            int solidDepth = h.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, eyes.getX(), eyes.getZ()) - eyes.getY();
            h.assertTrue(at(h, deep), "deep cave sky light " + h.getLevel().getBrightness(LightLayer.SKY, eyes)
                + ", floor depth " + floorDepth + ", solid depth " + solidDepth);
            h.assertTrue(at(h, edge), "exactly 8 blocks down");
            h.assertTrue(dark(h, shallow) && !at(h, shallow), "7 blocks down, like a windowless house: sky light "
                + h.getLevel().getBrightness(LightLayer.SKY, h.absolutePos(shallow).above()) + ", surface " + (h.getLevel().getHeight(Heightmap.Types.OCEAN_FLOOR,
                h.absolutePos(shallow).getX(), h.absolutePos(shallow).getZ()) - h.absolutePos(shallow).getY() - 1));
            h.assertTrue(!dark(h, shaft) && !at(h, shaft), "open shaft");
            h.assertTrue(dark(h, sea) && !at(h, sea), "deep water");
            h.assertTrue(dark(h, leaves) && !at(h, leaves), "under leaves");
            h.assertTrue(!at(h, OPEN), "open ground");
            h.assertTrue(!Cavesight.underground(h.getLevel(), h.absolutePos(OPEN).above(), 2), "level II on open ground");
        }).thenSucceed();
    }

    static void dimensions(GameTestHelper h) {
        BlockPos feet = new BlockPos(1000, 70, 1000);
        for (ResourceKey<Level> key : java.util.List.of(Level.NETHER, Level.END, Level.OVERWORLD)) {
            ServerLevel level = h.getLevel().getServer().getLevel(key);
            h.assertTrue(level != null, key + " not loaded");
            level.setChunkForced(62, 62, true);
            pillar(level, feet, 14, Blocks.STONE);
            // An open space under a distant roof, and a shallow shelter below that same roof.
            for (BlockPos test : java.util.List.of(feet.east(3), feet.east(6))) {
                pillar(level, test, 18, Blocks.AIR);
                level.setBlock(test.above(19), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(feet.east(6).above(2), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        h.runAfterDelay(LIGHT_DELAY, () -> {
            for (ResourceKey<Level> key : java.util.List.of(Level.NETHER, Level.END, Level.OVERWORLD)) {
                ServerLevel level = h.getLevel().getServer().getLevel(key);
                h.assertTrue(level.getBrightness(LightLayer.SKY, feet.above()) == 0
                    && level.getHeight(Heightmap.Types.OCEAN_FLOOR, 1000, 1000) - 71 >= 8, "setup in " + key);
                h.assertTrue(Cavesight.underground(level, feet.above()) == (key == Level.OVERWORLD), "wrong in " + key);
                h.assertTrue(Cavesight.underground(level, feet.above(), 2), "level II failed underground in " + key);
                if (key != Level.OVERWORLD) {
                    h.assertTrue(!Cavesight.underground(level, feet.east(3).above(), 2), "distant roof in " + key);
                    h.assertTrue(!Cavesight.underground(level, feet.east(6).above(), 2), "thin shelter in " + key);
                }
                level.setChunkForced(62, 62, false);
            }
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- effect

    private static MobEffectInstance nv(ServerPlayer p) {
        return p.getEffect(MobEffects.NIGHT_VISION);
    }

    private static int left(ServerPlayer p) {
        return nv(p) == null ? 0 : nv(p).getDuration();
    }

    /** Real player ticks at {@code feet}; returns the lowest Night Vision duration seen, 0 if it was ever missing. */
    private static int stay(GameTestHelper h, ServerPlayer p, BlockPos feet, int ticks) {
        BlockPos b = h.absolutePos(feet);
        int low = Integer.MAX_VALUE;
        for (int i = 0; i < ticks; i++) {
            p.setPos(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
            p.doTick();
            low = Math.min(low, left(p));
        }
        return low;
    }

    private static void potion(ServerPlayer p, int ticks) {
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks));
    }

    private static void inCave(GameTestHelper h, Consumer<ServerPlayer> body) {
        pillar(h.getLevel(), h.absolutePos(CAVE), 14, Blocks.STONE);
        h.runAfterDelay(LIGHT_DELAY, () -> withPlayer(h, p -> {
            p.setItemSlot(EquipmentSlot.HEAD, tool(h, Items.TURTLE_HELMET, ModEnchantments.CAVESIGHT, 1));
            body.accept(p);
        }));
    }

    static void effect(GameTestHelper h) {
        inCave(h, p -> {
            ItemStack helmet = p.getItemBySlot(EquipmentSlot.HEAD);
            h.assertTrue(stay(h, p, OPEN, 30) == 0 && nv(p) == null, "on in the open");
            stay(h, p, CAVE, 10);
            h.assertTrue(nv(p) != null && !nv(p).isVisible(), "not on underground, or with particles");
            h.assertTrue(stay(h, p, CAVE, 1000) >= 200, "would flicker underground");
            h.assertTrue(stay(h, p, OPEN, 50) >= 200, "no grace period, or flicker in it");
            h.assertTrue(stay(h, p, CAVE, 100) >= 200, "went off despite coming back in time");
            stay(h, p, OPEN, 80);
            h.assertTrue(nv(p) == null, "still on after the grace period");

            stay(h, p, CAVE, 10);
            h.assertTrue(nv(p) != null, "did not come back");
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            stay(h, p, CAVE, 10);
            h.assertTrue(nv(p) == null, "on after the helmet came off");
            hand(p, helmet);
            stay(h, p, CAVE, 20);
            h.assertTrue(nv(p) == null, "on from a helmet in the hand");

            // Saved with the player: a relogged player is new to us but must not keep it.
            ServerPlayer back = survivalPlayer(h);
            try {
                back.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
                stay(h, back, OPEN, 1);
                h.assertTrue(nv(back) == null, "left over after a relog");
            } finally {
                removePlayer(back);
            }
        });
    }

    private static void hand(ServerPlayer p, ItemStack stack) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
    }

    static void potions(GameTestHelper h) {
        inCave(h, p -> {
            potion(p, 3600); // drunk before
            stay(h, p, CAVE, 100);
            stay(h, p, OPEN, 200);
            h.assertTrue(left(p) == 3300 && nv(p).isVisible() && nv(p).showIcon(), "potion drunk before: " + nv(p));
            p.removeAllEffects();

            stay(h, p, CAVE, 50);
            potion(p, 3600); // drunk during
            stay(h, p, CAVE, 100);
            stay(h, p, OPEN, 200);
            h.assertTrue(left(p) == 3300 && nv(p).isVisible(), "potion drunk during: " + nv(p));
            p.removeAllEffects();

            stay(h, p, OPEN, 20);
            potion(p, 300); // runs out underground
            h.assertTrue(stay(h, p, CAVE, 500) >= 200, "flicker when the potion ran out");
            stay(h, p, OPEN, 80);
            h.assertTrue(nv(p) == null, "still on after the potion ran out: " + nv(p));

            potion(p, 300); // nearly out, then back up: the rest of the potion is kept
            stay(h, p, CAVE, 100);
            h.assertTrue(left(p) > 200, "not taken over: " + nv(p));
            stay(h, p, OPEN, 80);
            h.assertTrue(left(p) >= 119 && left(p) <= 121 && nv(p).isVisible(), "rest of the potion: " + nv(p));
            p.removeAllEffects();

            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1));
            stay(h, p, CAVE, 100);
            stay(h, p, OPEN, 100);
            h.assertTrue(nv(p) != null && nv(p).isInfiniteDuration(), "infinite Night Vision touched");
            p.removeAllEffects();
            stay(h, p, CAVE, 10);
            h.assertTrue(nv(p) != null, "not back after milk");
        });
    }

    static void deniedRenewal(GameTestHelper h) {
        inCave(h, p -> {
            potion(p, 219);
            stay(h, p, CAVE, 180);
            h.assertTrue(left(p) > 219 && !nv(p).showIcon(), "potion not covered");
            int[] denied = {0};
            Consumer<MobEffectEvent.Applicable> veto = e -> {
                if (e.getEntity() == p && e.getEffectInstance().getEffect().equals(MobEffects.NIGHT_VISION)) {
                    denied[0]++;
                    e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, MobEffectEvent.Applicable.class, veto);
            try {
                stay(h, p, CAVE, 20);
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            h.assertTrue(denied[0] > 0, "no renewal attempted");
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            stay(h, p, CAVE, 10);
            h.assertTrue(left(p) == 9 && nv(p).showIcon(), "lost potion after denied renewal: " + nv(p));
        });
    }

    static void relog(GameTestHelper h) {
        pillar(h.getLevel(), h.absolutePos(CAVE), 14, Blocks.STONE);
        h.runAfterDelay(LIGHT_DELAY, () -> {
            ServerPlayer p = survivalPlayer(h);
            try {
                p.setItemSlot(EquipmentSlot.HEAD, tool(h, Items.TURTLE_HELMET, ModEnchantments.CAVESIGHT, 1));
                potion(p, 300);
                stay(h, p, CAVE, 100);
                h.assertTrue(left(p) > 200 && !nv(p).showIcon(), "potion not covered by Cavesight");
                p = rejoinPlayer(h, p);
                stay(h, p, OPEN, 80);
                h.assertTrue(left(p) == 120 && nv(p).showIcon() && nv(p).isVisible(), "lost potion after reload: " + nv(p));

                // Renew the helmet effect before the original potion expires, then reload mid-grant.
                p.removeAllEffects();
                potion(p, 219);
                stay(h, p, CAVE, 200);
                h.assertTrue(left(p) > 300, "Cavesight did not renew");
                p = rejoinPlayer(h, p);
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                stay(h, p, CAVE, 5);
                h.assertTrue(left(p) == 14 && nv(p).showIcon(), "potion time after renewal: " + nv(p));
            } finally {
                removePlayer(p);
            }
            h.succeed();
        });
    }
}
