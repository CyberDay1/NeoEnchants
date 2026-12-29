//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.client;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.ModEnchantments;
import com.cyberday1.neoenchants.common.effect.Spears;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.ClipContext;
import org.jetbrains.annotations.Nullable;

public final class ShortGripClient {
    private ShortGripClient() {}

    public static boolean active(LocalPlayer player) {
        if (!player.isShiftKeyDown() || player.isUsingItem() || player.isSpectator()) return false;
        var spear = player.getMainHandItem();
        return spear.is(ItemTags.SPEARS) && spear.has(DataComponents.PIERCING_WEAPON)
            && EnchantmentLimits.itemLevel(player.level(), ModEnchantments.SHORT_GRIP, spear) > 0;
    }

    // Vanilla's ordinary pick ray can miss a close target or pick a farther entity behind it.
    // Use the same collider, eligibility, movement cap and nearest contact as the jab.
    public static @Nullable Entity target(LocalPlayer player) {
        var range = player.getAttackRangeWith(player.getMainHandItem());
        var close = new AttackRange(0, Spears.SHORT_REACH, 0, Spears.SHORT_REACH, range.hitboxMargin(), range.mobFactor());
        return ProjectileUtil.getHitEntitiesAlong(player, close, target -> PiercingWeapon.canHitEntity(player, target),
                ClipContext.Block.COLLIDER)
            .map(block -> null, hits -> {
                var nearest = Spears.nearest(player.getEyePosition(), hits);
                return nearest.isEmpty() ? null : nearest.iterator().next().getEntity();
            });
    }
}
*///?}
