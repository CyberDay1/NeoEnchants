package com.cyberday1.neoenchants.test;

import static com.cyberday1.neoenchants.test.BlockFixtures.box;
import static com.cyberday1.neoenchants.test.PlayerFixtures.withPlayer;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakArea;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.breakExisting;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.clearWorld;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.inv;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.tool;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.world;
import static com.cyberday1.neoenchants.test.EnchantmentFixtures.worldItems;

import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.Tuning;
import com.cyberday1.neoenchants.test.EnchantmentFixtures.Result;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.slf4j.Logger;

/** Harvester (4.5). Seed accounting is checked per source position, so a seed taken from the wrong plant fails. */
final class HarvesterTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    private HarvesterTests() {}

    static void register(GameTestCatalog catalog) {
        catalog.add("harvester_field", "mid", HarvesterTests::field);
        catalog.add("harvester_mixed_field", "mid", HarvesterTests::mixedField);
        catalog.add("harvester_cap", "mid", HarvesterTests::cap);
        catalog.add("harvester_overlevels", "big", HarvesterTests::overlevels);
        catalog.add("harvester_cocoa_wart", "mid", HarvesterTests::cocoaWart);
        catalog.add("harvester_stems_untouched", "mid", HarvesterTests::stemsUntouched);
        catalog.add("harvester_no_seed_no_replant", "mid", HarvesterTests::noSeed);
        catalog.add("harvester_place_veto", "mid", HarvesterTests::placeVeto);
        ReplantTests.register(catalog);
        catalog.add("harvester_smelter_payment", "mid", HarvesterTests::smelterPayment);
        catalog.add("harvester_hoe_wear", "mid", HarvesterTests::hoeWear);
        catalog.add("harvester_sneak_pull", "mid", HarvesterTests::sneakPull);
    }

    static ItemStack hoe(GameTestHelper h, boolean harvester) {
        return harvester ? tool(h, Items.IRON_HOE, ModEnchantments.HARVESTER, 1) : tool(h, Items.IRON_HOE);
    }

    static BlockState wheat(int age) {
        return Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age);
    }

    static void plantField(GameTestHelper h, List<BlockPos> cells, java.util.function.Function<BlockPos, BlockState> crop) {
        for (BlockPos c : cells) {
            h.setBlock(c.below(), Blocks.FARMLAND);
            h.setBlock(c, crop.apply(c));
        }
    }

    /** Every harvested position: its own seed count dropped by exactly one; untouched positions dropped nothing. */
    static void assertOneSeedEach(GameTestHelper h, Result r, List<BlockPos> harvestedAbs, Item seed) {
        for (BlockPos a : harvestedAbs) {
            int pre = r.pre().count(seed, a);
            int post = r.post().count(seed, a);
            h.assertTrue(pre >= 1 && post == pre - 1, "seed accounting at " + h.relativePos(a) + ": " + pre + " -> " + post);
        }
        int pre = r.pre().count(seed);
        int post = r.post().count(seed);
        h.assertTrue(post == pre - harvestedAbs.size(), "total seeds " + pre + " -> " + post + " for " + harvestedAbs.size() + " plants");
    }

    // ---------------------------------------------------------------- tests

    /**
     * 7x7 wheat field, a quarter immature, carrots next to it: only mature wheat is harvested, each replanted at age 0
     * paying one seed from its own drops; immature wheat and carrots untouched. Controls: plain hoe breaks one and
     * leaves air; an immature origin breaks only itself.
     */
    static void field(GameTestHelper h) {
        List<BlockPos> cells = box(2, 2, 2, 8, 2, 8);
        java.util.function.Predicate<BlockPos> young = c -> (c.getX() * 7 + c.getZ() * 3) % 4 == 1;
        List<BlockPos> carrots = box(2, 2, 9, 8, 2, 9);
        withPlayer(h, p -> {
            plantField(h, cells, c -> wheat(young.test(c) ? 3 : 7));
            plantField(h, carrots, c -> Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));
            BlockPos origin = new BlockPos(2, 2, 2);
            h.assertTrue(!young.test(origin), "fixture: origin immature");
            Result r = breakExisting(h, p, origin, hoe(h, true), null);
            List<BlockPos> harvested = new ArrayList<>();
            for (BlockPos c : cells) {
                BlockState st = h.getBlockState(c);
                if (young.test(c)) {
                    h.assertTrue(st.equals(wheat(3)), "immature wheat touched at " + c + ": " + st);
                } else {
                    h.assertTrue(st.equals(wheat(0)), "mature wheat at " + c + " not replanted: " + st);
                    harvested.add(h.absolutePos(c));
                }
            }
            for (BlockPos c : carrots) {
                h.assertTrue(h.getBlockState(c).is(Blocks.CARROTS) && h.getBlockState(c).getValue(CropBlock.AGE) == 7, "carrot touched at " + c);
            }
            h.assertTrue(r.pre().extra().size() == harvested.size() - 1 && harvested.size() > 30, "harvested " + harvested.size());
            h.assertTrue(r.pre().count(Items.WHEAT) == harvested.size() && world(h, Items.WHEAT) == harvested.size(), "wheat " + world(h, Items.WHEAT));
            assertOneSeedEach(h, r, harvested, Items.WHEAT_SEEDS);
            h.assertTrue(world(h, Items.WHEAT_SEEDS) == r.post().count(Items.WHEAT_SEEDS), "world seeds != buffer after replant");
            h.assertTrue(p.getMainHandItem().getDamageValue() == 0, "crops cost durability");

            clearWorld(h);
            plantField(h, cells, c -> wheat(young.test(c) ? 3 : 7));
            Result plain = breakExisting(h, p, origin, hoe(h, false), null);
            h.assertTrue(h.getBlockState(origin).isAir() && plain.pre().extra().isEmpty(), "control: plain hoe chained or replanted");
            h.assertTrue(plain.pre().drops().isEmpty() && world(h, Items.WHEAT_SEEDS) >= 1, "control: plain seed payout intercepted");

            clearWorld(h);
            BlockPos youngOrigin = cells.stream().filter(young).findFirst().orElseThrow();
            Result y = breakExisting(h, p, youngOrigin, hoe(h, true), null);
            h.assertTrue(h.getBlockState(youngOrigin).isAir() && y.pre().extra().isEmpty(), "immature origin chained or replanted");
            h.assertTrue(world(h, Items.WHEAT_SEEDS) == 1 && worldItems(h) == 1, "immature origin drops " + worldItems(h));
            clearWorld(h);
        });
    }

    /** Cross immature carrots and crops with different maximum ages, but never use a melon stem as a bridge. */
    static void mixedField(GameTestHelper h) {
        List<BlockPos> row = box(2, 2, 4, 10, 2, 4);
        BlockState cocoa = Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.SOUTH);
        List<BlockState> planted = List.of(wheat(7),
            Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 3),
            Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7),
            Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, 7),
            Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, 3),
            Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3),
            cocoa.setValue(CocoaBlock.AGE, 2),
            Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE, 7), wheat(7));
        withPlayer(h, p -> {
            for (int level : new int[] {1, 2}) {
                h.setBlock(row.get(6).south(), Blocks.JUNGLE_LOG);
                for (int i = 0; i < row.size(); i++) {
                    h.setBlock(row.get(i).below(), i == 5 ? Blocks.SOUL_SAND : Blocks.FARMLAND);
                    h.setBlock(row.get(i), planted.get(i));
                }
                Result r = breakExisting(h, p, row.getFirst(), tool(h, Items.IRON_HOE, ModEnchantments.HARVESTER, level), null);
                h.assertTrue(r.pre().extra().size() == (level == 1 ? 0 : 5), "harvest count at level " + level);
                for (int i = 0; i < row.size(); i++) {
                    boolean taken = i == 0 || level == 2 && i >= 2 && i <= 6;
                    BlockState before = planted.get(i);
                    BlockState expected = !taken ? before : i == 6 ? cocoa : before.getBlock().defaultBlockState();
                    h.assertTrue(h.getBlockState(row.get(i)).equals(expected), "level " + level + " crop " + i + ": " + h.getBlockState(row.get(i)));
                    if (taken) {
                        assertOneSeedEach(h, r, List.of(h.absolutePos(row.get(i))), before.getBlock().asItem());
                    }
                }
                h.assertTrue(p.getMainHandItem().getDamageValue() == level - 1, "only cocoa should cost wear");
                clearWorld(h);
            }
        });
    }

    /** 144 mature wheat: exactly the cap is harvested. */
    static void cap(GameTestHelper h) {
        List<BlockPos> cells = box(2, 2, 2, 13, 2, 13);
        withPlayer(h, p -> {
            plantField(h, cells, c -> wheat(7));
            breakArea(h, p, new BlockPos(7, 2, 7), hoe(h, true));
            int young = 0;
            int mature = 0;
            for (BlockPos c : cells) {
                if (h.getBlockState(c).equals(wheat(0))) {
                    young++;
                } else if (h.getBlockState(c).equals(wheat(7))) {
                    mature++;
                }
            }
            h.assertTrue(young == Tuning.HARVEST_CAP && mature == cells.size() - Tuning.HARVEST_CAP, "replanted " + young + ", left " + mature);
            clearWorld(h);
        });
    }

    /** More mature crops than any rank can take, with each row paying a different seed. */
    static void overlevels(GameTestHelper h) {
        List<BlockPos> cells = box(7, 2, 7, 23, 2, 23);
        BlockPos middle = new BlockPos(15, 2, 15);
        withPlayer(h, p -> {
            for (int rank : new int[] {2, 3, 4, 10}) {
                int cap = rank == 2 ? 128 : rank == 3 ? 192 : 256;
                plantField(h, cells, c -> c.getX() % 2 == 0 ? wheat(7) : Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));
                ItemStack hoe = tool(h, Items.IRON_HOE, ModEnchantments.HARVESTER, rank);
                long start = System.nanoTime();
                Result result = breakArea(h, p, middle, hoe);
                if (rank == 4) {
                    if (LOGGER.isInfoEnabled()) {
                        LOGGER.info("NeoEnchants harvester IV: {} crops, {} us including replant and spawn",
                            result.pre().extra().size() + 1, (System.nanoTime() - start) / 1000);
                    }
                }
                List<BlockPos> grain = new ArrayList<>();
                List<BlockPos> carrots = new ArrayList<>();
                for (BlockPos c : cells) {
                    boolean isWheat = c.getX() % 2 == 0;
                    BlockState crop = h.getBlockState(c);
                    h.assertTrue(crop.is(isWheat ? Blocks.WHEAT : Blocks.CARROTS), "missing or wrong crop at " + c);
                    int age = crop.getValue(CropBlock.AGE);
                    if (age == 0) {
                        (isWheat ? grain : carrots).add(h.absolutePos(c));
                    } else {
                        h.assertTrue(age == 7, "partly reset crop at " + c);
                    }
                }
                h.assertTrue(result.pre().extra().size() + 1 == cap && grain.size() + carrots.size() == cap
                    && !grain.isEmpty() && !carrots.isEmpty(), "wrong mixed-field count at " + rank);
                assertOneSeedEach(h, result, grain, Items.WHEAT_SEEDS);
                assertOneSeedEach(h, result, carrots, Items.CARROT);
                clearWorld(h);
            }
            // From one corner, the near border and 31x31 crops exhaust 1024 visited positions.
            BlockPos corner = new BlockPos(0, 2, 0);
            BlockPos far = new BlockPos(31, 2, 31);
            plantField(h, box(0, 2, 0, 31, 2, 31), c -> c.equals(corner) || c.equals(far) ? wheat(7) : wheat(3));
            Result limited = breakArea(h, p, corner, tool(h, Items.IRON_HOE, ModEnchantments.HARVESTER, 10));
            h.assertTrue(limited.pre().extra().isEmpty() && h.getBlockState(corner).equals(wheat(0))
                && h.getBlockState(far).equals(wheat(7)), "raw level X exceeded the field search budget");
            clearWorld(h);
        });
    }

    /**
     * Cocoa around one jungle log (3 mature, 1 immature, one mature a layer up) and a nether wart row with an
     * immature plant in the middle. Mature ones on the origin's layer are harvested and replanted (cocoa keeps its
     * facing); one bean/wart comes off each harvested position's own drops.
     */
    static void cocoaWart(GameTestHelper h) {
        BlockPos log = new BlockPos(4, 2, 4);
        withPlayer(h, p -> {
            for (int y = 1; y <= 4; y++) {
                h.setBlock(new BlockPos(4, y, 4), Blocks.JUNGLE_LOG);
            }
            Direction[] faces = {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};
            int[] ages = {2, 2, 1, 2};
            List<BlockPos> pods = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                BlockPos pod = log.relative(faces[i]);
                pods.add(pod);
                h.setBlock(pod, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, faces[i].getOpposite()).setValue(CocoaBlock.AGE, ages[i]));
            }
            BlockPos upper = log.above().relative(Direction.EAST);
            BlockState upperState = Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.WEST).setValue(CocoaBlock.AGE, 2);
            h.setBlock(upper, upperState);
            Result r = breakExisting(h, p, pods.get(0), hoe(h, true), null);
            List<BlockPos> harvested = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                BlockState st = h.getBlockState(pods.get(i));
                BlockState expect = Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, faces[i].getOpposite()).setValue(CocoaBlock.AGE, ages[i] == 2 ? 0 : 1);
                h.assertTrue(st.equals(expect), "pod " + faces[i] + ": " + st);
                if (ages[i] == 2) {
                    harvested.add(h.absolutePos(pods.get(i)));
                }
            }
            h.assertTrue(h.getBlockState(upper).equals(upperState), "pod on another layer touched");
            h.assertTrue(r.pre().count(Items.COCOA_BEANS) == 9, "beans " + r.pre().count(Items.COCOA_BEANS));
            assertOneSeedEach(h, r, harvested, Items.COCOA_BEANS);
            h.assertTrue(p.getMainHandItem().getDamageValue() == 3, "cocoa durability " + p.getMainHandItem().getDamageValue());

            clearWorld(h);
            int[] wart = {3, 3, 1, 3, 3};
            List<BlockPos> row = new ArrayList<>();
            for (int i = 0; i < wart.length; i++) {
                BlockPos c = new BlockPos(2 + i, 2, 9);
                row.add(c);
                h.setBlock(c.below(), Blocks.SOUL_SAND);
                h.setBlock(c, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, wart[i]));
            }
            Result w = breakExisting(h, p, row.get(0), hoe(h, true), null);
            List<BlockPos> warts = new ArrayList<>();
            for (int i = 0; i < wart.length; i++) {
                int age = h.getBlockState(row.get(i)).getValue(NetherWartBlock.AGE);
                h.assertTrue(h.getBlockState(row.get(i)).is(Blocks.NETHER_WART) && age == (wart[i] == 3 ? 0 : 1), "wart " + i + " age " + age);
                if (wart[i] == 3) {
                    warts.add(h.absolutePos(row.get(i)));
                }
            }
            assertOneSeedEach(h, w, warts, Items.NETHER_WART);
            clearWorld(h);
        });
    }

    /** Mature melon/pumpkin stems beside a mature wheat row are not harvested; a stem broken with Harvester breaks alone and stays gone. */
    static void stemsUntouched(GameTestHelper h) {
        withPlayer(h, p -> {
            List<BlockPos> row = box(2, 2, 4, 6, 2, 4);
            plantField(h, row, c -> wheat(7));
            BlockPos melon = new BlockPos(4, 2, 5);
            BlockPos pumpkin = new BlockPos(4, 2, 3);
            plantField(h, List.of(melon), c -> Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE, 7));
            plantField(h, List.of(pumpkin), c -> Blocks.PUMPKIN_STEM.defaultBlockState().setValue(StemBlock.AGE, 7));
            Result r = breakExisting(h, p, row.get(0), hoe(h, true), null);
            h.assertTrue(r.pre().extra().size() == 4, "wheat row " + r.pre().extra().size());
            h.assertTrue(h.getBlockState(melon).is(Blocks.MELON_STEM) && h.getBlockState(pumpkin).is(Blocks.PUMPKIN_STEM), "stem touched");
            clearWorld(h);
            Result s = breakExisting(h, p, melon, hoe(h, true), null);
            h.assertTrue(h.getBlockState(melon).isAir() && s.pre().extra().isEmpty(), "stem chained or replanted");
            h.assertTrue(h.getBlockState(pumpkin).is(Blocks.PUMPKIN_STEM), "pumpkin stem chained from melon stem");
            clearWorld(h);
        });
    }

    /**
     * Three mature wheat; a hook strips the seeds from the middle plant's drops before the session closes. The middle
     * stays empty; the outer two are replanted with their own seed. Control: same row without the hook replants all 3.
     */
    static void noSeed(GameTestHelper h) {
        List<BlockPos> row = box(3, 2, 4, 5, 2, 4);
        withPlayer(h, p -> {
            plantField(h, row, c -> wheat(7));
            BlockPos mid = h.absolutePos(row.get(1));
            p.getInventory().setItem(14, new ItemStack(Items.WHEAT_SEEDS, 7));
            Result r = breakExisting(h, p, row.get(0), hoe(h, true),
                s -> s.drops.removeIf(d -> d.source().equals(mid) && d.stack().is(Items.WHEAT_SEEDS)));
            h.assertTrue(h.getBlockState(row.get(1)).isAir(), "seedless plant replanted: " + h.getBlockState(row.get(1)));
            h.assertTrue(inv(p, Items.WHEAT_SEEDS) == 7, "replant took inventory seeds");
            h.assertTrue(h.getBlockState(row.get(0)).equals(wheat(0)) && h.getBlockState(row.get(2)).equals(wheat(0)), "outer plants not replanted");
            assertOneSeedEach(h, r, List.of(h.absolutePos(row.get(0)), h.absolutePos(row.get(2))), Items.WHEAT_SEEDS);
            clearWorld(h);
            plantField(h, row, c -> wheat(7));
            breakExisting(h, p, row.get(0), hoe(h, true), null);
            for (BlockPos c : row) {
                h.assertTrue(h.getBlockState(c).equals(wheat(0)), "control: " + c + " not replanted");
            }
            clearWorld(h);
        });
    }

    static void placeVeto(GameTestHelper h) {
        List<BlockPos> row = box(3, 2, 4, 5, 2, 4);
        plantField(h, row, c -> wheat(7));
        BlockPos mid = h.absolutePos(row.get(1));
        withPlayer(h, p -> {
            List<BlockPos> attempted = new ArrayList<>();
            Consumer<BlockEvent.EntityPlaceEvent> veto = e -> {
                if (e.getEntity() != p || !e.getPlacedBlock().equals(wheat(0))) { return; }
                attempted.add(e.getPos());
                if (e.getPos().equals(mid)) {
                    e.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, veto);
            try {
                Result r = breakExisting(h, p, row.get(0), hoe(h, true), null);
                h.assertTrue(attempted.size() == 3 && attempted.contains(mid), "placement events " + attempted);
                h.assertTrue(h.getBlockState(row.get(1)).isAir(), "placement veto ignored");
                h.assertTrue(h.getBlockState(row.get(0)).equals(wheat(0)) && h.getBlockState(row.get(2)).equals(wheat(0)), "other replants lost");
                h.assertTrue(r.pre().count(Items.WHEAT_SEEDS, mid) == r.post().count(Items.WHEAT_SEEDS, mid), "seed spent despite veto");
                assertOneSeedEach(h, r, List.of(h.absolutePos(row.get(0)), h.absolutePos(row.get(2))), Items.WHEAT_SEEDS);
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            clearWorld(h);
        });
    }

    /** Simulate a multitool accepting both enchantments. A veto leaves every potato available for smelting. */
    static void smelterPayment(GameTestHelper h) {
        List<BlockPos> row = box(3, 2, 4, 5, 2, 4);
        var potatoes = Blocks.POTATOES.defaultBlockState();
        plantField(h, row, c -> potatoes.setValue(CropBlock.AGE, 7));
        BlockPos denied = h.absolutePos(row.get(1));
        withPlayer(h, p -> {
            var multitool = tool(h, Items.IRON_HOE, ModEnchantments.HARVESTER, 1, ModEnchantments.SMELTER, 1);
            Consumer<BlockEvent.EntityPlaceEvent> veto = e -> {
                if (e.getEntity() == p && denied.equals(e.getPos())) { e.setCanceled(true); }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, veto);
            try {
                Result r = breakExisting(h, p, row.getFirst(), multitool, null);
                for (BlockPos cell : row) {
                    BlockPos pos = h.absolutePos(cell);
                    int cost = pos.equals(denied) ? 0 : 1;
                    int raw = r.pre().count(Items.POTATO, pos);
                    h.assertTrue(cost == 0 ? h.getBlockState(cell).isAir() : h.getBlockState(cell) == potatoes, "potato replant " + cell);
                    h.assertTrue(raw > 0 && r.post().count(Items.BAKED_POTATO, pos) == raw - cost
                        && r.post().count(Items.POTATO, pos) == 0, "potato payment " + cell);
                }
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            clearWorld(h);
        });
    }

    static void hoeWear(GameTestHelper h) {
        withPlayer(h, p -> {
            List<BlockPos> row = box(3, 2, 4, 5, 2, 4);
            ItemStack hoe = BlockFixtures.withWear(hoe(h, true), 2);
            hoe.setDamageValue(hoe.getMaxDamage() - 4);
            for (BlockPos c : row) {
                h.setBlock(c.north(), Blocks.JUNGLE_LOG);
                h.setBlock(c, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.NORTH).setValue(CocoaBlock.AGE, 2));
            }
            Result r = breakExisting(h, p, row.get(0), hoe, null);
            h.assertTrue(r.pre().extra().isEmpty() && hoe.getMaxDamage() - hoe.getDamageValue() == 2, "chained cocoa wore out the hoe");
            clearWorld(h);
            plantField(h, row, c -> wheat(7));
            r = breakExisting(h, p, row.get(0), hoe, null);
            h.assertTrue(r.pre().extra().size() == 2 && hoe.getMaxDamage() - hoe.getDamageValue() == 2, "zero-hardness crops stopped or cost wear");
            clearWorld(h);

            BlockState pod = Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.NORTH).setValue(CocoaBlock.AGE, 2);
            for (int i = 0; i < row.size(); i++) {
                h.setBlock(row.get(i), i == 1 ? pod : wheat(7));
            }
            ItemStack mixed = tool(h, Items.IRON_HOE, ModEnchantments.HARVESTER, 2);
            mixed.setDamageValue(mixed.getMaxDamage() - 1);
            r = breakExisting(h, p, row.getFirst(), mixed, null);
            h.assertTrue(r.pre().extra().size() == 1 && h.getBlockState(row.get(1)).equals(pod)
                && h.getBlockState(row.getLast()).equals(wheat(0)), "worn hoe should spare cocoa and take the free wheat");
            clearWorld(h);
            h.setBlock(row.getFirst(), wheat(7));
            r = breakExisting(h, p, row.get(1), mixed, null);
            h.assertTrue(mixed.isEmpty() && r.pre().extra().isEmpty() && h.getBlockState(row.getFirst()).equals(wheat(7)), "broken hoe still harvested");
            h.assertTrue(h.getBlockState(row.get(1)) == pod.setValue(CocoaBlock.AGE, 0), "last-point cocoa cut lost its replant");
            assertOneSeedEach(h, r, List.of(h.absolutePos(row.get(1))), Items.COCOA_BEANS);
            clearWorld(h);
        });
    }

    /** Sneaking leaves Harvester on. With Ender-Pull every item lands in the inventory and totals match the buffer. */
    static void sneakPull(GameTestHelper h) {
        List<BlockPos> cells = box(3, 2, 3, 5, 2, 5);
        withPlayer(h, p -> {
            plantField(h, cells, c -> wheat(7));
            p.setShiftKeyDown(true);
            Result r;
            try {
                r = breakExisting(h, p, cells.get(0), tool(h, Items.IRON_HOE, ModEnchantments.HARVESTER, 1, ModEnchantments.ENDER_PULL, 1), null);
            } finally {
                p.setShiftKeyDown(false);
            }
            for (BlockPos c : cells) {
                h.assertTrue(h.getBlockState(c).equals(wheat(0)), "sneaking: " + c + " not harvested");
            }
            h.assertTrue(inv(p, Items.WHEAT) == 9 && inv(p, Items.WHEAT_SEEDS) == r.pre().count(Items.WHEAT_SEEDS) - 9, "inventory " + inv(p, Items.WHEAT) + "/" + inv(p, Items.WHEAT_SEEDS));
            h.assertTrue(worldItems(h) == 0, "items in world");
            clearWorld(h);
        });
    }
}
