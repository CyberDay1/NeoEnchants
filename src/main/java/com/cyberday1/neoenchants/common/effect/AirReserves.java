//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.item.ItemStack;

public final class AirReserves {
    private AirReserves() {}

    public static void dismounted(ServerPlayer player, AbstractNautilus mount) {
        if (!player.isAlive() || player.isSpectator() || !LoaderHooks.isRealPlayer(player)) return;
        ItemStack armor = mount.getItemBySlot(EquipmentSlot.BODY);
        int rank = EnchantmentLimits.itemLevel(player.level(), ModEnchantments.AIR_RESERVES, armor);
        if (rank < 1 || Mc.enchantment(player.level(), ModEnchantments.AIR_RESERVES)
            .filter(key -> key.value().isSupportedItem(armor)).isEmpty()) return;

        int duration = 200 * Math.min(5, rank);
        MobEffectInstance current = player.getEffect(MobEffects.BREATH_OF_THE_NAUTILUS);
        if (current != null && !current.endsWithin(duration - 1)) return;
        // Vanilla keeps a weaker, longer effect behind a stronger one. Preserve its display settings too.
        // Breath pauses underwater air consumption without filling the air meter.
        player.addEffect(new MobEffectInstance(MobEffects.BREATH_OF_THE_NAUTILUS, duration, 0,
            current == null || current.isAmbient(), current == null || current.isVisible(), current == null || current.showIcon()), mount);
    }
}
*///?}
