---
title: Java API
parent: Pack authors
nav_order: 3
permalink: /JAVA_API
---

# Java API

Compile against the [matching NeoEnchants jar](guides/installation.md#choose-a-build). The public entry point is `com.cyberday1.neoenchants.api.NeoEnchantsApi`. Keep the integration in common code. If NeoEnchants is an optional dependency, load the integration class only when the mod ID `neoenchants` is present.

**[Example](#limit-a-reward)** · **[Registration](#register-restrictions)** · **[Read a level](#read-a-level)** · **[Rules](#rule-fields)**

## Limit a reward

Suppose your mod offers a Vein Mine VII pickaxe. Cap Vein Mine at VII for your pack, then hide that reward if the server sets a stricter cap. On versions that have nautilus armor, keep Air Reserves at its ordinary maximum.

Call `MiningRewards.register()` from your mod constructor or common setup. Replace `my_pack` with your own mod ID. Call `canOfferPickaxe` when selecting rewards and `miningRank` when checking the actual tool.

```java
import com.cyberday1.neoenchants.api.NeoEnchantsApi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class MiningRewards {
    private static final String OWNER = "my_pack";

    public static void register() {
        NeoEnchantsApi.setLimit(OWNER, "vein_mine", 7);
        var air = NeoEnchantsApi.rules().get("air_reserves");
        if (air != null) {
            NeoEnchantsApi.setLimit(OWNER, "air_reserves", air.normalMax());
        }
    }

    public static boolean canOfferPickaxe(Level world) {
        return NeoEnchantsApi.rule(world, "vein_mine")
            .map(rule -> rule.maxLevel() >= 7)
            .orElse(false);
    }

    public static int miningRank(Level world, ItemStack tool) {
        return NeoEnchantsApi.level(world, tool, "neoenchants:vein_mine");
    }
}
```

This request limits **every** Vein Mine item on the server to VII or lower. Stored levels stay intact. If you only need to decide whether to offer a reward, skip registration and use the two read methods.

## Register restrictions

The lowest cap across [pack configuration](pack-configuration.md), your mod and all other integrations wins. A server allowing X plus a request for VII gives VII. A second mod requesting VI brings it down to VI. A disabled enchantment stays disabled.

| Call | Result |
|---|---|
| `setLimit(owner, "smelter", 0)` | Disable Smelter. |
| `setLimit(owner, "intuition", 4)` | Keep Intuition at its normal maximum. |
| `setLimit(owner, "vein_mine", 7)` | Allow up to VII if the pack and other mods permit it. |
| `clearLimit(owner, "vein_mine")` | Withdraw just this owner's Vein Mine restriction. |

- Repeating an owner and ID replaces that owner's previous request. The owner must match `[a-z][a-z0-9_]*`.
- Both `vein_mine` and `neoenchants:vein_mine` are valid IDs. An unknown ID, invalid owner or invalid cap throws `IllegalArgumentException`. Choose zero or a whole number from `normalMax()` through `supportedMax()`.
- The first enchantment tag load freezes restrictions. A later set or clear throws `IllegalStateException`. Reloading data packs keeps the same policy.
- Check `rules().containsKey(id)` with the short ID before registering a version-specific limit. For example, `air_reserves` is absent on 1.21.1.

## Read a level

| Method | Use it for |
|---|---|
| `level(world, stack, id)` | Effective rank on one item, including item-provided bonuses and the active cap. Returns zero for missing, disabled or unknown enchantments. |
| `rule(world, id)` | The connected world's policy as an `Optional<Rule>`. An unknown or unavailable entry gives an empty optional. A disabled entry has a rule with a zero cap. |
| `rules()` | An immutable local snapshot keyed by short ID. Read it again after registering limits. |

During mod construction, `rules()` can still contain defaults if NeoEnchants hasn't loaded its configuration, and other mods can register stricter limits later. Use the snapshot for version checks and fixed values such as `normalMax()`. Read `rule(world, id)` or `level(world, stack, id)` when you actually grant a reward or apply an effect.

Use the world-aware methods for remote clients. NeoEnchants reserves the enchantment tags `neoenchants:limit/0` through `neoenchants:limit/10` to synchronize server limits through the vanilla registry protocol.

## Rule fields

| Accessor | Meaning | Vein Mine capped at VII |
|---|---|---|
| `normalMax()` | Ordinary survival maximum | `5` |
| `supportedMax()` | Highest rank the implementation supports | `10` |
| `maxLevel()` | Current cap after all restrictions | `7` |
| `enabled()` | The cap is greater than zero | `true` |
| `allowsOverlevels()` | The cap exceeds the ordinary maximum | `true` |
| `effectiveLevel(10)` | Clamp the supplied number between zero and the cap | `7` |

Use `effectiveLevel` when you already have a numeric rank. Use `level` when you have an item and want its in-game behavior. Neither call rewrites the item's stored enchantment.
