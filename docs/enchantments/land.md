---
title: Forestry and farming
parent: Enchantments
nav_order: 2
permalink: /enchantments/land
---

# Forestry and farming

These five [enchantments](../ENCHANTMENTS.md) help you fell trees, tend fields and shear sheep. You can put Cultivator and Harvester on the same hoe.

**[Lumberjack](#lumberjack)** · **[Cultivator](#cultivator)** · **[Harvester](#harvester)** · **[Soft Step](#soft-step)** · **[Flock](#flock)**

Use [precision mode](../COMMANDS.md#players) to cut, till, harvest or shear one target at a time. Large trees and harvests can take several ticks under the [shared work budget](../pack-configuration.md#shared-work-budget). Keep the same tool in hand and stay within 16 blocks of the first block to finish. Switch tools or run `/neoenchants cancel` to stop.

---

## Lumberjack

`neoenchants:lumberjack` · Axe, main hand · Normal cap II

Break the lowest trunk log to fell a tree. **Release Attack as soon as the log breaks** so you don't break the new sapling. Sneak to cut just one log.

Leaves supported by another tree stay in place. Once the tree falls, Lumberjack replants on suitable ground using dropped saplings first. If it removed **at least five natural leaves**, it can fill in missing saplings, even all four corners of a dark oak. With fewer than five, an ordinary tree needs one matching drop per planting. Protected leaves and leaves still on a neighboring tree don't count.

| Level | Ordinary tree | [Tagged giant tree](../TAGS.md) |
|---|---|---|
| I | 256 logs, 1,024 leaves | 4,096 logs, 16,384 leaves |
| II | 512 logs, 2,048 leaves | 8,192 logs, 32,768 leaves |

The first cut costs normal wear. Level I charges for each extra log or root. Level II makes every other one free, starting with the first extra. Leaves cost no durability. If the axe can't finish with one point left, only the first log breaks and a message shows the durability needed.

If an oak exceeds either limit or its trunk touches planks, only the first log breaks. Sneak near builds, since a suspended beam of matching logs can look like a branch. Packs can define [special rules for unusual trunks](../TAGS.md#custom-trees-and-axes).

---

## Cultivator

`neoenchants:cultivator` · Hoe, either hand · Normal cap II · Overlevel cap IV

Right-click tillable soil to work a square on the same level, starting at the center. **Sneak to till one block.** The square is **3×3 at I**, **5×5 at II**, **7×7 at III** and **9×9 at IV**.

Each block you till costs normal wear. The extra work stops before it would break your hoe. Coarse and rooted dirt become ordinary dirt on the first pass. Till them again to make farmland. Clicking existing farmland won't start a new pass.

---

## Harvester

`neoenchants:harvester` · Hoe, main hand · Normal cap II · Overlevel cap IV

Break a ripe crop to harvest connected plants on the same level, including diagonals. **Sneaking keeps Harvester active**, even on a hoe with Cultivator. Use `/neoenchants precision on` to harvest and replant just one ripe crop. Young plants can connect two ripe patches and stay untouched. Breaking a young plant yourself removes only that plant and leaves the spot empty.

| Level | Crops per harvest, including the first | Connected crops |
|---|---|---|
| I | 128 | Same kind only |
| II | 128 | Mixed |
| III | 192 | Mixed |
| IV | 256 | Mixed |

The search checks up to 1,024 positions. By default, [eligible crops](../TAGS.md) are wheat, carrots, potatoes, beetroot, nether wart and cocoa.

Each plant pays for its own replanting. If it drops three carrots, one goes back in the ground and you keep two. Without a plantable drop, including in Creative, its spot stays empty. Cocoa keeps its facing and costs hoe durability. In Survival, extra crops or logs you lack permission to harvest stay in place and cost no wear.

---

## Soft Step

`neoenchants:soft_step` · Boots · Normal cap I

Wear the boots to jump down into a planted field without trampling the farmland or uprooting crops. You still take normal fall damage.

---

## Flock

`neoenchants:flock` · Shears, either hand · Normal cap II · Overlevel cap IV

Apply a Flock book to shears at an anvil. Shear one sheep to shear nearby adults of the same color, nearest first. **Sneak to shear just one.**

Counting the first sheep, you can shear **4 at I**, **8 at II**, **12 at III** or **16 at IV**. Each extra sheep must be within 4 blocks of the first, visible and within your normal reach. Each shearing costs normal wear. Extra shearing stops with one durability point left.
