---
title: Pack configuration
parent: Pack authors
nav_order: 1
permalink: /pack-configuration
---

# Pack configuration

Edit `config/neoenchants.json` in the server or single-player installation. The mod creates it on first startup. Restart the server or game after editing. A data pack reload reapplies the startup policy and does not reread the file. A remote player's local settings do not override server policy.

**[Example pack](#example-pack)** · **[Supported overlevels](#supported-overlevels)** · **[Shared work budget](#shared-work-budget)** · **[Book cover resources](#book-cover-resources)** · **[Java API](#java-api)**

## Example pack

```json
{
  "allowOverlevels": true,
  "workBudget": { "blocksPerTick": 96, "timeBudgetMs": 3.0 },
  "enchantments": {
    "smelter": { "enabled": false },
    "vein_mine": { "enabled": true, "maxLevel": 7 },
    "intuition": { "allowOverlevels": false }
  }
}
```

This pack disables Smelter, allows Vein Mine up to VII, and keeps Intuition at its usual maximum of IV. To turn off every overlevel, set the top-level `allowOverlevels` to `false`.

- Omitted entries use their defaults. All enchantments and supported overlevels are enabled by default. Enchantments stay at their usual survival maximum in the shipped enchantment definitions.
- Use the short IDs below as JSON keys. `enabled` controls the enchantment itself. `allowOverlevels` controls only ranks above its normal maximum. The global switch overrides individual opt-ins.
- `maxLevel` is the highest supported rank the pack accepts. It must be a whole number from the normal maximum through the hard maximum, inclusive. Use `enabled: false` in JSON to disable the enchantment. Duplicate keys, unknown settings, unknown IDs and invalid values stop startup with a diagnostic. Your file is left intact.
- One file works across all five builds. Minecraft 1.21.1 validates settings for the four [26.x enchantments](ENCHANTMENTS.md) but leaves those enchantments unavailable.
- Disabling removes the enchantment from the enchanting table, tradeable book and random loot pools, prevents new anvil transfers and command applications, and suppresses its effects. The registry entry remains valid. Existing equipment keeps the stored enchantment. Use `/neoenchants remove <id>` to remove it deliberately.
- A disabled Wayback compass clears its own old destination when carried. A real lodestone binding stays intact. After re-enabling, travel between dimensions to record a fresh destination.
- Directly authored items, fixed loot, existing merchant offers, or other mods can still contain a disabled or excessive rank. The tooltip may show the stored level. NeoEnchants uses the effective rank, clamped to the server cap, and does not rewrite the original item.

To check the example with [operator permissions](COMMANDS.md#operators), run `/neoenchants status smelter` and `/neoenchants status vein_mine`. Expect Smelter to be disabled and Vein Mine to show a normal maximum of 5 and an effective cap of 7, unless an integration sets a lower limit. Hold a fresh pickaxe and run `/neoenchants overlevel vein_mine 7`. VII should work and VIII should fail. Use [data pack tags](TAGS.md) to exclude particular blocks from Smelter.

At an anvil, a book in the second slot with **only disabled enchantments** produces no result and contributes no prior-work penalty. Remove it to rename the base item. Mixed books can still transfer allowed enchantments. Repairing or renaming the base preserves its existing dormant enchantments.

## Supported overlevels

| ID | Normal | Hard maximum | Additional effects above normal maximum |
|---|---|---|---|
| `vein_mine` | V | X | VI–X allow 80, 96, 112, 128 and 144 connected blocks, including the first. Per rank, 3×3 tunnels extend one block, narrow tunnels three blocks, and staircases two steps. |
| `intuition` | IV | X | Adds 25% of base block and mob XP per rank, for 3.5× total at X. Smelter recipe XP stays separate. |
| `cultivator` | II | IV | III tills 7×7, IV tills 9×9. Each eligible block still costs normal wear. |
| `harvester` | II | IV | III handles up to 192 mature crops, IV up to 256. The search still checks at most 1,024 positions. |
| `flock` | II | IV | III shears up to 12 sheep, IV up to 16. Reach, visibility and color checks still apply. |
| `airbrake` | II | IV | III reduces horizontal speed by 20% per braking update, IV by 24%. |
| `bulwark` | II | IV | III covers allies up to four blocks behind the shield, IV up to five. Damage reduction stays at 75%. |
| `air_reserves` | II | V | III, IV and V preserve air for 30, 40 and 50 seconds after dismounting. Available on the four 26.x targets. |

The remaining enchantments support the same enable switch. Their effective cap equals the normal maximum.

| Normal maximum | IDs |
|---|---|
| II | `lumberjack`, `ender_pull`, `cavesight`, `concussion` |
| I | `smelter`, `soft_step`, `preservation`, `wayback`, `recall`, `sure_grip`, `heel`, `retreat`, `smothering` |
| I on 26.x only | `short_grip`, `brace`, `mooring` |

### Obtaining higher ranks

Pack rewards or other enchantment mods can supply higher ranks. Enabling overlevels alone leaves enchanting table rolls and ordinary book combinations at their usual limits. [Two Vein Mine IV books make V](START_HERE.md#reach-vein-mine-v). The enchanting table's weight affects table rolls. Librarian book offers draw from the tradeable pool, which packs can change separately.

An operator holding a compatible item can use `/neoenchants overlevel vein_mine 10`. The command requires a rank above the normal maximum and within the active limit. Only enabled overlevels appear in its suggestions.

The existing `/neoenchants apply <id|all> [level]` uses ordinary maxima. Omitting the level preserves higher ranks on existing gear. Specifying a normal level deliberately sets it. An anvil can transfer an existing overleveled book up to the permitted rank and preserves a higher rank already on the base item. Combining equal ordinary books cannot unlock overlevels through NeoEnchants alone. Other mods can change availability or anvil behavior independently.

## Shared work budget

Vein Mine (including tunnels and shovels), Lumberjack and Harvester share one queue across all players and dimensions on the server. Add `workBudget` at the top level of an existing file to tune it. The mod leaves existing files untouched. You can omit either setting or the entire section to use the defaults.

| Setting | Default | Allowed values | Effect |
|---|---|---|---|
| `blocksPerTick` | 96 | Whole number from 1 to 4096 | Largest job that runs immediately. Also limits total queued block attempts per server tick. |
| `timeBudgetMs` | 3.0 | Finite number from 0.1 to 50, including fractions | Target time in milliseconds for queued work per server tick. |

The size check includes the block you break. With the default settings, a 96-block job finishes immediately. For a 97-block job, the server processes the first block and its drops immediately and queues the other 96. Tree size includes roots and leaves. Both Lumberjack levels still check the whole tree for builds, canopy ownership and available durability before breaking extra blocks.

Players take turns sharing the remaining time and block attempts. Skipped targets and vetoed breaks also count. Between attempts the server estimates the time it needs to deliver drops and replant crops. A single break, mod callback or batch of rewards can still finish after the time target.

**The budget applies to queued work.** Planning and small jobs run immediately, so several players starting jobs together can still cause a long tick. Cultivator also works immediately, with up to 81 soil positions at level IV. Lowering `blocksPerTick` moves more mining, forestry and harvesting jobs into the queue. Neither setting changes enchantment size limits.

Each player can have one job in progress. Use `/neoenchants cancel` or switch tools to stop. Turning on [precision mode](COMMANDS.md#players) also stops the job. Changing the stone shape applies to the next cut. Completed breaks and their rewards stand.

To finish a job, keep holding the same tool in the same game mode and dimension. Stay at the starting position or within 16 blocks of the first block's center. The original position accommodates extended reach. A change to the effective rank, death or disconnect can also stop work.

Immediate and queued breaks both check the player, tool and target again after protection and harvest checks. The server skips unloaded or ineligible targets. NeoForge placement events remove a position from existing plans, even if someone places an identical block. A mod that writes the same block state directly without a placement event can still leave it eligible. Natural leaves may change distance as the trunk falls.

Each batch delivers its rewards and replants eligible crops. Lumberjack waits for the tree to finish. If the job stops early, it drops reserved saplings at the original cut.

### Tune the queue

For a server where several players regularly clear large areas, try this configuration in a test world. If your file already has other settings, change only its `workBudget` section.

```json
{
  "workBudget": {
    "blocksPerTick": 32,
    "timeBudgetMs": 1.5
  }
}
```

Restart and harvest a connected 8×8 patch of ripe wheat with Harvester I. With the default budget all 64 plants fit in one job immediately. With this setting, the first plant breaks immediately and the other 63 take at least two queue ticks. A second player felling a tree at the same time shares those 32 attempts.

If large jobs still cause spikes, lower `blocksPerTick` to queue smaller jobs or lower `timeBudgetMs` to yield sooner between attempts. If a harvest takes too long and the server has time to spare, raise one setting at a time and repeat the same test.

For a busy pack, repeat this with several players in different areas and your usual claim and inventory mods enabled. Compare the longest ticks during the first swing with those during later batches. If only the first swing is expensive, check tree size and immediate jobs before lowering the time target again.

### Check mod interactions

- **Claims and tools.** Try a protected log, crop and ore beside an allowed one. Check extra breaks and wear in Survival. For Flock, check a protected sheep next to the one you shear, including any entity-specific interaction rules on early 26.2 loaders.
- **Pickup mods.** Count items in inventory, items the other mod accepted and those left on the ground. A drop already collected or spawned should count once. An item entity with a custom name, owner, special delay or custom lifetime keeps its normal handling. Those drops can bypass Smelter, automatic replanting and Ender-Pull.
- **Shared fights.** Check [dragon XP](enchantments/mining.md#sharing-a-dragon-fight) with two players, especially if you allow Intuition X. Ender-Pull II places ordinary collectible orbs at the killer. On 26.x, [Brace](enchantments/combat.md#brace) can stop a knockback-resistant enemy's horizontal movement for an instant.

## Book cover resources

To restyle a single [enchanted book](ENCHANTMENTS.md#enchanted-books), use its short ID in these **resource pack** paths. For Vein Mine, replace `<id>` with `vein_mine`.

| File under `assets/neoenchants/` | Purpose |
|---|---|
| `textures/item/book/<id>.png` | Cover artwork on every version. Replace just this file to change the image. |
| `models/item/book/<id>.json` | Generated item model that points to the artwork. |
| `items/book/<id>.json` | Item definition pointing to the model on 26.x only. |

If a pack replaces `assets/minecraft/models/item/enchanted_book.json`, its model takes priority. On 26.x this also applies to `assets/minecraft/items/enchanted_book.json`. A texture-only replacement of the vanilla book can still leave NeoEnchants covers visible. To use the pack's standard appearance throughout, run `/neoenchants covers off` or set `bookCovers=false` in [client settings](COMMANDS.md#client-controls).

Only a book with exactly one visible, supported stored enchantment gets a cover. A hidden tooltip or hidden stored enchantments, custom model data, another item model or an existing matched model override keeps the original appearance. Reload resources and check a single book, a mixed book and a mystery book.

## Java API

Mods can disable enchantments, restrict overlevels and read an item's effective rank with `com.cyberday1.neoenchants.api.NeoEnchantsApi`. The lowest limit wins across the pack and all integrations. The [Java API guide](JAVA_API.md) includes a complete cross-version example, registration timing, validation errors and all rule fields.
