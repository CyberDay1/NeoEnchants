package com.cyberday1.neoenchants.test;

import com.cyberday1.neoenchants.adapter.Mc;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Connection and player lifecycle for server-side scenarios. */
final class PlayerFixtures {
    private PlayerFixtures() {}

    static void hold(ServerPlayer p, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    static ServerPlayer fakePlayer(ServerLevel level) {
        return FakePlayerFactory.getMinecraft(level);
    }

    /**
     * A real survival player gets drops. GameTestHelper's creative mock skips them.
     * Use Login for scoped players and removePlayer for a player that outlives a single scope.
     */
    static ServerPlayer survivalPlayer(GameTestHelper h) {
        var profile = new GameProfile(UUID.randomUUID(), "neoenchants-test");
        return joinPlayer(h.getLevel(), profile, false);
    }

    static void travelTo(ServerPlayer p, ServerLevel level, BlockPos pos) {
        //? if >=1.21.2 {
        /*p.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
        *///?} else {
        p.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        //?}
        p.hasChangedDimension();
    }

    static ServerPlayer rejoinPlayer(GameTestHelper h, ServerPlayer old) {
        removePlayer(old);
        return joinPlayer(h.getLevel(), old.getGameProfile(), true);
    }

    private static ServerPlayer joinPlayer(ServerLevel level, GameProfile profile, boolean reload) {
        var list = level.getServer().getPlayerList();
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        //? if >=1.21.9 {
        /*// Vanilla loads the data in the configuration phase, before placeNewPlayer.
        if (reload) list.loadPlayerData(new net.minecraft.server.players.NameAndId(profile)).ifPresent(tag -> p.load(
            net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag)));
        *///?}
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        boolean joined = false;
        try {
            list.placeNewPlayer(connection, p, cookie);
            if (!reload) {
                p.setGameMode(GameType.SURVIVAL);
            }
            joined = true;
            return p;
        } finally {
            if (!joined) {
                logout(p, channel);
            }
        }
    }

    /** Capture one payload and optionally advertise additional negotiated channels. */
    static <T extends CustomPacketPayload> void withChannel(ServerPlayer player, Class<T> type, Consumer<T> receiver,
                                                            Runnable test, CustomPacketPayload.Type<?>... channels) {
        var original = player.connection;
        var cookie = CommonListenerCookie.createInitial(player.getGameProfile(), false);
        try {
            player.connection = new ServerGamePacketListenerImpl(Mc.serverLevel(player).getServer(), original.getConnection(), player, cookie) {
                @Override public boolean hasChannel(CustomPacketPayload.Type<?> channel) { return List.of(channels).contains(channel); }
                @Override public boolean hasChannel(CustomPacketPayload payload) { return type.isInstance(payload); }
                @Override public void send(CustomPacketPayload payload) { receiver.accept(type.cast(payload)); }
            };
            test.run();
        } finally {
            player.connection = original;
        }
    }

    /** Let the normal logout hooks finish before releasing the simulated connection. */
    static void removePlayer(ServerPlayer player) {
        var channel = (EmbeddedChannel) player.connection.getConnection().channel();
        logout(player, channel);
    }

    private static void logout(ServerPlayer player, EmbeddedChannel channel) {
        try {
            var list = Mc.serverLevel(player).getServer().getPlayerList();
            if (list.getPlayer(player.getUUID()) == player) {
                list.remove(player);
            }
        } finally {
            // A disconnect can close the channel with packets queued. A failed rejoin can revisit a drained one.
            if (channel.isOpen() || !channel.inboundMessages().isEmpty() || !channel.outboundMessages().isEmpty()) {
                channel.finishAndReleaseAll();
            }
        }
    }

    /** Each completed login owns its cleanup even if a later player fails to join. */
    static final class Login implements AutoCloseable {
        final ServerPlayer player;

        Login(GameTestHelper h) {
            player = survivalPlayer(h);
        }

        @Override
        public void close() {
            removePlayer(player);
        }
    }

    /** Runs {@code body} with a fresh survival player, always removes it, then succeeds. */
    static void withPlayer(GameTestHelper h, Consumer<ServerPlayer> body) {
        try (var login = new Login(h)) {
            body.accept(login.player);
        }
        h.succeed();
    }
}
