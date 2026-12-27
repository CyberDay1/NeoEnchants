package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.adapter.RegistryIds;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** One startup policy for commands, acquisition and effects. Only enchantment limits use registry tags. */
public final class EnchantmentLimits {
    private static final String PREFIX = NeoEnchants.MOD_ID + ":";
    private static final Map<String, ResourceKey<Enchantment>> KEYS = new LinkedHashMap<>();
    private static final Map<ResourceKey<Enchantment>, String> NAMES = new HashMap<>();
    private static final List<TagKey<Enchantment>> LIMIT_TAGS = IntStream.rangeClosed(0, 10)
        .mapToObj(i -> RegistryIds.tag(Registries.ENCHANTMENT, NeoEnchants.MOD_ID, "limit/" + i)).toList();
    private static final Map<String, Map<String, Integer>> RESTRICTIONS = new HashMap<>();

    static {
        for (var key : ModEnchantments.ALL) {
            String name = RegistryIds.path(key);
            KEYS.put(name, key);
            NAMES.put(key, name);
        }
    }

    private static volatile PackConfig pack = new PackConfig(ModEnchantments.DEFAULTS);
    private static volatile Map<String, EnchantmentRule> active = ModEnchantments.DEFAULTS;
    private static boolean frozen;

    private EnchantmentLimits() {}

    public static @Nullable ResourceKey<Enchantment> key(String id) {
        return KEYS.get(id.startsWith(PREFIX) ? id.substring(PREFIX.length()) : id);
    }

    public static Map<String, EnchantmentRule> rules() { return active; }

    static int blocksPerTick() { return pack.blocksPerTick(); }

    static long timeBudgetNanos() { return pack.timeBudgetNanos(); }

    public static synchronized void initialize(Path config) {
        if (frozen) { throw new IllegalStateException("Enchantment tags already loaded"); }
        pack = PackConfig.load(config);
        rebuild();
    }

    public static synchronized void setLimit(String owner, String id, @Nullable Integer limit) {
        if (frozen) {
            throw new IllegalStateException("Register NeoEnchants limits before server data loads");
        }
        if (!owner.matches("[a-z][a-z0-9_]*")) {
            throw new IllegalArgumentException("Expected a mod id, got " + owner);
        }
        var key = key(id);
        if (key == null) { throw new IllegalArgumentException("Unknown NeoEnchants enchantment " + id); }
        String name = RegistryIds.path(key);
        EnchantmentRule r = ModEnchantments.DEFAULTS.get(name);
        if (limit != null && limit != 0 && (limit < r.normalMax() || limit > r.supportedMax())) {
            throw new IllegalArgumentException(id + " limit must be 0 or " + r.normalMax() + ".." + r.supportedMax());
        }
        Map<String, Integer> requests = RESTRICTIONS.computeIfAbsent(name, ignored -> new HashMap<>());
        if (limit == null) {
            requests.remove(owner);
        } else {
            requests.put(owner, limit);
        }
        rebuild();
    }

    private static void rebuild() {
        Map<String, EnchantmentRule> result = new LinkedHashMap<>(pack.rules());
        RESTRICTIONS.forEach((name, requests) -> {
            EnchantmentRule rule = pack.rules().get(name);
            int limit = rule.maxLevel();
            for (int cap : requests.values()) {
                limit = Math.min(limit, cap);
            }
            result.put(name, new EnchantmentRule(rule.normalMax(), rule.supportedMax(), limit));
        });
        active = Collections.unmodifiableMap(result);
    }

    public static synchronized Map<String, EnchantmentRule> freeze() {
        frozen = true;
        return active;
    }

    public static boolean enabled(ResourceKey<Enchantment> key) {
        return active.get(RegistryIds.path(key)).enabled();
    }

    /** Client previews follow the server's synced cap. Server effects use the local pack and API rules. */
    public static int itemLevel(Level level, ResourceKey<Enchantment> key, ItemStack stack) {
        var holder = Mc.enchantment(level, key).orElse(null);
        if (holder == null) { return 0; }
        int rank = EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
        if (rank <= 0) { return 0; }
        return level.isClientSide() ? Math.min(rank, syncedLimit(holder)) : effective(key, rank);
    }

    /** A local server always uses its own policy, even if a datapack supplies unrelated tags. */
    public static int effective(ResourceKey<Enchantment> key, int level) {
        String name = NAMES.get(key);
        return name == null ? level : active.get(name).effectiveLevel(level);
    }

    /** Only called on a holder that belongs to this mod. */
    public static EnchantmentRule rule(Holder<Enchantment> holder) {
        String name = NAMES.get(holder.unwrapKey().orElseThrow());
        EnchantmentRule base = ModEnchantments.DEFAULTS.get(name);
        for (int i = 0; i <= base.supportedMax(); i++) {
            if (holder.is(LIMIT_TAGS.get(i))) {
                return new EnchantmentRule(base.normalMax(), base.supportedMax(), i);
            }
        }
        return active.get(name);
    }

    public static int syncedLimit(Holder<Enchantment> holder) {
        var key = holder.unwrapKey().orElse(null);
        if (key == null || !NAMES.containsKey(key)) { return Integer.MAX_VALUE; }
        return rule(holder).maxLevel();
    }
}
