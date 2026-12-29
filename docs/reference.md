---
title: Pack authors
nav_order: 4
has_children: true
has_toc: false
permalink: /reference
---

# Pack authors

Choose where to make a change and when to test it. The server decides which enchantments and ranks take effect.

| I want to… | Change | Apply it |
|---|---|---|
| Disable Smelter or limit Vein Mine to VII | [Pack configuration](pack-configuration.md#example-pack) | Restart the server or game. |
| Keep ordinary survival levels across a pack | [Overlevel settings](pack-configuration.md#supported-overlevels) | Restart, then check command suggestions. |
| Spread mining, forestry and harvesting over more ticks | [Shared work budget](pack-configuration.md#shared-work-budget) | Restart and try a large job. |
| Exempt iron from Smelter or include a new tree | [Data pack tags](TAGS.md) | Load the pack and run `/reload`. |
| Restyle individual enchanted books | [Book cover resources](pack-configuration.md#book-cover-resources) | Reload client resources and compare single and mixed books. |
| Set limits from another mod or read an item's rank | [Java API](JAVA_API.md) | Register restrictions before server data loads and query the active world during play. |

## Check a change

In a test world with [operator permissions](COMMANDS.md#operators), run `/neoenchants status vein_mine` to check the effective cap. Try changes on a fresh item so an old stored rank doesn't hide the result. Test [claims, pickups and shared fights](pack-configuration.md#check-mod-interactions) alongside your other mods. If you distribute a pack for more than one Minecraft version, check the [enchantment index](ENCHANTMENTS.md) for gear marked **26.x**.
