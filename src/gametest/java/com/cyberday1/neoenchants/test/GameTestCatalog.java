package com.cyberday1.neoenchants.test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;

/** One set of scenarios for both annotation-based and registry-based test servers. */
public final class GameTestCatalog {
    public static final String NAMESPACE = "neoenchants_test";

    /** Natural tick tests must run separately from tests that drive the shared queue by hand. */
    public enum Environment { STANDARD, OPEN_SKY, NATURAL_TICK }

    public record Scenario(String name, String template, Environment environment, Consumer<GameTestHelper> body) {}

    private final Map<String, Scenario> cases = new LinkedHashMap<>();

    private GameTestCatalog() {}

    void add(String name, String template, Consumer<GameTestHelper> body) {
        add(name, template, Environment.STANDARD, body);
    }

    void add(String name, String template, Environment environment, Consumer<GameTestHelper> body) {
        var test = new Scenario(name, template, environment, body);
        if (cases.putIfAbsent(name, test) != null) {
            throw new IllegalArgumentException("Duplicate GameTest name: " + name);
        }
    }

    /** A single policy case must request the same restricted setup as the whole policy suite. */
    public static boolean restrictedPolicy() {
        String prefix = System.getenv("NEOENCHANTS_TESTS");
        return prefix != null && prefix.startsWith("policy_");
    }

    public static List<Scenario> selected() {
        var catalog = new GameTestCatalog();
        AcquisitionTests.register(catalog);
        BlockRewardTests.register(catalog);
        BreakSessionTests.register(catalog);
        VeinMineTests.register(catalog);
        HarvesterTests.register(catalog);
        FarmingTests.register(catalog);
        FlockTests.register(catalog);
        WaybackTests.register(catalog);
        SureGripTests.register(catalog);
        AirbrakeTests.register(catalog);
        SmotheringTests.register(catalog);
        BulwarkTests.register(catalog);
        WolfGuardTests.register(catalog);
        ConcussionTests.register(catalog);
        RecallTests.register(catalog);
        //? if >=1.21.11 {
        /*SpearTests.register(catalog);
        MooringTests.register(catalog);
        AirReservesTests.register(catalog);
        *///?}
        PreservationTests.register(catalog);
        LumberjackTests.register(catalog);
        LumberjackQueueTests.register(catalog);
        AreaQueueTests.register(catalog);
        CommandTests.register(catalog);
        FeedbackTests.register(catalog);
        PolicyTests.register(catalog);
        RewardBatchTests.register(catalog);
        ShapeTests.register(catalog);
        OutlineTests.register(catalog);
        CavesightTests.register(catalog);
        CavesightTests.registerDisabled(catalog);
        KillTests.register(catalog);
        String prefix = System.getenv("NEOENCHANTS_TESTS");
        if (prefix == null || prefix.isEmpty()) {
            return List.copyOf(catalog.cases.values());
        }
        var matches = catalog.cases.values().stream().filter(test -> test.name().startsWith(prefix)).toList();
        if (!matches.isEmpty()) { return matches; }
        // The legacy launcher can return zero on initialization errors. Fail a required test instead.
        return List.of(new Scenario("invalid_filter", "empty", Environment.STANDARD,
            h -> h.fail("No GameTests match NEOENCHANTS_TESTS=" + prefix)));
    }
}
