---
title: Troubleshooting
parent: Guides
nav_order: 4
permalink: /guides/troubleshooting
---

# Troubleshooting

Start with `/neoenchants shape` in chat. If the server shows your current shape, its commands are loaded. In 1.0.1, `/neoenchants help` summarizes the controls. If a command is missing, check the active world's [installation](installation.md), including which instance owns the `mods/` folder.

## Joining a server

If a vanilla **26.4.1** client reports **Network Protocol Error** before entering the world, check the server log for `neoforge:vanilla_filter` or `VanillaConnectionNetworkFilter`. We reproduced this on NeoForge `26.4.1.3-beta` and `26.4.1.7-beta`, including on servers with empty `mods/` folders.

Try a matching NeoForge client. A client with NeoForge alone joined our 26.4.1 test server running NeoEnchants. Other mods in your pack may require a client installation too. If you report the disconnect, include the exact NeoForge build and the matching client and server log entries from the join attempt.

## Mining and harvesting

If several tools suddenly work on just one target, check `/neoenchants precision`. This setting survives death and logout. Use `/neoenchants precision off` to resume area effects with your saved stone shape.

| What you see | What to check |
|---|---|
| A pickaxe only breaks one ore | Release Sneak, use a tool that can harvest the ore and try adjacent blocks of the same type. A tool near its last durability point stops extra breaks. |
| Stone breaks one block at a time, but ores work | Try `/neoenchants shape tunnel` on ordinary stone. Modded rock may need the [tunnelable tag](../TAGS.md). |
| Shape is off but blocks still chain | Off only changes stone cuts. Use `/neoenchants precision on` for [ore, obsidian, soil and crops](../COMMANDS.md#players). Use `/neoenchants cancel` to stop a job already in progress. |
| Scrolling changes hotbar slots | Turn off precision and let queued work finish. With matching builds installed on client and server, hold a Vein Mine pickaxe in your main hand and sneak. You can also use `/neoenchants shape narrow`. |
| The [outline](../COMMANDS.md#client-controls) is missing | Show the HUD, release Sneak, aim at stone you can break and check `/neoenchants shape`. Try `/neoenchants outline on`. Wait for any job or scroll confirmation. Use `/neoenchants outline contrast on` for a stronger edge. |
| A tree loses just its bottom log | Release Sneak and try a natural tree with a full canopy, away from buildings. Check the durability message and [tree limits](../enchantments/land.md#lumberjack). |
| No sapling appeared | Check the soil and planting permissions. If the cut removed fewer than five natural leaves, an ordinary tree needs actual sapling drops. |
| A field has empty spots after harvest | Each crop needs its own plantable drop. Check Creative mode, disabled drops, pickup mods and planting permissions. Breaking an immature plant by hand also leaves a gap. [See Harvester](../enchantments/land.md#harvester). |
| A large job pauses or ends early | Keep the same tool in hand and stay within 16 blocks of the start. Check for changed blocks, protected land and other [queued work](../pack-configuration.md#shared-work-budget). |
| A tool stops working at one durability | [Preservation](../enchantments/mining.md#preservation) is protecting it. Repair it at an anvil or use Mending. |

## Equipment

| What you see | What to check |
|---|---|
| A book has the usual cover | Install the matching client build and try `/neoenchants covers on`. Check for [one visible enchantment from this mod](../ENCHANTMENTS.md#enchanted-books). A [resource pack model](../pack-configuration.md#book-cover-resources) can take priority. |
| No Night Vision in the Nether | Wear [Cavesight II](../enchantments/travel.md#cavesight) and enter a covered tunnel. A high cavern roof can be too far away. |
| A compass points to an old target | Take a separate, unbound [Wayback compass](../enchantments/travel.md#wayback) across dimensions. A real lodestone binding takes priority. |
| A spear appears to reach farther than a jab | [Short Grip](../enchantments/combat.md#short-grip) needs contact under two blocks. A client without NeoEnchants shows the standard spear range. |
| Brace fails to stop an enemy | Hold Sneak and Use while standing still. The spear must damage a fast incoming hostile after the wind-up. Release Use and start a new charge after a successful stop. |
| A trident ignores Recall | Add Loyalty. Press Sneak after throwing, before impact. If already sneaking, release it first. |
| An enchantment is missing on 1.21.1 | Check the [26.x markers](../ENCHANTMENTS.md). The spear, happy ghast harness and nautilus armor entries need their matching gear. |

## Server settings

- **A config edit had no effect.** Edit `config/neoenchants.json` in the running server's installation, then restart. A data pack reload leaves startup settings in place.
- **Startup failed after an edit.** Read the first `Cannot load` message for that file in `logs/latest.log`. Check for duplicate keys, then compare the reported key with the [example pack](../pack-configuration.md#example-pack). For example, use `vein_mine` as the key and `7` as a number.
- **A high rank still shows on an item.** Existing gear keeps its stored level. A disabled enchantment has no effect and a capped one uses the lower rank. [Operator commands](../COMMANDS.md#operators) can remove a stored enchantment.
- **An operator can't apply level X.** Only Vein Mine and Intuition reach X. Check `/neoenchants status vein_mine` or `/neoenchants status intuition` and use `overlevel` for ranks above the normal maximum. Check the [global switch, individual limits](../pack-configuration.md#supported-overlevels) and restrictions from [other mods](../JAVA_API.md).
- **An anvil won't rename an item.** Remove any second-slot book containing only disabled enchantments, then try again. Its prior work won't add to your rename cost.
