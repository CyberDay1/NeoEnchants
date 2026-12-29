package com.cyberday1.neoenchants.neoforge;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.common.AreaQueue;
import com.cyberday1.neoenchants.common.Cavesight;
import com.cyberday1.neoenchants.common.EnchantmentLimits;
import com.cyberday1.neoenchants.common.Kills;
import com.cyberday1.neoenchants.common.LoaderHooks;
import com.cyberday1.neoenchants.common.ModCommand;
import com.cyberday1.neoenchants.common.ShapeSetting;
import com.cyberday1.neoenchants.common.effect.Bulwark;
import com.cyberday1.neoenchants.common.effect.Concussion;
import com.cyberday1.neoenchants.common.effect.Farming;
import com.cyberday1.neoenchants.common.effect.Preservation;
import com.cyberday1.neoenchants.common.effect.Smothering;
import com.cyberday1.neoenchants.common.preview.ShapePayloads;
import com.cyberday1.neoenchants.common.preview.ShapePreview;
//? if >=1.21.11 {
/*import com.cyberday1.neoenchants.common.effect.Spears;
*///?}
import com.cyberday1.neoenchants.common.effect.SureGrip;
import com.cyberday1.neoenchants.common.effect.Wayback;
import com.cyberday1.neoenchants.common.effect.WolfGuard;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(NeoEnchants.MOD_ID)
public final class NeoEnchantsNeoForge {
    public NeoEnchantsNeoForge(IEventBus modBus) {
        EnchantmentLimits.initialize(FMLPaths.CONFIGDIR.get().resolve(NeoEnchants.MOD_ID + ".json"));
        LoaderHooks.register(modBus);
        modBus.addListener(NeoEnchantsNeoForge::onPayloads);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                ShapeSetting.sync(p);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AreaQueue::placed);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> AreaQueue.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                AreaQueue.cancel(p);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                AreaQueue.cancel(p);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> AreaQueue.stop(e.getServer()));
        Bulwark.register();
        Preservation.register();
        Wayback.register();
        WolfGuard.register();
        //? if >=1.21.11 {
        /*Spears.register();
        *///?}
        NeoForge.EVENT_BUS.addListener(Farming::onTrample);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SureGrip::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(Concussion::onDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> Kills.died(e.getEntity(), e.getSource()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingExperienceDropEvent e) ->
            e.setDroppedExperience(Kills.xp(e.getEntity(), e.getDroppedExperience())));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                ShapeSetting.tick(p);
                Cavesight.tick(p);
                Smothering.tick(p);
                SureGrip.tick(p);
            }
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> ModCommand.register(e.getDispatcher()));
    }

    /** Optional: clients and servers without the mod still connect. */
    private static void onPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
            .playToServer(ShapePayloads.Scroll.TYPE, ShapePayloads.Scroll.CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer p) {
                    ShapeSetting.legacyChange(p, payload.forward());
                }
            })
            .playToServer(ShapePayloads.Change.TYPE, ShapePayloads.Change.CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer p) {
                    ShapeSetting.change(p, payload);
                }
            })
            .playToClient(ShapePayloads.State.TYPE, ShapePayloads.State.CODEC, (payload, context) -> ShapePreview.receive(payload))
            .playToClient(ShapePayloads.Busy.TYPE, ShapePayloads.Busy.CODEC, (payload, context) -> ShapePreview.receive(payload))
            .playToClient(ShapePayloads.Sync.TYPE, ShapePayloads.Sync.CODEC, (payload, context) -> ShapePreview.receive(payload));
    }
}
