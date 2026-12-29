package com.cyberday1.neoenchants.neoforge;

import com.cyberday1.neoenchants.NeoEnchants;
import com.cyberday1.neoenchants.client.BookModels;
import com.cyberday1.neoenchants.client.ShapeClient;
import com.cyberday1.neoenchants.common.preview.OutlineSetting;
import com.cyberday1.neoenchants.common.preview.ShapePreview;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
//? if >=1.21.11 {
/*import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
*///?} else {
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
//?}

/** Never loaded on a dedicated server. */
@Mod(value = NeoEnchants.MOD_ID, dist = Dist.CLIENT)
public final class NeoEnchantsNeoForgeClient {
    public NeoEnchantsNeoForgeClient(IEventBus modBus) {
        BookModels.register(modBus);
        OutlineSetting.load(FMLPaths.CONFIGDIR.get());
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
            OutlineSetting.registerClientCommand(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(NeoEnchantsNeoForgeClient::onScroll);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ShapeClient.disconnect());
        //? if >=1.21.11 {
        /*NeoForge.EVENT_BUS.addListener((ExtractBlockOutlineRenderStateEvent e) -> {
            if (serverHasMod()) ShapeClient.drawPreview(e.getHitResult());
        });
        *///?} else {
        NeoForge.EVENT_BUS.addListener((RenderHighlightEvent.Block e) -> {
            if (serverHasMod()) {
                ShapeClient.drawPreview(e.getTarget(), e.getPoseStack(), e.getCamera().getPosition());
            }
        });
        //?}
    }

    private static boolean serverHasMod() {
        var connection = Minecraft.getInstance().getConnection();
        return ShapePreview.ready() && ShapePreview.supports(connection);
    }

    // NeoForge added accumulated steps partway through the 26.1 and 26.2 lines.
    // Older events expose only raw deltas, so use the dominant axis on those builds.
    private static final ToDoubleFunction<InputEvent.MouseScrollingEvent> STEP_X =
        axis("getAccumulatedScrollX", InputEvent.MouseScrollingEvent::getScrollDeltaX);
    private static final ToDoubleFunction<InputEvent.MouseScrollingEvent> STEP_Y =
        axis("getAccumulatedScrollY", InputEvent.MouseScrollingEvent::getScrollDeltaY);

    private static ToDoubleFunction<InputEvent.MouseScrollingEvent> axis(
            String name, ToDoubleFunction<InputEvent.MouseScrollingEvent> fallback) {
        try {
            var method = InputEvent.MouseScrollingEvent.class.getMethod(name);
            return event -> {
                try {
                    return ((Number) method.invoke(event)).doubleValue();
                } catch (ReflectiveOperationException inaccessible) {
                    return fallback.applyAsDouble(event);
                }
            };
        } catch (NoSuchMethodException missing) {
            return fallback;
        }
    }

    private static void onScroll(InputEvent.MouseScrollingEvent e) {
        Minecraft client = Minecraft.getInstance();
        ShapePreview.handleScroll(client.player, client.getConnection(), STEP_X.applyAsDouble(e), STEP_Y.applyAsDouble(e), e);
    }
}
