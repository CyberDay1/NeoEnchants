package com.cyberday1.neoenchants.common.effect;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.adapter.Mc;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModEnchantments;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** A carried Wayback compass remembers the arrival block until its next dimension crossing. */
public final class Wayback {
    private static final String MARKER = NeoEnchants.MOD_ID + ":wayback";

    private Wayback() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getFrom() != event.getTo()) {
                arrive(event.getEntity());
            }
        });
        // Returning through the credits replaces the player instead of firing a dimension change.
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.isEndConquered()) {
                arrive(event.getEntity());
            }
        });
    }

    private static void arrive(Player player) {
        if (!(player instanceof ServerPlayer p) || !LoaderHooks.isRealPlayer(p)) { return; }
        Inventory inventory = p.getInventory();
        BlockPos pos = p.blockPosition();
        LodestoneTracker arrival = new LodestoneTracker(Optional.of(GlobalPos.of(p.level().dimension(), pos)), false);
        boolean bound = false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.is(Items.COMPASS)) { continue; }
            if (EnchantmentLimits.itemLevel(p.level(), ModEnchantments.WAYBACK, stack) == 0) {
                clear(stack);
                continue;
            }
            if (stack.has(DataComponents.LODESTONE_TRACKER) && !ownsTracker(stack)) {
                clear(stack); // a real lodestone or another mod has taken over
                continue;
            }
            stack.set(DataComponents.LODESTONE_TRACKER, arrival);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(MARKER, encode(arrival)));
            bound = true;
        }
        if (bound) {
            inventory.setChanged();
            p.inventoryMenu.broadcastChanges();
            Mc.actionBar(p, Component.translatableWithFallback("neoenchants.wayback.arrival",
                "Wayback remembers your arrival at %s, %s, %s", pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    private static Tag encode(LodestoneTracker tracker) {
        return LodestoneTracker.CODEC.encodeStart(NbtOps.INSTANCE, tracker).getOrThrow();
    }

    /** Other waypoints may also use tracked=false. Compare the complete saved target before changing it. */
    private static boolean ownsTracker(ItemStack stack) {
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return tracker != null && !tracker.tracked() && data != null && data.contains(MARKER)
            && encode(tracker).equals(data.copyTag().get(MARKER));
    }

    /** Strip our destination when the enchantment is removed. Leave player names and other data alone. */
    public static void clear(ItemStack stack) {
        if (!stack.is(Items.COMPASS) || !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MARKER)) {
            return;
        }
        if (ownsTracker(stack)) {
            stack.remove(DataComponents.LODESTONE_TRACKER);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(MARKER));
    }
}
