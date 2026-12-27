package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Slow the owner's predicted glide using a fresh, server-accepted movement sample. */
public final class Airbrake {
    private Airbrake() {}

    public static boolean brake(ServerPlayer player, Vec3 movement) {
        if (!player.isFallFlying() || !player.isShiftKeyDown() || player.onGround() || player.isPassenger()
            || player.isInLiquid() || player.getAbilities().flying || player.isSpectator() || !player.isAlive()
            || player.connection == null || !LoaderHooks.isRealPlayer(player)) {
            return false;
        }
        // Leave slow approaches alone. The legacy velocity packet also clamps Y outside this range.
        if (movement.horizontalDistanceSqr() < 0.01 || Math.abs(movement.y) > 3.9) { return false; }
        ItemStack wings = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!wings.is(Items.ELYTRA) || (wings.isDamageableItem() && wings.getDamageValue() >= wings.getMaxDamage() - 1)) {
            return false;
        }
        int level = EnchantmentLimits.itemLevel(player.level(), ModEnchantments.AIRBRAKE, wings);
        if (level < 1) { return false; }

        // Client movement drives gliding. Keep the server's observed displacement and fall tracking intact.
        double scale = switch (level) {
            case 1 -> 0.92;
            case 2 -> 0.84;
            case 3 -> 0.80;
            default -> 0.76;
        };
        player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), movement.multiply(scale, 1, scale)));
        return true;
    }
}
