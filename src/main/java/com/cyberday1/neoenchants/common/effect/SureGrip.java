package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Cancel the airborne mining penalty only while the player is on a climbable block. */
public final class SureGrip {
    private static final float AIR_PENALTY = 5.0F;
    private static final AttributeModifier GRIP = new AttributeModifier(RegistryIds.modId("sure_grip"),
        AIR_PENALTY - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private SureGrip() {}

    private static boolean active(Player player) {
        if (player.onGround() || player.isPassenger() || player.getAbilities().flying || !player.isAlive()) {
            return false;
        }
        if (player instanceof ServerPlayer server && !LoaderHooks.isRealPlayer(server)) { return false; }
        var leggings = player.getItemBySlot(EquipmentSlot.LEGS);
        return !leggings.isEmpty() && EnchantmentLimits.itemLevel(player.level(), ModEnchantments.SURE_GRIP, leggings) > 0
            && player.onClimbable();
    }

    /** Sync the vanilla attribute so clients without the mod also predict the faster break. */
    public static void tick(ServerPlayer player) {
        var speed = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (speed == null) { return; }
        boolean climbing = active(player);
        if (climbing == speed.hasModifier(GRIP.id())) { return; }
        if (climbing) {
            speed.addTransientModifier(GRIP);
        } else {
            speed.removeModifier(GRIP.id());
        }
    }

    /** A movement or equipment change can precede the next tick or attribute packet. Correct only that gap. */
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        var speed = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (speed == null || event.getNewSpeed() <= 0) { return; }
        boolean climbing = active(player);
        if (climbing != speed.hasModifier(GRIP.id())) {
            event.setNewSpeed(climbing ? event.getNewSpeed() * AIR_PENALTY : event.getNewSpeed() / AIR_PENALTY);
        }
    }
}
