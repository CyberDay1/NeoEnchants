---
title: Commands and controls
parent: Guides
nav_order: 3
---

# Commands and controls

Run `/neoenchants help` in chat for a reminder. Replace `<required>` arguments and leave out `[optional]` arguments you don't need.

**[Player commands](#players)** · **[Client controls](#client-controls)** · **[Gear controls](#use-your-gear)** · **[Operator commands](#operators)**

## Players

**Near a build, use `/neoenchants precision on`.** It stops queued work and limits Vein Mine, Lumberjack, Harvester, Cultivator and Flock to one block, plant or sheep at a time. Smelter, Ender-Pull and Intuition still work. A ripe crop can still pay for its own replant.

These commands work without operator permission or a client installation. The server remembers your precision setting and stone shape across deaths and logins.

| Command | Effect |
|---|---|
| `/neoenchants help` | Show a short guide to your controls. |
| `/neoenchants precision` | Check whether precision is on. It starts off. |
| `/neoenchants precision on` | Stop your queued job and work on one target at a time. |
| `/neoenchants precision off` | Resume area effects with your saved shape. |
| `/neoenchants cancel` | Stop your current queued job and keep your settings. |
| `/neoenchants shape` | Show your saved stone shape. |
| `/neoenchants shape <name>` | Choose `tunnel` (default), `narrow`, `stairs_up`, `stairs_down` or `off`. |

### Choose a mining shape

The default [Vein Mine](enchantments/mining.md#vein-mine) cut opens a 3×3 tunnel in stone. Try `/neoenchants shape narrow` for a 1×2 passage. Use `/neoenchants shape off` for single stone blocks. **Off still chains ores, obsidian and shovel digs.** Precision limits all three. You can set the shape empty-handed or while precision is on.

Watch above the hotbar for tool tips and the start, completion or cancellation of [queued work](pack-configuration.md#shared-work-budget). Changing the shape by command affects the **next** cut. To stop work now, switch tools or use `/neoenchants cancel`. Finished breaks and rewards stand.

### Client controls

Install NeoEnchants locally to use these commands. Each command **toggles** its setting. Add `on` or `off` to choose explicitly, for example `/neoenchants outline contrast on`.

| Command | Effect |
|---|---|
| `/neoenchants outline` | Preview your stone cut. |
| `/neoenchants outline contrast` | Use a wider turquoise outline with a dark border. |
| `/neoenchants covers` | Show [book covers](ENCHANTMENTS.md#enchanted-books) for single enchantments. |

The client saves these choices in `config/neoenchants-client.properties`. If you edit it by hand, restart the game. The defaults are `outline=true`, `highContrast=false` and `bookCovers=true`. A server can't change the file.

Hold a Vein Mine pickaxe in your main hand and **sneak + scroll**. Scroll down to advance through the shapes in order, or up to go back. Pause to hear or see the final choice. When precision is on or a job is running, scrolling changes hotbar slots as usual.

On a touchpad, NeoEnchants uses accumulated scroll steps when NeoForge supplies them. On 1.21.1 and older builds of 26.1 and 26.2, the stronger direction of a diagonal swipe wins. You can always choose a shape by command.

Release Sneak and aim at eligible stone with the HUD visible. The outline waits for the latest server confirmation and stays hidden during precision mode or a queued job. Fainter lines show edges behind blocks. Adventure mode requires permission to break the target. Server protections and Unbreaking rolls can still change the result.

### Use your gear

These actions use your regular Minecraft controls. Sneak defaults to Left Shift.

| Enchantment | What to do |
|---|---|
| Vein Mine, Lumberjack | Sneak as you break a block to take just that block. Smelter, Ender-Pull and Intuition stay active. |
| Cultivator, Flock | Sneak while tilling or shearing to work on a single block or sheep. |
| Harvester | Break a ripe crop. Sneaking still harvests the surrounding field. Use `/neoenchants precision on` for one crop. |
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

To let a queued job finish, keep the same tool in hand and stay within 16 blocks of the first block. Breaking another block with that tool won't start a second area. A ripe crop you break with Harvester can still replant itself.

## Operators

You need game master permission, normally level 2. Use a short [enchantment ID](ENCHANTMENTS.md) such as `vein_mine`. Tab completion lists the available names for each command. You can check `status` empty-handed or from the console. For commands that change an item, hold it in your **main hand**.

| Command | Effect |
|---|---|
| `/neoenchants status <id>` | Check whether an enchantment is disabled or see its normal maximum and effective server cap. |
| `/neoenchants apply <id> [level]` | Apply one enabled enchantment at a normal level. Incompatible items and conflicting enchantments prevent the change. |
| `/neoenchants apply all [level]` | Apply every compatible, enabled enchantment. Report skips, including conflicts and levels above an enchantment's normal maximum. |
| `/neoenchants overlevel <id> <level>` | Set a level above the normal maximum and within the server cap. Only eligible IDs appear. |
| `/neoenchants remove <id>` | Remove one enchantment from this mod, even if the server has disabled it. |
| `/neoenchants remove all` | Remove all enchantments from this mod. Vanilla and other mods' enchantments stay on the item. |

Use positive whole numbers for levels. For example, use `/neoenchants apply vein_mine 5` for V or `/neoenchants overlevel vein_mine 6` for VI if the pack allows it. Omitting the level on `apply` gives each enchantment its normal maximum and preserves an existing higher level. Giving a level explicitly can lower the current level.

**Kept** shows the stored rank and the rank the server allows for it. For example, an item storing VIII can work at V after a pack change. Bulk results list skips by cause. Both `apply` and `overlevel` respect the held item's NeoForge compatibility checks, including supported enchanted books. If the server allows no overlevels, the `overlevel` command disappears.

Try these commands on a fresh pickaxe with the default settings.

```text
/neoenchants apply all 3
/neoenchants overlevel vein_mine 8
/neoenchants remove intuition
```

The first command gives Vein Mine III and Intuition III. The others raise Vein Mine to VIII and remove Intuition.

Edit [`config/neoenchants.json`](pack-configuration.md) on the server or in your single-player installation to change enabled enchantments, level limits or the shared work budget. Restart the server or game to read changes. `/reload` keeps the startup settings.
