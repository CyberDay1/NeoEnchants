---
title: Weapons and shields
parent: Enchantments
nav_order: 3
permalink: /enchantments/combat
---

# Weapons and shields

Use these [enchantments](../ENCHANTMENTS.md) to interrupt attacks, recall a missed throw or cover a teammate. Sure Grip also helps you dig from a ladder. The two spear enchantments require Minecraft 26.x.

**[Concussion](#concussion)** · **[Recall](#recall)** · **[Sure Grip](#sure-grip)** · **[Bulwark](#bulwark)** · **[Short Grip](#short-grip)** · **[Brace](#brace)**

---

## Concussion

`neoenchants:concussion` · Mace, main hand · Normal cap II

Land a smash after falling more than 1.5 blocks without gliding. Hostile mobs within **3.5 blocks of the target** pause their movement and attacks for **0.5 seconds at I** or **1 second at II**. The smash keeps its normal knockback and the stagger adds no damage.

A smash can interrupt a skeleton drawing its bow or stop a creeper from priming naturally. A creeper lit with flint and steel stays lit. A staggered ravager cannot knock you back with a roar while the stagger lasts. Players, pets, allies, bosses, wardens and calm neutral mobs are unaffected.

---

## Recall

`neoenchants:recall` · Trident, either hand · Normal cap I

**Recall needs Loyalty on the same trident.** You can roll Recall by itself, but it can't return a trident until you add Loyalty. Watch for a reminder above the hotbar when you hold one without Loyalty.

If your throw is about to miss, **press Sneak while the trident is still flying out** to start its return before it hits anything. If you threw while sneaking, release Sneak and press it again. You can switch items after throwing.

The returning trident passes through mobs harmlessly. Keep an inventory slot free to pick it up. Recall is incompatible with Riptide.

---

## Sure Grip

`neoenchants:sure_grip` · Leggings · Normal cap I

Wear the leggings while mining from a ladder, vines or scaffolding. Being airborne normally cuts your mining speed to one fifth. Sure Grip cancels that penalty so you can open a side tunnel at your usual ground speed.

It works automatically while you're on a climbable block. Jumping clear, riding or flying ends the effect. You can combine it with Swift Sneak.

---

## Bulwark

`neoenchants:bulwark` · Shield, either hand · Normal cap II · Overlevel cap IV

**Face the blast and block it with your shield.** Cover extends behind you in a cone within 30° of the line from the explosion through you. Both angle and distance include height. For example, if the blast comes from below, the cone points upward behind you.

| Level | Cover distance | Blast damage reduction |
|---|---|---|
| I | 3 blocks | 50% |
| II | 3 blocks | 75% |
| III | 4 blocks | 75% |
| IV | 5 blocks | 75% |

Cover protects villagers, allied players and tamed pets belonging to you or an ally, including owned horses and llamas. Two players without teams count as allies. Only the strongest shield counts. Blast knockback and shield wear still apply.

For an armored wolf, Bulwark reduces the damage the armor absorbs **before** Minecraft rounds up the durability cost. A small hit can still cost one point.

Levels III and IV require [overlevels](../pack-configuration.md#supported-overlevels). With [command permission](../COMMANDS.md), hold the shield in your main hand and run `/neoenchants overlevel bulwark 4` for five blocks of cover.

---

## Short Grip

`neoenchants:short_grip` · Spear, main hand · Normal cap I · 26.x only

**Sneak and press Attack** to jab a mob that's too close for a normal spear strike. The jab hits only the nearest target along your aim, with a contact point less than **2 blocks** from your eyes. It uses the normal cooldown and wear and skips Lunge.

With NeoEnchants on your client, the crosshair follows the jab's close-range check. If only the server has the mod, the standard spear indicator can miss a close target or suggest one outside jab range. The server always requires contact **under** two blocks, even while moving.

Release Sneak to regain normal reach, piercing and Lunge. You can put Short Grip, Brace and Lunge on the same spear.

---

## Brace

`neoenchants:brace` · Spear, either hand · Normal cap I · 26.x only

**Sneak, stand still on the ground and hold Use** to charge your spear. Aim down a passage at a hostile mob rushing straight at you. The target needs enough closing speed for your spear to deal normal damage. A walking zombie can be too slow. After the normal wind-up, Brace stops the horizontal movement of the first incoming hostile mob you damage. Hits that already knock back or dismount a target leave Brace ready.

Brace works **once per charge**. Release Use and charge again to stop another rush. Moving, riding or striking a mounted mob prevents the stop. Normal reach, damage and wear still apply.

Brace cancels horizontal motion directly. Knockback resistance alone won't prevent it, and bosses have no special exemption if they meet the usual conditions. A mob can start moving again immediately. Use the opening to step aside.
