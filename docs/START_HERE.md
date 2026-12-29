---
title: Your first pickaxe
parent: Guides
nav_order: 1
permalink: /START_HERE
---

# Your first pickaxe

Start with [Vein Mine](enchantments/mining.md#vein-mine) I on an iron pickaxe. You'll be able to mine up to eight connected ore blocks with one swing. This works on all [five builds](guides/installation.md).

## Get the enchantment

Enchant a pickaxe at an enchanting table, or put a Vein Mine book on it at an anvil. You can also find enchanted books in loot or through librarian trades. The available enchantments depend on the server's [pack settings](pack-configuration.md).

If you're testing in a world with commands enabled, hold a fresh iron pickaxe in your main hand and run this command.

```text
/neoenchants apply vein_mine 1
```

## Before your first swing

**Your pickaxe starts with a 3×3 tunnel in stone.** Near a build, use `/neoenchants precision on` to mine one block at a time. This also protects the rest of an obsidian portal frame from Vein Mine. For just one swing, hold Sneak.

Use `/neoenchants precision off` before trying a vein. To keep veins but turn off stone tunnels, use `/neoenchants shape off`.

## Mine a vein

1. In Survival, find a few connected iron ore blocks. Check that your pickaxe has enough durability for the vein.
2. Release Sneak and break one block. Watch the nearby iron come out with it. Iron ore and deepslate iron ore can join the same vein.
3. At the next vein, hold Sneak while mining. Only the block you hit should break.

Each extra block wears the pickaxe normally. A larger vein may need another swing. To stop a queued job, switch tools or run `/neoenchants cancel`. If nothing else broke, [check your tool, controls and permissions](guides/troubleshooting.md).

## Choose what happens in stone

Check your current setting with `/neoenchants shape`. Try `/neoenchants shape narrow` in a solid stone wall. At level I, the opening is one block wide, two tall and up to three deep. If you have the mod installed locally, **sneak and scroll** to choose another shape, then release Sneak to preview it. Run `/neoenchants shape tunnel` to restore the default.

## Bring the ingots home

Put [Smelter](enchantments/mining.md#smelter) and [Ender-Pull](enchantments/mining.md#ender-pull) on the same pickaxe. Smelter turns raw iron into ingots and Ender-Pull puts them in your inventory. Leave a slot free for the drops. **Fortune is optional.** If you add it, Smelter also processes the extra raw iron.

## Reach Vein Mine V

Combine **two Vein Mine IV books** at an anvil, then apply the resulting V book to a pickaxe. You can also enchant a tool directly. Level V needs a modified enchanting power of 37, beyond a standard table's roll for a plain book. A tool with high enchantability can reach it. Librarians can offer V directly, but their pool includes many other enchantments and ranks.

Levels VI through X come from [pack rewards, other mods or operator commands](pack-configuration.md#obtaining-higher-ranks). If you find an overleveled book, try it on a fresh pickaxe. Prior anvil work can push the cost beyond the Survival limit.

**[Browse every enchantment](ENCHANTMENTS.md)** · **[Commands and controls](COMMANDS.md)**
