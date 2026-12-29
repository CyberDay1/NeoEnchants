---
title: Installation
parent: Guides
nav_order: 2
permalink: /guides/installation
---

# Installation

**[Download NeoEnchants from GitHub Releases](https://github.com/CyberDay1/NeoEnchants/releases/latest)**. Under **Assets**, choose the `.jar` for your Minecraft version. Install it in your game instance for single-player or on the server for multiplayer.

Check the release number too. This guide covers **1.0.1**. If you use 1.0.0, you can change stone shapes, but precision mode, the cancel command and the new client toggles require 1.0.1.

## Choose a build

Match the Minecraft version at the **end** of the filename. For example, `neoenchants-neoforge-1.0.1+26.1.2.jar` belongs to the 26.1 line. The minimum NeoForge version applies only within that Minecraft line.

| Minecraft and jar suffix | Java and NeoForge |
|---|---|
| **1.21.1**<br> `+1.21.1.jar` | Java 21<br> Minimum `21.1.200`<br> Built with `21.1.268` |
| **26.1.x**<br> `+26.1.2.jar` | Java 25<br> Minimum `26.1.0.19-beta`<br> Built with `26.1.2.130` |
| **26.2.x**<br> `+26.2.jar` | Java 25<br> Minimum `26.2.0.3-beta`<br> Built with `26.2.0.95` |
| **26.3.x**<br> `+26.3.jar` | Java 25<br> Minimum `26.3.0.83`<br> Built with `26.3.0.119` |
| **26.4.x**<br> `+26.4.1.jar` | Java 25<br> Minimum `26.4.0.34-beta`<br> Built with `26.4.1.3-beta` |
{: .neoenchants-builds }

**Minimum** is the oldest NeoForge build the mod declares compatible. **Built with** matches the development environment. Check the other mods in your pack before changing Minecraft or NeoForge versions.

## Install the jar

1. Close the game or stop the dedicated server. Back up an existing world before updating.
2. Install the matching NeoForge version in that instance. Put one NeoEnchants jar in its `mods/` folder. When updating, move the old jar out of the folder.
3. Start the game or server. The first launch creates [`config/neoenchants.json`](../pack-configuration.md).
4. Join the world and run `/neoenchants shape` in chat. A new player should see **3x3 tunnel**. This check works without operator permissions.

In multiplayer, the server controls enchantments, levels and queued work. If the rest of the pack permits unmodded clients, players can join without NeoEnchants installed locally. They can still [change shapes, use precision mode and cancel jobs](../COMMANDS.md#players).

On **26.4.1**, if a vanilla client disconnects before the world loads, check the server log for the [NeoForge login error](troubleshooting.md#joining-a-server).

Add the same build to the player's NeoForge instance for [sneak + scroll and the shape outline](../COMMANDS.md#client-controls), [individual book covers](../ENCHANTMENTS.md#enchanted-books) and a [Short Grip crosshair](../enchantments/combat.md#short-grip) on 26.x. The server uses ordinary enchanted books and adds no custom items. A client installation alone can't add enchantments to a remote server.

## Configure a pack

Use `neoenchants` as the mod ID and [data pack namespace](../TAGS.md). To disable an enchantment or change a level cap, edit `config/neoenchants.json` and restart the server. The [shared work budget](../pack-configuration.md#shared-work-budget) defaults to 96 blocks and 3 ms per tick.

The same configuration can cover all five builds. Minecraft 1.21.1 accepts valid settings for Short Grip, Brace, Mooring and Air Reserves but leaves those enchantments unavailable. When moving a data pack between versions, check its [pack format](../TAGS.md).

[Try a Vein Mine pickaxe](../START_HERE.md) · [Troubleshoot an installation](troubleshooting.md)
