package com.cyberday1.neoenchants.test;

import com.cyberday1.neoenchants.common.PackConfig;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;

/** Exercise the file loader in isolation, without installing a different server policy. */
final class PackConfigTests {
    private PackConfigTests() {}

    static void invalidFiles(GameTestHelper h) {
        try {
            Path file = Files.createTempFile("neoenchants-policy-", ".json");
            try {
                // Both endpoints are valid. A loader that rejects every file must fail this test.
                Files.writeString(file, "{\"workBudget\":{\"blocksPerTick\":1,\"timeBudgetMs\":0.1}}");
                PackConfig.load(file);
                Files.writeString(file, "{\"workBudget\":{\"blocksPerTick\":4096,\"timeBudgetMs\":50}}");
                PackConfig.load(file);

                // A shared pack file must validate even on a server missing this equipment.
                Files.writeString(file, """
                    {"enchantments":{"short_grip":{}, "brace":{}, "mooring":{}, "air_reserves":{"maxLevel":4}}}
                    """);
                var loaded = PackConfig.load(file);
                for (String id : List.of("short_grip", "brace", "mooring", "air_reserves")) {
                    //? if >=1.21.11 {
                    /*h.assertTrue(loaded.rules().containsKey(id), "config omitted supported " + id);
                    *///?} else {
                    h.assertTrue(!loaded.rules().containsKey(id), "config enabled unsupported " + id);
                    //?}
                }
                reject(h, file, "{\"enchantments\":{\"air_reserves\":{\"maxLevel\":6}}}", "air_reserves.maxLevel");

                reject(h, file, "{\"enchantments\":{\"smelter\":{\"enabled\":false},\"smelter\":{}}}", "enchantments.smelter");
                reject(h, file, "{\"workBudget\":{\"blocksPerTick\":1,\"blocksPerTick\":96}}", "workBudget.blocksPerTick");
                reject(h, file, "{\"allowOverlevels\":false,\"allowOverlevels\":true}", "allowOverlevels");
                for (String count : List.of("0", "4097", "1.5", "\"96\"", "null")) {
                    reject(h, file, "{\"workBudget\":{\"blocksPerTick\":" + count + "}}", "workBudget.blocksPerTick");
                }
                for (String ms : List.of("0.09999999999999999", "50.000000000000001", "1e9999", "\"3\"", "false")) {
                    reject(h, file, "{\"workBudget\":{\"timeBudgetMs\":" + ms + "}}", "workBudget.timeBudgetMs");
                }
                reject(h, file, "{\"workBudget\":{\"ticks\":3}}", "workBudget.ticks");
                reject(h, file, "{\"allowOverlevels\":1}", "allowOverlevels");
                reject(h, file, "{\"enchantments\":{\"missing_enchant\":{}}}", "missing_enchant");
                reject(h, file, "{\"enchantments\":{\"smelter\":{\"enabled\":\"false\"}}}", "smelter.enabled");
                reject(h, file, "{\"enchantments\":{\"vein_mine\":{\"maximum\":6}}}", "vein_mine.maximum");
                for (String cap : List.of("4", "11", "6.5", "\"7\"")) {
                    reject(h, file, "{\"enchantments\":{\"vein_mine\":{\"maxLevel\":" + cap + "}}}", "vein_mine.maxLevel");
                }
                reject(h, file, "{\"workBudget\":", "");
            } finally {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not test pack configuration", e);
        }
    }

    private static void reject(GameTestHelper h, Path file, String json, String option)
        throws IOException {
        byte[] original = ("  " + json + "\r\n").getBytes(StandardCharsets.UTF_8);
        Files.write(file, original);
        try {
            PackConfig.load(file);
        } catch (IllegalStateException failure) {
            h.assertTrue(failure.getMessage().contains(file.toString()),
                "Expected a load error naming the file for " + json + ", got " + failure);
            if (option.isEmpty()) {
                h.assertTrue(failure.getCause() instanceof JsonParseException, "Expected malformed JSON error, got " + failure);
            } else {
                h.assertTrue(failure.getCause() instanceof IllegalArgumentException && failure.getMessage().contains(option),
                    "Expected invalid option " + option + ", got " + failure);
            }
            h.assertTrue(Arrays.equals(original, Files.readAllBytes(file)), "Loader modified invalid configuration " + json);
            return;
        }
        h.fail("Accepted invalid configuration " + json);
    }
}
