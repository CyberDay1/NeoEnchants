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
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) { return null; }
        double step = Math.abs(dy) >= Math.abs(dx) ? dy : -dx;
        return step == 0 ? null : new Scroll(step < 0);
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

    /** A sequence number pairs rapid wheel steps with replies, including rejected steps. */
    public record Change(int sequence, boolean forward) implements CustomPacketPayload {
        public static final Type<Change> TYPE = new Type<>(RegistryIds.modId("shape_change"));
        public static final StreamCodec<ByteBuf, Change> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Change::sequence, ByteBufCodecs.BOOL, Change::forward, Change::new);

        @Override
        public Type<Change> type() {
            return TYPE;
        }
    }

    /** Sequence zero is a server update, never an acknowledgement of a wheel step. */
    public record State(int sequence, StoneShape shape, boolean precision) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(RegistryIds.modId("shape_state"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, State::sequence,
            ByteBufCodecs.VAR_INT.map(StoneShape::fromWire, shape -> shape.wireId), State::shape,
            ByteBufCodecs.BOOL, State::precision, State::new);

        @Override
        public Type<State> type() {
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
