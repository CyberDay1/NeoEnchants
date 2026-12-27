---
title: Installation
parent: Guides
nav_order: 2
permalink: /guides/installation
---

# Installation

Choose the NeoForge build that matches the world. In single-player, install it in your game instance. For multiplayer, the server runs the enchantments and players can install the matching client jar for extra controls and book artwork.

## Choose a build

Match the Minecraft version at the **end** of the filename. For example, `neoenchants-neoforge-1.0.0+26.1.2.jar` belongs to the 26.1 line. The minimum NeoForge version refers to that line only.

| Minecraft | Jar suffix | Java | Minimum NeoForge | Built against |
|---|---|---|---|---|
| 1.21.1 | `+1.21.1.jar` | 21 | `21.1.200` | `21.1.268` |
| 26.1.x | `+26.1.2.jar` | 25 | `26.1.0.19-beta` | `26.1.2.130` |
| 26.2.x | `+26.2.jar` | 25 | `26.2.0.3-beta` | `26.2.0.95` |
| 26.3.x | `+26.3.jar` | 25 | `26.3.0.83` | `26.3.0.119` |
| 26.4.x | `+26.4.1.jar` | 25 | `26.4.0.34-beta` | `26.4.1.3-beta` |

The minimum column shows which versions the mod declares compatible. Choose the exact build in the last column to match the development environment. Check the other mods in your pack before changing Minecraft or NeoForge versions.

## Install the jar

1. Close the game or stop the dedicated server. Back up an existing world before updating.
2. Install the matching NeoForge version in that instance. Put one NeoEnchants jar in its `mods/` folder. When updating, move the old jar out of the folder.
3. Start the game or server. The first launch creates [`config/neoenchants.json`](../pack-configuration.md).
4. Join the world and run `/neoenchants shape` in chat. A new player should see **3x3 tunnel**. This check works without operator permissions.

In multiplayer, the server controls enchantments, levels and queued work. If the rest of the pack permits unmodded clients, players can join without NeoEnchants installed locally. They can still change shapes by [command](../COMMANDS.md#players).

Add the same build to the player's NeoForge instance for **sneak + scroll**, the **shape outline** and [individual book covers](../ENCHANTMENTS.md#enchanted-books). A book gets a special cover when it holds exactly one enchantment from this mod. The server still uses ordinary enchanted books and adds no custom items. A client installation alone can't add enchantments to a remote server.

## Configure a pack

Use `neoenchants` as the mod ID and [data pack namespace](../TAGS.md). To disable an enchantment or change a level cap, edit `config/neoenchants.json` and restart the server. The [shared work budget](../pack-configuration.md#shared-work-budget) defaults to 96 blocks and 3 ms per tick.

The same configuration can cover all five builds. Minecraft 1.21.1 accepts valid settings for Short Grip, Brace, Mooring and Air Reserves but leaves those enchantments unavailable. When moving a data pack between versions, check its [pack format](../TAGS.md).

[Try a Vein Mine pickaxe](../START_HERE.md) · [Troubleshoot an installation](troubleshooting.md)
