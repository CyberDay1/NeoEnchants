package com.cyberday1.neoenchants.common;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Startup-only server policy. Omitted settings inherit the shipped defaults. Never overwrite user edits. */
public record PackConfig(Map<String, EnchantmentRule> rules, int blocksPerTick, long timeBudgetNanos) {
    private static final int DEFAULT_BLOCKS_PER_TICK = 96;
    private static final long DEFAULT_TIME_NANOS = 3_000_000;

    public PackConfig {
        rules = Map.copyOf(rules);
    }

    PackConfig(Map<String, EnchantmentRule> rules) {
        this(rules, DEFAULT_BLOCKS_PER_TICK, DEFAULT_TIME_NANOS);
    }

    public static PackConfig load(Path path) {
        try {
            if (Files.notExists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, template(), StandardOpenOption.CREATE_NEW);
            }
            return parse(Files.readString(path));
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Cannot load " + path + ". " + ex.getMessage(), ex);
        }
    }

    private static String template() {
        JsonObject root = new JsonObject();
        root.addProperty("allowOverlevels", true);
        JsonObject budget = new JsonObject();
        budget.addProperty("blocksPerTick", DEFAULT_BLOCKS_PER_TICK);
        budget.addProperty("timeBudgetMs", DEFAULT_TIME_NANOS / 1_000_000.0);
        root.add("workBudget", budget);
        JsonObject entries = new JsonObject();
        ModEnchantments.DEFAULTS.forEach((name, base) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("enabled", true);
            if (base.allowsOverlevels()) {
                entry.addProperty("allowOverlevels", true);
                entry.addProperty("maxLevel", base.supportedMax());
            }
            entries.add(name, entry);
        });
        root.add("enchantments", entries);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root) + System.lineSeparator();
    }

    // Inspect names before insertion. A JsonObject alone silently keeps the last duplicate.
    private static JsonObject readSection(JsonReader reader, int depth) throws IOException {
        if (depth > 2) { throw new IllegalArgumentException("Unexpected object at " + reader.getPath()); }
        JsonObject result = new JsonObject();
        reader.beginObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            if (result.has(key)) { throw new IllegalArgumentException("Duplicate option " + reader.getPath()); }
            result.add(key, reader.peek() == JsonToken.BEGIN_OBJECT
                ? readSection(reader, depth + 1) : JsonParser.parseReader(reader));
        }
        reader.endObject();
        return result;
    }

    static PackConfig parse(String json) {
        JsonObject root;
        try (var reader = new JsonReader(new StringReader(json))) {
            root = readSection(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) { throw new JsonSyntaxException("Trailing configuration data"); }
        } catch (IOException ex) {
            throw new JsonSyntaxException(ex);
        }
        checkKeys(root, "root", Set.of("allowOverlevels", "workBudget", "enchantments"));
        boolean global = flag(root, "allowOverlevels", "root");
        JsonObject budget = section(root, "workBudget");
        checkKeys(budget, "workBudget", Set.of("blocksPerTick", "timeBudgetMs"));
        int blocks = DEFAULT_BLOCKS_PER_TICK;
        if (budget.has("blocksPerTick")) {
            BigDecimal count = budgetNumber(budget, "blocksPerTick");
            if (count.compareTo(BigDecimal.ONE) < 0 || count.compareTo(BigDecimal.valueOf(4096)) > 0
                || count.stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("workBudget.blocksPerTick must be a whole number in 1..4096");
            }
            blocks = count.intValueExact();
        }
        long nanos = DEFAULT_TIME_NANOS;
        if (budget.has("timeBudgetMs")) {
            BigDecimal ms = budgetNumber(budget, "timeBudgetMs");
            if (ms.compareTo(BigDecimal.valueOf(0.1)) < 0 || ms.compareTo(BigDecimal.valueOf(50)) > 0) {
                throw new IllegalArgumentException("workBudget.timeBudgetMs must be in 0.1..50");
            }
            nanos = ms.movePointRight(6).setScale(0, RoundingMode.HALF_UP).longValueExact();
        }
        JsonObject entries = section(root, "enchantments");
        Map<String, EnchantmentRule> result = new LinkedHashMap<>();
        for (var item : ModEnchantments.DEFAULTS.entrySet()) {
            EnchantmentRule base = item.getValue();
            result.put(item.getKey(), global ? base : new EnchantmentRule(base.normalMax(), base.supportedMax(), base.normalMax()));
        }
        for (var entry : entries.entrySet()) {
            String name = entry.getKey();
            // Let one config work across all targets, without registering absent gear on 1.21.1.
            if (!result.containsKey(name) && !GearCatalog.ABSENT.contains(name)) {
                throw new IllegalArgumentException("Unknown enchantment " + name);
            }
            if (!entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException(name + " must be an object");
            }
            JsonObject settings = entry.getValue().getAsJsonObject();
            checkKeys(settings, name, Set.of("enabled", "allowOverlevels", "maxLevel"));
            EnchantmentRule base = EnchantmentRule.defaults(name);
            boolean enabled = flag(settings, "enabled", name);
            boolean over = flag(settings, "allowOverlevels", name);
            int cap = base.supportedMax();
            if (settings.has("maxLevel")) {
                var n = settings.get("maxLevel");
                if (!n.isJsonPrimitive() || !n.getAsJsonPrimitive().isNumber() || !n.toString().matches("[0-9]{1,2}")
                    || n.getAsInt() < base.normalMax() || n.getAsInt() > cap) {
                    throw new IllegalArgumentException(name + ".maxLevel must be an integer in " + base.normalMax() + ".." + cap);
                }
                cap = n.getAsInt();
            }
            if (!global || !over) {
                cap = base.normalMax();
            }
            result.replace(name, new EnchantmentRule(base.normalMax(), base.supportedMax(), enabled ? cap : 0));
        }
        return new PackConfig(result, blocks, nanos);
    }

    private static JsonObject section(JsonObject root, String key) {
        if (!root.has(key)) { return new JsonObject(); }
        if (!root.get(key).isJsonObject()) { throw new IllegalArgumentException(key + " must be an object"); }
        return root.getAsJsonObject(key);
    }

    private static BigDecimal budgetNumber(JsonObject budget, String key) {
        var value = budget.get(key);
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            try {
                return value.getAsBigDecimal();
            } catch (NumberFormatException ignored) {
                // Out-of-range exponent. Report the option just as for other invalid numbers.
            }
        }
        throw new IllegalArgumentException("workBudget." + key + " must be a finite number");
    }

    private static boolean flag(JsonObject settings, String key, String name) {
        if (!settings.has(key)) { return true; }
        var value = settings.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(name + "." + key + " must be true or false");
        }
        return value.getAsBoolean();
    }

    private static void checkKeys(JsonObject object, String path, Set<String> keys) {
        for (String key : object.keySet()) {
            if (!keys.contains(key)) {
                throw new IllegalArgumentException("Unknown option " + path + "." + key);
            }
        }
    }
}
