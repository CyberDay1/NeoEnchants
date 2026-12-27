package com.cyberday1.neoenchants.common;

import com.cyberday1.neoenchants.NeoEnchants;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** Player identity, attachments and optional client channels supplied by NeoForge. */
public final class LoaderHooks {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, NeoEnchants.MOD_ID);
    private static final Supplier<AttachmentType<String>> SHAPE = ATTACHMENTS.register("stone_shape", () -> AttachmentType.builder(() -> "")
        //? if >=1.21.6 {
        /*.serialize(Codec.STRING.fieldOf("id"))
        *///?} else {
        .serialize(Codec.STRING)
        //?}
        .copyOnDeath().build());
    private static final Supplier<AttachmentType<MobEffectInstance>> VISION = ATTACHMENTS.register("borrowed_night_vision",
        () -> AttachmentType.builder(() -> new MobEffectInstance(MobEffects.NIGHT_VISION, 0))
            //? if >=1.21.6 {
            /*.serialize(MobEffectInstance.CODEC.fieldOf("effect"))
            *///?} else {
            .serialize(MobEffectInstance.CODEC)
            //?}
            .build());

    private LoaderHooks() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static boolean isRealPlayer(ServerPlayer player) {
        return !(player instanceof FakePlayer);
    }

    static String loadShape(ServerPlayer player) {
        return player.hasData(SHAPE) ? player.getData(SHAPE) : "";
    }

    static void saveShape(ServerPlayer player, String id) {
        player.setData(SHAPE, id);
    }

    static void saveVision(ServerPlayer player, MobEffectInstance effect) {
        player.setData(VISION, effect);
    }

    static @Nullable MobEffectInstance takeVision(ServerPlayer player) {
        return player.removeData(VISION);
    }

    static boolean send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection == null || !player.connection.hasChannel(payload)) { return false; }
        player.connection.send(payload);
        return true;
    }
}
