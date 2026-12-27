package com.cyberday1.neoenchants.common.preview;

import com.cyberday1.neoenchants.adapter.RegistryIds;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

/** Optional packets: either side may lack them. */
public final class ShapePayloads {
    private ShapePayloads() {}

    /** macOS may translate Shift + vertical scroll into horizontal input. */
    static @Nullable Scroll scrollRequest(double dx, double dy) {
        double step = dy != 0 ? dy : -dx;
        return step == 0 || !Double.isFinite(step) ? null : new Scroll(step < 0);
    }

    /** Client to server: one scroll step. */
    public record Scroll(boolean forward) implements CustomPacketPayload {
        public static final Type<Scroll> TYPE = new Type<>(RegistryIds.modId("shape_scroll"));
        public static final StreamCodec<ByteBuf, Scroll> CODEC = ByteBufCodecs.BOOL.map(Scroll::new, Scroll::forward);

        @Override
        public Type<Scroll> type() {
            return TYPE;
        }
    }

    /** Optional queue transitions. Older clients still receive action bar feedback. */
    public record Busy(boolean active) implements CustomPacketPayload {
        public static final Type<Busy> TYPE = new Type<>(RegistryIds.modId("area_busy"));
        public static final StreamCodec<ByteBuf, Busy> CODEC = ByteBufCodecs.BOOL.map(Busy::new, Busy::active);

        @Override
        public Type<Busy> type() {
            return TYPE;
        }
    }

    /** Server to client: the current shape, for the preview. */
    public record Sync(StoneShape shape) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(RegistryIds.modId("shape_sync"));
        public static final StreamCodec<ByteBuf, Sync> CODEC =
            ByteBufCodecs.VAR_INT.map(i -> new Sync(StoneShape.fromWire(i)), s -> s.shape().wireId);

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }
}
