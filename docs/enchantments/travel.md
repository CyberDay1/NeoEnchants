---
title: Travel and survival
parent: Enchantments
nav_order: 4
permalink: /enchantments/travel
---

# Travel and survival

These four [enchantments](../ENCHANTMENTS.md) work on every supported version. Carry a Wayback compass through a portal and wear a Cavesight II helmet to explore the tunnels on the other side.

**[Cavesight](#cavesight)** · **[Wayback](#wayback)** · **[Airbrake](#airbrake)** · **[Smothering](#smothering)**

---

## Cavesight

`neoenchants:cavesight` · Helmet · Normal cap II

Wear the helmet underground for Night Vision. Torches and other block light are fine. In dimensions with skylight, **no skylight can reach your eyes**, even at night.

| Level | Where it works | Cover you need |
|---|---|---|
| I | Overworld and similar skylit dimensions without a ceiling | Your eyes must be at least 8 blocks below the surface. Water and leaves don't count as ground. |
| II | All of the above, plus the Nether, the End and dimensions with a ceiling or no skylight | In those additional dimensions, at least 8 of the 16 blocks directly above your eyes must be full, solid blocks. Leaves don't count. |

In the Nether, walk into a tunnel to test level II. A distant bedrock roof over a lava sea won't do it. Cavesight checks twice a second and gives you about three seconds of light when you leave cover. Removing your helmet ends its effect on the next check.

A Night Vision potion keeps counting down while the helmet works. When you remove the helmet, any remaining potion time still applies, even after saving or returning from the End. On your first login after updating from 1.0.0, a previous helmet effect without a recorded source can last until its timer runs out.

---

## Wayback

`neoenchants:wayback` · Compass · Normal cap I

**Carry an unbound compass enchanted with Wayback when you change dimensions.** Wayback points to the block where you arrived. You'll see the coordinates above your hotbar. Walk away from your Nether portal and the needle points back to the Nether side.

Each crossing replaces the previous destination, including a return through the End credits. Traveling within one dimension leaves it alone. A compass already bound to a lodestone keeps that binding, so use a separate compass for Wayback.

---

## Airbrake

`neoenchants:airbrake` · Elytra · Normal cap II · Overlevel cap IV

**Hold Sneak while gliding** to slow your approach to a landing. Release Sneak to glide normally. Start braking before you reach a wall. Airbrake reduces horizontal speed and leaves vertical speed alone, so you can still take damage in a steep dive.

| Level | Horizontal speed removed per braking update |
|---|---|
| I | 8% |
| II | 16% |
| III | 20% |
| IV | 24% |

Braking stops at very low horizontal speed. On a server with noticeable delay, leave extra room to brake and steer. Levels III and IV require [overlevels](../pack-configuration.md#supported-overlevels).

---

## Smothering

`neoenchants:smothering` · Chest armor · Normal cap I

If you catch fire, get clear of the flames, lava, lit campfire or lava cauldron. **Stand still on the ground and hold Sneak for 30 consecutive ticks** (1.5 seconds at normal speed) to put the fire out.

Moving, jumping or releasing Sneak resets the count. Dismount first if you're riding. You'll still take fire damage while you wait.
