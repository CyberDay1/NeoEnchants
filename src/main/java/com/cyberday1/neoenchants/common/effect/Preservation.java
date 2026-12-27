package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.ModEnchantments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
//? if >=1.21.11 {
/*import net.minecraft.tags.ItemTags;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.level.block.CopperGolemStatueBlock;
*///?} else {
import net.neoforged.neoforge.common.util.TriState;
//?}

/** Preservation leaves one durability. Repairing the stack restores its use immediately. */
public final class Preservation {
    private Preservation() {}

    /** Only intervene if the final wear, after Unbreaking, would destroy the item. */
    public static int limitWear(ServerLevel level, ItemStack stack, int wear) {
        if (wear <= 0 || !stack.isDamageableItem()) { return wear; }
        int left = stack.getMaxDamage() - stack.getDamageValue();
        if (wear < left || EnchantmentLimits.itemLevel(level, ModEnchantments.PRESERVATION, stack) == 0) { return wear; }
        return Math.max(0, left - 1);
    }

    public static boolean warnIfBlocked(Player player, ItemStack stack) {
        if (!stack.isDamageableItem() || stack.getMaxDamage() - stack.getDamageValue() > 1
            || player.hasInfiniteMaterials() || player.isSpectator()
            || EnchantmentLimits.itemLevel(player.level(), ModEnchantments.PRESERVATION, stack) == 0) {
            return false;
        }
        Mc.actionBar(player, Component.translatableWithFallback("neoenchants.preservation.repair",
            "Repair %s before using it again", stack.getHoverName()));
        return true;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.LeftClickBlock e) -> {
            if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !warnIfBlocked(e.getEntity(), e.getItemStack())) {
                return;
            }
            // Let the server acknowledge the client's prediction. The destroyBlock hook vetoes the break.
            if (e.getEntity() instanceof ServerPlayer) {
                e.setUseBlock(TriState.FALSE);
            } else {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock e) -> {
            if (!warnIfBlocked(e.getEntity(), e.getItemStack())) { return; }
            e.setUseItem(TriState.FALSE); // still allow containers, doors and anvils
            //? if >=1.21.11 {
            /*// The statue itself applies the axe action before the axe gets a turn.
            if (e.getItemStack().is(ItemTags.AXES) && e.getLevel().getBlockState(e.getPos()).getBlock() instanceof CopperGolemStatueBlock)
                e.setUseBlock(TriState.FALSE);
            *///?}
        });
        //? if >=1.21.11 {
        /*NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteract e) -> {
            if (e.getTarget() instanceof CopperGolem && e.getItemStack().is(ItemTags.AXES) && warnIfBlocked(e.getEntity(), e.getItemStack()))
                e.setCanceled(true);
        });
        *///?}
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickItem e) -> {
            if (warnIfBlocked(e.getEntity(), e.getItemStack())) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (LivingEntityUseItemEvent.Start e) -> {
            if (e.getEntity() instanceof Player p && warnIfBlocked(p, e.getItem())) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (LivingEntityUseItemEvent.Tick e) -> {
            if (e.getEntity() instanceof Player p && warnIfBlocked(p, e.getItem())) {
                e.setCanceled(true);
                p.stopUsingItem(); // a spear can wear out mid-charge
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (LivingEntityUseItemEvent.Stop e) -> {
            if (e.getEntity() instanceof Player p && warnIfBlocked(p, e.getItem())) {
                e.setCanceled(true);
            }
        });
    }
}
