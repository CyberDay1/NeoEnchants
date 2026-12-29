---
title: Enchantments
nav_order: 3
has_children: true
has_toc: false
permalink: /ENCHANTMENTS
---

# Enchantments

Choose an enchantment for its controls, level effects and an example. Use the short ID in [commands](COMMANDS.md#operators) and [pack settings](pack-configuration.md). In a data pack, add the namespace, as in `neoenchants:vein_mine`.

**[Mining](#mining-and-drops)** · **[Forestry and farming](#forestry-and-farming)** · **[Combat](#weapons-and-shields)** · **[Travel](#travel-and-survival)** · **[Companions](#companions-and-mounts)** · **[Book gallery](#enchanted-books)**

The first number is the normal maximum. Where a second number appears, **V → X** means level V in ordinary play and up to X with [overlevels](pack-configuration.md#supported-overlevels). A server can lower that second limit. Rows marked **26.x** need gear introduced after Minecraft 1.21.1.

## Mining and drops

| Enchantment | Gear | Max | What it does |
|---|---|---|---|
| [Vein Mine](enchantments/mining.md#vein-mine) `vein_mine` | Pickaxe, shovel | V → X | Mine connected ore or soil, or cut tunnels and stairs. |
| [Smelter](enchantments/mining.md#smelter) `smelter` | Pickaxe, shovel, axe | I | Smelt drops and collect the recipe XP. |
| [Ender-Pull](enchantments/mining.md#ender-pull) `ender_pull` | Tools, weapons | II | Collect drops directly and bring XP to you at II. |
| [Intuition](enchantments/mining.md#intuition) `intuition` | Tools, weapons | IV → X | Increase base XP from blocks and mobs. |
| [Preservation](enchantments/mining.md#preservation) `preservation` | Tools, weapons | I | Stop using an item at one durability point. |

## Forestry and farming

| Enchantment | Gear | Max | What it does |
|---|---|---|---|
| [Lumberjack](enchantments/land.md#lumberjack) `lumberjack` | Axe | II | Fell and replant a tree from its base. |
| [Cultivator](enchantments/land.md#cultivator) `cultivator` | Hoe | II → IV | Till a square of soil around one block. |
| [Harvester](enchantments/land.md#harvester) `harvester` | Hoe | II → IV | Harvest ripe crops and replant from the drops. |
| [Soft Step](enchantments/land.md#soft-step) `soft_step` | Boots | I | Land on farmland without trampling it. |
| [Flock](enchantments/land.md#flock) `flock` | Shears | II → IV | Shear nearby sheep of the same color. |

## Weapons and shields

| Enchantment | Gear | Max | What it does |
|---|---|---|---|
| [Concussion](enchantments/combat.md#concussion) `concussion` | Mace | II | Stagger nearby hostiles with a smash. |
| [Recall](enchantments/combat.md#recall) `recall` | Trident with Loyalty | I | Call a thrown trident back early. |
| [Sure Grip](enchantments/combat.md#sure-grip) `sure_grip` | Leggings | I | Mine at ground speed while climbing. |
| [Bulwark](enchantments/combat.md#bulwark) `bulwark` | Shield | II → IV | Shield allies behind you from an explosion. |
| [Short Grip](enchantments/combat.md#short-grip) `short_grip` | Spear **26.x** | I | Jab a target at close range. |
| [Brace](enchantments/combat.md#brace) `brace` | Spear **26.x** | I | Stop a charging mob with a stationary spear. |

## Travel and survival

| Enchantment | Gear | Max | What it does |
|---|---|---|---|
| [Cavesight](enchantments/travel.md#cavesight) `cavesight` | Helmet | II | Gain Night Vision underground, in every dimension at II. |
| [Wayback](enchantments/travel.md#wayback) `wayback` | Compass | I | Point to your arrival after crossing dimensions. |
| [Airbrake](enchantments/travel.md#airbrake) `airbrake` | Elytra | II → IV | Slow your glide for landing. |
| [Smothering](enchantments/travel.md#smothering) `smothering` | Chest armor | I | Crouch in a safe spot to put yourself out. |

## Companions and mounts

| Enchantment | Gear | Max | What it does |
|---|---|---|---|
| [Heel](enchantments/companions.md#heel) `heel` | Wolf armor | I | Keep your wolf's fights close to you. |
| [Retreat](enchantments/companions.md#retreat) `retreat` | Wolf armor | I | Call off a fight when the armor wears thin. |
| [Mooring](enchantments/companions.md#mooring) `mooring` | Happy ghast harness **26.x** | I | Park your mount when the last rider gets off. |
| [Air Reserves](enchantments/companions.md#air-reserves) `air_reserves` | Nautilus armor **26.x** | II → V | Keep Breath of the Nautilus after dismounting. |

## Enchanted books

With NeoEnchants installed on your client, you can tell a Vein Mine book from a Smelter book at a glance. A special cover identifies **one visible NeoEnchants enchantment**. Check the tooltip for its rank. Mixed books, hidden enchantments and books with custom model data keep their usual appearance.

Use `/neoenchants covers off` for your usual enchanted book appearance or `/neoenchants covers on` to restore the artwork. A [resource pack's book model](pack-configuration.md#book-cover-resources) takes priority. These [client settings](COMMANDS.md#client-controls) leave the item's enchantments and glint alone.

The gallery shows all 24 covers for Minecraft 26.x. Minecraft 1.21.1 has 20, leaving out Short Grip, Brace, Mooring and Air Reserves.

![The 24 NeoEnchants book covers, each labeled with its enchantment](assets/neoenchants-books.png)

If your pack includes **Starforge Enchanting**, place a plain book in the table and search for `@neoenchants` to filter by this mod's namespace. Search for `neoenchants:vein_mine` to find Vein Mine directly.
