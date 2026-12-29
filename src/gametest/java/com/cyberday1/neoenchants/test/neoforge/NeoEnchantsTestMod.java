package com.cyberday1.neoenchants.test.neoforge;

import com.cyberday1.neoenchants.api.NeoEnchantsApi;
import com.cyberday1.neoenchants.test.CountingAxe;
import com.cyberday1.neoenchants.test.GameTestCatalog;
//? if >=1.21.5 {
/*import com.cyberday1.neoenchants.test.neoforge.registry.NeoForgeGameTests;
*///?} else {
import com.cyberday1.neoenchants.test.neoforge.legacy.NeoForgeGameTests;
//?}
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Dev-only test mod (gametest source set). */
@Mod("neoenchants_test")
public final class NeoEnchantsTestMod {
    public NeoEnchantsTestMod(IEventBus modBus, Dist dist) {
        // The preview client joins a packaged server with no test mod or extra registry entries.
        if (dist == Dist.DEDICATED_SERVER) {
            CountingAxe.register(modBus);
        }
        if (GameTestCatalog.restrictedPolicy()) {
            // A second mod cannot lift the pack's cap. It can tighten it or withdraw its own veto.
            NeoEnchantsApi.setLimit("test_a", "neoenchants:vein_mine", 9);
            NeoEnchantsApi.setLimit("test_b", "vein_mine", 0);
            NeoEnchantsApi.clearLimit("test_b", "vein_mine");
            NeoEnchantsApi.setLimit("test_a", "cultivator", 2);
            NeoEnchantsApi.setLimit("test_b", "cultivator", 4);
            NeoEnchantsApi.setLimit("test_a", "harvester", 0);
        }
        NeoForgeGameTests.register(modBus);
    }

    /** Renamed in NeoForge 26.1.2.21-beta, in the middle of one node's range. */
    public static Class<? extends BlockEvent> breakEvent() {
        String base = "net.neoforged.neoforge.event.level.";
        try {
            return Class.forName(base + "block.BreakBlockEvent").asSubclass(BlockEvent.class);
        } catch (ClassNotFoundException renamed) {
            try {
                return Class.forName(base + "BlockEvent$BreakEvent").asSubclass(BlockEvent.class);
            } catch (ClassNotFoundException e) {
                e.addSuppressed(renamed);
                throw new IllegalStateException("Neither NeoForge block break event is available", e);
            }
        }
    }
}
