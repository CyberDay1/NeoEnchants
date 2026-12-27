package com.cyberday1.neoenchants.test.neoforge.registry;

import com.cyberday1.neoenchants.test.GameTestCatalog.Environment;
import com.cyberday1.neoenchants.test.GameTestCatalog.Scenario;
import com.cyberday1.neoenchants.test.GameTestCatalog;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registry-driven GameTests (1.21.5+): test functions + test instances. */
public final class NeoForgeGameTests {
    private static final String NS = GameTestCatalog.NAMESPACE;
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
        DeferredRegister.create(Registries.TEST_FUNCTION, NS);

    private NeoForgeGameTests() {}

    public static void register(IEventBus modBus) {
        List<Scenario> selected = GameTestCatalog.selected();
        selected.forEach(test -> FUNCTIONS.register(test.name(), test::body));
        FUNCTIONS.register(modBus);
        modBus.addListener((RegisterGameTestsEvent event) -> onRegisterTests(event, selected));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NS, path);
    }

    private static void onRegisterTests(RegisterGameTestsEvent event, List<Scenario> selected) {
        Holder<TestEnvironmentDefinition<?>> standard =
            event.registerEnvironment(id("default"), new TestEnvironmentDefinition.AllOf(List.of()));
        // Keep the live tick isolated from tests that advance the server's queue directly.
        Holder<TestEnvironmentDefinition<?>> naturalTick =
            event.registerEnvironment(id("natural_tick"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (Scenario test : selected) {
            String name = test.name();
            var env = test.environment() == Environment.NATURAL_TICK ? naturalTick : standard;
            event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                // Sky access for Cavesight: otherwise a barrier ceiling covers the test and counts as ground.
                //? if >=26.3 {
                /*new TestData<>(env, net.minecraft.world.level.Level.OVERWORLD, id(test.template()), 100, 0, true,
                    net.minecraft.world.level.block.Rotation.NONE, false, 1, 1, test.environment() == Environment.OPEN_SKY, 0)));
                *///?} else {
                new TestData<>(env, id(test.template()), 100, 0, true,
                    net.minecraft.world.level.block.Rotation.NONE, false, 1, 1, test.environment() == Environment.OPEN_SKY, 0)));
                //?}
        }
    }
}
