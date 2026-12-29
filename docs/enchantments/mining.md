---
title: Mining and drops
parent: Enchantments
nav_order: 1
permalink: /enchantments/mining
---

# Mining and drops

You can put all five [enchantments](../ENCHANTMENTS.md) on one pickaxe. Break one iron ore block to mine the vein, smelt the drops and collect the ingots.

**[Vein Mine](#vein-mine)** · **[Smelter](#smelter)** · **[Ender-Pull](#ender-pull)** · **[Intuition](#intuition)** · **[Preservation](#preservation)**

---

## Vein Mine

`neoenchants:vein_mine` · Pickaxe or shovel, main hand · Normal cap V · Overlevel cap X

**Sneak for one swing** or use [precision mode](../COMMANDS.md#players) to keep breaking one block at a time. Otherwise, Vein Mine takes nearby matching blocks first, including diagonal connections. The limits below include the block you break. You can [combine two IV books to reach V](../START_HERE.md#reach-vein-mine-v). Levels VI to X require [overlevels](../pack-configuration.md#supported-overlevels).

| Level | I | II | III | IV | V | VI | VII | VIII | IX | X |
|---|---|---|---|---|---|---|---|---|---|---|
| Connected blocks | 8 | 16 | 32 | 48 | 64 | 80 | 96 | 112 | 128 | 144 |
{: .neoenchants-ranks }

- A **pickaxe** follows one ore through stone and deepslate when the variants share an [ore tag](../TAGS.md). A coal vein touching iron stays separate. Obsidian and crying obsidian each chain with their own kind.
- A **shovel** digs connected blocks of one kind, such as dirt or sand. Farmland, dirt paths, suspicious sand and suspicious gravel stay single-block digs.

**Use `/neoenchants precision on` near portals and farms.** The stone outline and `shape off` apply only to stone cuts. Vein Mine can still take a whole obsidian frame or dig the soul sand under several nether wart plants. Removing the support can uproot the plants.

On [tunnelable stone](../TAGS.md), your pickaxe digs a shape. Use `/neoenchants shape narrow` or the [client controls](../COMMANDS.md#client-controls) to switch. Keep aiming at the same face until the block breaks. The face reported with the final mining action sets the direction, even if the server finishes the break a tick later. Hitting a wall starts a tunnel at your feet when possible. Hitting a floor or ceiling starts a vertical shaft. For stairs, aim at the floor or ceiling and face the way you want them to run.

| Shape | Size per level | At level V |
|---|---|---|
| `tunnel` (default) | 3×3 opening, 1 block deep | 5 blocks deep |
| `narrow` | 1×2 opening, 3 blocks deep | 15 blocks deep |
| `stairs_up` or `stairs_down` | 2 steps, each 1 block wide with 3 blocks of headroom | 10 steps |
| `off` | One stone block | Ore veins and shovel digging still work |

Tunnels leave ores and blocks more than twice as hard as the starting block in place. Extra breaks respect tool tier, protection, Fortune, Silk Touch and normal wear. They stop before spending the tool's last durability point. For a [queued job](../pack-configuration.md#shared-work-budget), keep holding the same tool and stay within 16 blocks of the first block.

---

## Smelter

`neoenchants:smelter` · Pickaxe, shovel or axe, main hand · Normal cap I

Break a block to apply a furnace recipe to its drops. Fortune rolls first, so three raw iron become three ingots. Silk Touch changes the input too. Ordinary stone drops cobblestone, which smelts into stone. With Silk Touch the same block drops stone, which smelts into smooth stone.

Sand becomes glass and logs become charcoal. You also get the recipe XP. Drops with no matching recipe and drops from [excluded blocks](../TAGS.md) stay as they are. **Sneaking keeps Smelter active.** Bring a different tool if you want raw materials.

---

## Ender-Pull

`neoenchants:ender_pull` · Digging tools and weapons · Normal cap II

**Level I** sends ordinary block drops and loot from mobs you kill straight to your inventory. **Level II** also brings their XP orbs to you, so Mending can use them. If your inventory fills up, leftovers fall at the first block you broke or where the mob died. Drops with a designated owner, a special pickup delay or custom item entity data keep their pickup rules and can stay at their source.

Ender-Pull, Intuition and Preservation work on axes, hoes, pickaxes, shovels, swords, maces, tridents, bows, crossbows and, on 26.x, spears.

For both Ender-Pull and Intuition, **the killing weapon counts**. On 26.x, an offhand spear charge uses that spear's enchantments. Shoot an arrow or a firework from an enchanted crossbow and you can swap to a sword before impact. Thrown tridents count too. Player deaths and Thorns kills give neither bonus.

---

## Intuition

`neoenchants:intuition` · Digging tools and weapons · Normal cap IV · Overlevel cap X

Mine XP-bearing blocks or kill mobs to earn **25% more base XP per level**. Level IV doubles that base XP. Level X gives 3.5 times the base amount.

Fractional XP gives a chance at one more point. A mob worth 5 XP gives 6 XP at level I, with a 25% chance of a seventh. A block worth no XP still gives none. Smelter pays its recipe XP separately at the usual rate.

For example, Intuition IV doubles the XP from mining coal ore with a regular pickaxe. Mining iron ore with Smelter earns the usual recipe XP because the ore itself gives no base XP.

### Sharing a dragon fight

The final blow decides which bonuses apply to the whole group. With the usual first dragon reward of 12,000 XP, Intuition IV gives **24,000 XP** and X gives **42,000 XP**. Ender-Pull II brings the orbs to the player who landed that blow. Anyone nearby can still collect them. Gather together before the last hit if you want to share.

The dragon pays in stages. Saving and reloading preserves the remaining awards under the current server caps. If the killer is dead, disconnected or in another dimension when a batch drops, those orbs appear at the dragon.

---

## Preservation

`neoenchants:preservation` · Digging tools and weapons, either hand · Normal cap I

Your item wears normally until **one durability point remains**. Even a hit that costs several points leaves that last point intact. In Survival, the worn item stops mining, attacking, firing and using tool actions such as stripping logs. You can still open doors, chests and anvils.

Watch above the hotbar for the repair warning. Repair the item at an anvil or let Mending restore at least one point. A pickaxe with two points left can mine again immediately. A worn item in your other hand won't prevent a healthy trident from making a Riptide attack.
