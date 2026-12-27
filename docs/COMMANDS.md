---
title: Commands and controls
parent: Guides
nav_order: 3
---

# Commands and controls

Use `/neoenchants` in chat. Replace `<required>` arguments and leave out `[optional]` arguments you don't need. The server supplies the [enchantments](ENCHANTMENTS.md) and commands. Installing NeoEnchants on your client adds a scroll shortcut and a stone shape preview.

## Players

### Choose a mining shape

| Command | Effect |
|---|---|
| `/neoenchants shape` | Show your current stone shape. |
| `/neoenchants shape <name>` | Choose `tunnel` (default), `narrow`, `stairs_up`, `stairs_down` or `off`. |
| `/neoenchants outline` | Toggle the preview on a client with NeoEnchants installed. |
| `/neoenchants outline on` or `/neoenchants outline off` | Turn the preview on or off explicitly. |

The server remembers your shape across deaths and logins. You can change it empty-handed. Try `/neoenchants shape off` to mine stone one block at a time while keeping [Vein Mine](enchantments/mining.md#vein-mine) active on ores and soil.

With the optional client installed, hold a Vein Mine pickaxe in your main hand and **sneak + scroll**. Scroll down to advance through the shapes in the order above, or up to go back. Your hotbar selection stays put. Release Sneak and aim at eligible stone. The outline waits for the server to confirm your selection. Protection and Unbreaking can change the actual result.

The outline starts on. Your client handles this command locally, so a server cannot change your saved preference. The setting lives in `config/neoenchants-client.properties`. For a wider turquoise outline with a dark border, set `highContrast=true` in that file and restart the game. You can also set `outline=false` or `outline=true` there.

### Use your gear

These actions use your regular Minecraft controls. Sneak defaults to Left Shift.

| Enchantment | What to do |
|---|---|
| Vein Mine, Lumberjack | Sneak as you break a block to take just that block. Smelter, Ender-Pull and Intuition stay active. |
| Cultivator, Flock | Sneak while tilling or shearing to work on a single block or sheep. |
| Harvester | Break a ripe crop. Sneaking still harvests the surrounding field. |
| Recall | Throw a Loyalty trident and press sneak while it's still outbound. If you threw it while sneaking, release and press again. |
| Concussion | Land a mace smash to stagger nearby hostiles. |
| Bulwark | Face the explosion and block it with your shield. Keep allies close behind you. |
| Airbrake | Hold sneak while gliding to slow down horizontally. Release it to stop braking. |
| Smothering | Move clear of the heat and crouch motionless on the ground for 30 ticks, about 1.5 seconds. |
| Wayback | Carry an unbound enchanted compass across dimensions to mark your arrival. |
| Short Grip (26.x) | Sneak and press Attack with a spear to jab one target closer than two blocks. |
| Brace (26.x) | Crouch, stand still on the ground and hold Use to charge your spear toward an incoming hostile. Start a fresh charge for another stop. |
| Mooring (26.x) | Dismount last to park a happy ghast wearing the enchanted harness. Mount again to release it. |
| Air Reserves (26.x) | Dismount a nautilus wearing the enchanted armor to keep Breath of the Nautilus. |

Large mining, felling and harvesting jobs share a [server work budget](pack-configuration.md#shared-work-budget). Watch above the hotbar for the start and end of a queued job. Keep the same tool in hand and stay within 16 blocks of the first block. While the job runs, the outline stays hidden and breaking another block won't start a second area. A ripe crop you break with Harvester can still replant itself.

## Operators

You need game master permission, normally level 2. Run these commands as a player holding the item in your **main hand**. Use a short [enchantment ID](ENCHANTMENTS.md) such as `vein_mine`. Tab completion lists the available names for each command.

| Command | Effect |
|---|---|
| `/neoenchants apply <id> [level]` | Apply one enabled enchantment at a normal level. Incompatible items and conflicting enchantments prevent the change. |
| `/neoenchants apply all [level]` | Apply every compatible, enabled enchantment. Report skips, including conflicts and levels above an enchantment's normal maximum. |
| `/neoenchants overlevel <id> <level>` | Set a level above the normal maximum and within the server cap. Only eligible IDs appear. |
| `/neoenchants remove <id>` | Remove one enchantment from this mod, even if the server has disabled it. |
| `/neoenchants remove all` | Remove all enchantments from this mod. Vanilla and other mods' enchantments stay on the item. |

Use positive whole numbers for levels. For example, use `/neoenchants apply vein_mine 5` for V or `/neoenchants overlevel vein_mine 6` for VI if the pack allows it. Omitting the level on `apply` gives each enchantment its normal maximum and preserves an existing higher level. Giving a level explicitly can lower the current level.

Try these commands on a fresh pickaxe with the default settings.

```text
/neoenchants apply all 3
/neoenchants overlevel vein_mine 8
/neoenchants remove intuition
```

The first command gives Vein Mine III and Intuition III. The others raise Vein Mine to VIII and remove Intuition.

Edit [`config/neoenchants.json`](pack-configuration.md) on the server or in your single-player installation to change enabled enchantments, level limits or the shared work budget. Restart the server or game to read changes. `/reload` keeps the startup settings.
