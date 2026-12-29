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
    // Presence marks a Cavesight grant. A zero-duration entry means no potion was borrowed.
    private static final Supplier<AttachmentType<MobEffectInstance>> VISION = ATTACHMENTS.register("borrowed_night_vision",
        () -> AttachmentType.builder(() -> new MobEffectInstance(MobEffects.NIGHT_VISION, 0))
            //? if >=1.21.6 {
            /*.serialize(MobEffectInstance.CODEC.fieldOf("effect"))
            *///?} else {
            .serialize(MobEffectInstance.CODEC)
            //?}
            .build());
    // Player clones share an entity id, but never the old effect instance or check timer.
    private static final Supplier<AttachmentType<Cavesight.State>> VISION_STATE = ATTACHMENTS.register("vision_state",
        () -> AttachmentType.builder(Cavesight.State::new).build());

    // Persist stable preference bits separately from the selected shape so precision is reversible.
    private static final Supplier<AttachmentType<Integer>> PREFERENCES = ATTACHMENTS.register("preferences",
        () -> AttachmentType.builder(() -> 0)
            //? if >=1.21.6 {
            /*.serialize(Codec.INT.fieldOf("bits"))
            *///?} else {
            .serialize(Codec.INT.fieldOf("bits").codec())
            //?}
            .copyOnDeath().build());
    private static final Supplier<AttachmentType<ShapeSetting.Input>> INPUT = ATTACHMENTS.register("shape_input",
        () -> AttachmentType.builder(ShapeSetting.Input::new).build());

    private LoaderHooks() {}

    static ShapeSetting.Input input(ServerPlayer player) {
        return player.getData(INPUT);
    }

    /** Keep brief feedback throttles local to each player and never serialize them. */
    public static boolean allowRepairWarning(net.minecraft.world.entity.player.Player player) {
        var input = player.getData(INPUT);
        int elapsed = player.tickCount - input.lastRepairWarning;
        if (elapsed >= 0 && elapsed < 20) { return false; }
        input.lastRepairWarning = player.tickCount;
        return true;
    }

    static int preferences(ServerPlayer player) {
        return player.hasData(PREFERENCES) ? player.getData(PREFERENCES) : 0;
    }

    static void preference(ServerPlayer player, int flag, boolean enabled) {
        int bits = preferences(player);
        player.setData(PREFERENCES, enabled ? bits | flag : bits & ~flag);
    }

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

    static Cavesight.State visionState(ServerPlayer player) {
        return player.getData(VISION_STATE);
    }

    static boolean hasVision(ServerPlayer player) {
        return player.hasData(VISION);
    }

    static void saveVision(ServerPlayer player, @Nullable MobEffectInstance effect) {
        player.setData(VISION, effect == null ? new MobEffectInstance(MobEffects.NIGHT_VISION, 0) : effect);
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
