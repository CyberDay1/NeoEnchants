# ![NeoEnchants](docs/assets/neoenchants-banner.png)

Mine an iron vein and send the ingots straight to your inventory. Replant a field as you harvest it. Find your portal with a compass. NeoEnchants brings survival enchantments to the gear you already use on NeoForge.

**[Download NeoEnchants from GitHub Releases](https://github.com/CyberDay1/NeoEnchants/releases/latest)** · [Check your Minecraft, Java and NeoForge versions](docs/guides/installation.md#choose-a-build)

**Minecraft 1.21.1 has 20 enchantments.** The four **26.x** builds have **24**, adding two for spears, one for happy ghast harnesses and one for nautilus armor.

**[Get started](docs/START_HERE.md)** · **[All enchantments](docs/ENCHANTMENTS.md)** · **[Commands](docs/COMMANDS.md)** · **[Pack configuration](docs/pack-configuration.md)** · **[Java API](docs/JAVA_API.md)**

## Where to start

| I want to… | Start here |
|---|---|
| Mine a vein and bring the ingots straight to my inventory | [Your first pickaxe](docs/START_HERE.md) |
| Switch between tunnels, stairs and single blocks | [Commands and controls](docs/COMMANDS.md#players) |
| Find the right enchantment for a tool, weapon or mount | [Enchantment index](docs/ENCHANTMENTS.md) |
| Set up a dedicated server or single-player world | [Installation](docs/guides/installation.md) |
| Disable an enchantment or allow higher ranks | [Pack configuration](docs/pack-configuration.md) |
| Spread large jobs across server ticks | [Shared work budget](docs/pack-configuration.md#shared-work-budget) |
| Add a modded ore, crop or tree | [Data pack tags](docs/TAGS.md) |
| Check the effective rank on an item in my mod | [Java API](docs/JAVA_API.md) |

## Playing on a server

Install NeoEnchants on the server. Players can use the enchantments without installing it locally. A Vein Mine pickaxe starts with a **3×3 tunnel in stone**. Use `/neoenchants shape off` for single stone blocks while keeping ore veins and shovel chains.

In **1.0.1**, run `/neoenchants help` for a reminder. Use `/neoenchants precision on` near a build to mine, cut, harvest, till or shear one target at a time. Use `/neoenchants precision off` to resume area effects with your saved shape. To stop a queued job without changing settings, run `/neoenchants cancel` or switch tools.

A matching client installation adds [shape previews, high contrast and sneak + scroll](docs/COMMANDS.md#client-controls), a close-range spear indicator on 26.x and [distinct artwork for enchanted books](docs/ENCHANTMENTS.md#enchanted-books).

Use `neoenchants` as the mod ID and data pack namespace. The full ID for Vein Mine is `neoenchants:vein_mine`.

## Building from source

Run the Gradle wrapper from the repository root with JDK 25. The Minecraft 1.21.1 build also needs a JDK 21 installation that Gradle can find.

```powershell
.\gradlew.bat :1.21.1-neoforge:build
```

Use `.\gradlew.bat chiseledBuild` to build all five versions. To build another version individually, substitute `26.1.2-neoforge`, `26.2-neoforge`, `26.3-neoforge` or `26.4.1-neoforge` for the other targets. Each build writes its jar to `versions/<target>/build/libs/`.

[Build and release](DEVELOPMENT.md) · [Documentation home](docs/index.md) · [Troubleshooting](docs/guides/troubleshooting.md) · [License](LICENSE)
