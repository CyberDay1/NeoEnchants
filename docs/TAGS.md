---
title: Data pack tags
parent: Pack authors
nav_order: 2
permalink: /TAGS
---

# Data pack tags

Use **block tags** to change which blocks an [enchantment](ENCHANTMENTS.md) acts on. Use **item tags** to change which gear can receive it. For level caps, disabled enchantments and the shared work budget, edit the [pack configuration](pack-configuration.md).

**[Keep iron raw](#keep-iron-raw)** · **[Block tags](#block-tags)** · **[Custom trees and axes](#custom-trees-and-axes)** · **[Item tags](#item-tags)**

## Keep iron raw

This data pack lets Smelter process gold and other materials while leaving both vanilla iron ores alone. Create two files under your world's `datapacks` folder.

```text
keep_iron_raw/
  pack.mcmeta
  data/neoenchants/tags/block/smelter_deny.json
```

### Choose your pack metadata

For **Minecraft 1.21.1**, save this as `keep_iron_raw/pack.mcmeta`.

```json
{
  "pack": {
    "description": "Keep iron ore drops unsmelted",
    "pack_format": 48
  }
}
```

For **Minecraft 26.x**, this `pack.mcmeta` covers all four supported builds.

```json
{
  "pack": {
    "description": "Keep iron ore drops unsmelted",
    "min_format": [101, 1],
    "max_format": [129, 0]
  }
}
```

To target just one 26.x release, set both `min_format` and `max_format` to its data pack format.

| Minecraft | Data pack format |
|---|---|
| 1.21.1 | `48` |
| 26.1.2 | `[101, 1]` |
| 26.2 | `[107, 1]` |
| 26.3 | `[121, 0]` |
| 26.4.1 | `[129, 0]` |

### Add the block tag

On every version, save this as `keep_iron_raw/data/neoenchants/tags/block/smelter_deny.json`.

```json
{
  "replace": false,
  "values": [
    "minecraft:iron_ore",
    "minecraft:deepslate_iron_ore"
  ]
}
```

Run `/reload` and check `/datapack list enabled` for `file/keep_iron_raw`. Mine both ores with an iron pickaxe carrying Smelter and no Silk Touch. Each should drop raw iron. Gold ore should still give a gold ingot.

Smelter checks the **source block** for every drop, even in one Vein Mine job. To keep only deepslate iron raw, remove the `"minecraft:iron_ore",` line and reload. Ordinary iron ore will smelt again.

## Block tags

Put each file in `data/neoenchants/tags/block/` and give it the tag's short name followed by `.json`. Use `"replace": false` to keep entries from lower-priority packs. A value such as `"minecraft:iron_ore"` names a block. A leading `#` includes a whole tag, such as `"#c:ores/iron"`. For optional mod content, use an entry like `{ "id": "example:tin_ore", "required": false }`.

**Before tagging wood**, check [custom trees and axes](#custom-trees-and-axes). Broad tags can connect different species or include beams from a nearby build. Start with ordinary logs and test in a copy of the world.

| Tag | What it controls |
|---|---|
| `neoenchants:vein_mineable` | Includes `#c:ores` when present, plus obsidian and crying obsidian. Vein Mine connects identical blocks and variants sharing a `#c:ores/*` group such as `#c:ores/iron`. |
| `neoenchants:tunnelable` | Stone eligible for tunnel shapes. Includes Overworld and Nether base stone, calcite, dripstone blocks, smooth basalt and end stone. Vein Mine gives ore matching priority if a block appears in both tags. |
| `neoenchants:shovel_vein_deny` | Excludes blocks from shovel chains. Defaults include farmland, dirt paths, suspicious sand, suspicious gravel and snow brick variants where present. Other candidates must belong to `#minecraft:mineable/shovel`. |
| `neoenchants:smelter_deny` | Leaves drops from listed blocks unsmelted. Empty by default. |
| `neoenchants:harvestable` | Defaults to wheat, carrots, potatoes, beetroots, nether wart and cocoa. Harvester requires an integer `age` at its maximum. Each plant must drop the item returned by its block's `asItem()` method to pay for replanting. |
| `neoenchants:lumberjack_logs` | Trunk blocks that can start a fell. Includes `#minecraft:logs` and selected BetterNether trunks and branches. Ordinary trees connect matching logs at or above the cut. |
| `neoenchants:lumberjack_wild_trunks` | Opts selected itemless logs into one shared group for naturally generated trunks and branches. Requires membership in `lumberjack_logs` too. |
| `neoenchants:lumberjack_leaves` | Starts with `#minecraft:leaves`. Canopy checks require the vanilla leaf `distance` property. Leaves need `natural=true` if that boolean property exists, or `persistent=false` otherwise. |
| `neoenchants:lumberjack_tree_parts` | Blocks allowed beside a natural trunk, including beehives, cocoa, roots and moss. Adding a block here allows contact without making it a log. |
| `neoenchants:lumberjack_roots` | Root blocks Lumberjack can remove beneath a trunk to find a replanting spot. Defaults to mangrove roots. |
| `neoenchants:lumberjack_ground` | Terrain allowed near the bottom two layers of ordinary trunks. Also helps Lumberjack locate giant tree bases and roots. Includes dirt, sand, stone and other natural terrain. |
| `neoenchants:lumberjack_big_trees` | Enables giant tree checks and larger limits for selected BetterEnd and BetterNether wood. Add a custom starting log to `lumberjack_logs` too. |

Test a custom crop by harvesting two adjacent mature plants. Each block must supply its own seed. A modded multitool with both Harvester and Smelter replants first and smelts the remaining drops. Add the crop to `smelter_deny` if you want to keep all the produce raw.

For custom veins, put the stone and deepslate variants in the same ore group and check that your tool can harvest both. Vein Mine skips unbreakable neighbors. A protection mod can also disallow harvesting a block at a specific location.

### Custom trees and axes

**Ordinary logs** match by block type, including blocks with no item form. They need at least five natural leaves nearby, a compact base and suitable neighbors. Lumberjack can supply missing saplings only after it actually removes five natural leaves. Shared or protected leaves can leave a tree dependent on its own drops. See [Lumberjack](enchantments/land.md#lumberjack) for size and wear limits.

**Wild trunks** are a narrow exception for blocks whose `asItem()` returns `Items.AIR`. The default optional entries are BetterNether's mushroom fir trunk, stalagnate trunk, willow trunk and willow branch. Only use this tag for blocks that can safely fall together. All qualifying variants connect, even across species, and can join a giant tree.

A wild trunk by itself uses the larger log cap (4,096 at I or 8,192 at II) and the ordinary leaf cap. It can touch tagged terrain at every height, grow without a compact 2×2 base and replant without the five-leaf requirement. Other neighbor checks still apply. Reserve `lumberjack_big_trees` for giant trees with their own canopy and stump checks.

Test different wood types side by side, then beside planks and suspended beams. Adding planks to `lumberjack_tree_parts` can make a support look natural. Even without that change, a hanging beam of the same wood can resemble a branch.

**Custom axes** still run their mining hook and record ordinary use on cuts that cost no durability. Only normal durability loss on that axe is waived. If your axe consumes energy or changes its own data, check both a leaf and consecutive extra logs at Lumberjack II.

## Item tags

Use `data/neoenchants/tags/item/enchantable/` for these four files. For example, `neoenchants:enchantable/vein_mine` goes in `vein_mine.json` inside that folder.

| Tag | Default gear and use |
|---|---|
| `neoenchants:enchantable/vein_mine` | Pickaxes and shovels can receive Vein Mine. |
| `neoenchants:enchantable/smelter` | Axes, pickaxes and shovels can receive Smelter. |
| `neoenchants:enchantable/digging` | Groups axes, pickaxes, shovels and hoes for the tools and weapons tag. |
| `neoenchants:enchantable/tools_and_weapons` | Digging tools, `#minecraft:enchantable/weapon`, swords, tridents, maces, bows, crossbows and spears where available can receive Ender-Pull, Intuition and Preservation. |

Adding gear makes it eligible for enchantment. The action still has its own requirements. A custom shovel needs `#minecraft:shovels` for soil chains. Tool tier, block hardness and protection checks still apply. The [operator commands](COMMANDS.md#operators) also check whether the actual item stack supports the enchantment.

For a multitool in both `#minecraft:pickaxes` and `#minecraft:shovels`, Vein Mine checks **ore first, then shovel chains, then stone shapes**. Both the client and server use this order. For example, stone tagged for shovel mining can chain without a tunnel outline. Add it to `shovel_vein_deny` if you want the stone shape to take priority on that multitool.

Leave the enchantment tags `neoenchants:limit/0` through `neoenchants:limit/10` to NeoEnchants. They synchronize server policy with clients. Mods can register restrictions through the [Java API](JAVA_API.md).
