---
title: Troubleshooting
parent: Guides
nav_order: 4
permalink: /guides/troubleshooting
---

# Troubleshooting

Start with `/neoenchants shape` in chat. If the server shows your current shape, its commands are loaded. If the command is missing, check the active world's [installation](installation.md), including which instance owns the `mods/` folder.

## Joining a server

On **NeoForge 26.4.1.3-beta**, a player may occasionally disconnect during login with a `neoforge:vanilla_filter` error. This also occurred on a local NeoForge server with no mods installed. If you report it, include the exact NeoForge build and the matching client and server log entries from the join attempt.

## Mining and harvesting

| What you see | What to check |
|---|---|
| A pickaxe only breaks one ore | Release Sneak, use a tool that can harvest the ore and try adjacent blocks of the same type. A tool near its last durability point stops extra breaks. |
| Stone breaks one block at a time, but ores work | Try `/neoenchants shape tunnel` on ordinary stone. Modded rock may need the [tunnelable tag](../TAGS.md). |
| Scrolling changes hotbar slots | Hold a Vein Mine pickaxe in your main hand and sneak. Install matching builds on the client and server. The shortcut needs both the scroll and confirmation channels. You can always switch with `/neoenchants shape narrow` on a server running the mod. |
| The [outline](../COMMANDS.md#players) is missing | Release Sneak, aim at ordinary stone and check `/neoenchants shape` and `/neoenchants outline on`. Wait for any current area job or scroll confirmation. Try `highContrast=true` if the edges blend into the stone. |
| A tree loses just its bottom log | Release Sneak and try a natural tree with a full canopy, away from buildings. Check the durability message and [tree limits](../enchantments/land.md#lumberjack). |
| A field has empty spots after harvest | Each crop must drop something it can replant. Breaking an immature plant by hand also leaves a gap. [See Harvester](../enchantments/land.md#harvester). |
| A large job pauses or ends early | Keep the same tool in hand and stay within 16 blocks of the start. Check for changed blocks, protected land and other [queued work](../pack-configuration.md#shared-work-budget). |
| A tool stops working at one durability | [Preservation](../enchantments/mining.md#preservation) is protecting it. Repair it at an anvil or use Mending. |

## Equipment

| What you see | What to check |
|---|---|
| A book has the usual cover | Install the matching build on your client. Check for [a single enchantment from this mod](../ENCHANTMENTS.md#enchanted-books). A resource pack or custom model can also change the cover. |
| No Night Vision in the Nether | Wear [Cavesight II](../enchantments/travel.md#cavesight) and enter a covered tunnel. A high cavern roof can be too far away. |
| A compass points to an old target | Take a separate, unbound [Wayback compass](../enchantments/travel.md#wayback) across dimensions. A real lodestone binding takes priority. |
| Brace fails to stop an enemy | Hold Sneak and Use while standing still. The spear must damage a fast incoming hostile after the wind-up. Release Use and start a new charge after a successful stop. |
| A trident ignores Recall | Add Loyalty. Press Sneak after throwing, before impact. If already sneaking, release it first. |
| An enchantment is missing on 1.21.1 | Check the [26.x markers](../ENCHANTMENTS.md). The spear, happy ghast harness and nautilus armor entries need their matching gear. |

## Server settings

- **A config edit had no effect.** Edit `config/neoenchants.json` in the running server's installation, then restart. A data pack reload leaves startup settings in place.
- **Startup failed after an edit.** Read the first `Cannot load` message for that file in `logs/latest.log`. Check for duplicate keys, then compare the reported key with the [example pack](../pack-configuration.md#example-pack). For example, use `vein_mine` as the key and `7` as a number.
- **A high rank still shows on an item.** Existing gear keeps its stored level. A disabled enchantment has no effect and a capped one uses the lower rank. [Operator commands](../COMMANDS.md#operators) can remove a stored enchantment.
- **An operator can't apply level X.** Only Vein Mine and Intuition reach X. Use `overlevel` for ranks above the normal maximum. Check the [global switch, individual limits](../pack-configuration.md#supported-overlevels) and restrictions from [other mods](../JAVA_API.md).
