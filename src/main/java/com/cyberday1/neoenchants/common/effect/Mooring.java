//? if >=1.21.11 {
/*package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.item.ItemStack;

public final class Mooring {
    private static final String PARKED = NeoEnchants.MOD_ID + ":moored";

    private Mooring() {}

    private static boolean eligible(HappyGhast ghast) {
        if (ghast.isVehicle() || ghast.isBaby() || !ghast.isAlive()) return false;
        ItemStack harness = ghast.getBodyArmorItem();
        return harness.is(ItemTags.HARNESSES) && EnchantmentLimits.itemLevel(ghast.level(), ModEnchantments.MOORING, harness) > 0;
    }

    // Called after vanilla removes the passenger. Another rider must be able to take the controls.
    public static void dismount(HappyGhast ghast, Entity passenger) {
        if (!(passenger instanceof ServerPlayer player) || !LoaderHooks.isRealPlayer(player) || !eligible(ghast)) return;
        ghast.stopInPlace();
        ghast.getPersistentData().putBoolean(PARKED, true);
    }

    public static void release(HappyGhast ghast) {
        if (ghast.level() instanceof ServerLevel) ghast.getPersistentData().remove(PARKED);
    }

    // The marker survives a chunk reload. The harness itself never carries a parked state to another ghast.
    public static boolean retainParkingIfEligible(HappyGhast ghast) {
        if (!(ghast.level() instanceof ServerLevel) || !ghast.getPersistentData().contains(PARKED)) return false;
        if (eligible(ghast)) return true;
        release(ghast);
        return false;
    }
}
*///?}
