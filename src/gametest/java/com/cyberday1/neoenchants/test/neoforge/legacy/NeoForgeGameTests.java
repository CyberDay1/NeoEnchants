package com.cyberday1.neoenchants.test.neoforge.legacy;

import com.cyberday1.neoenchants.test.GameTestCatalog.Environment;
import com.cyberday1.neoenchants.test.GameTestCatalog;
import java.util.List;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** Pre-1.21.5 test discovery. Each function retains its individual name and structure. */
public final class NeoForgeGameTests {
    private NeoForgeGameTests() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterGameTestsEvent event) -> event.register(NeoForgeGameTests.class));
    }

    @GameTestGenerator
    public static List<TestFunction> scenarios() {
        return GameTestCatalog.selected().stream().map(test -> new TestFunction(
            test.environment() == Environment.NATURAL_TICK ? "natural_tick" : "defaultBatch",
            test.name(), GameTestCatalog.NAMESPACE + ":" + test.template(),
            Rotation.NONE, 100, 0, true, false, 1, 1, test.environment() == Environment.OPEN_SKY, test.body()
        )).toList();
    }
}
