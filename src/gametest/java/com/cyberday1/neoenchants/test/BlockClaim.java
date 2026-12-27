package com.cyberday1.neoenchants.test;

import com.cyberday1.neoenchants.test.neoforge.NeoEnchantsTestMod;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Stand-in for a claim mod, scoped to one position for the duration of a break. */
final class BlockClaim implements AutoCloseable {
    private final Consumer<?> veto;
    private boolean vetoed;

    BlockClaim(GameTestHelper h, BlockPos relative) {
        veto = register(NeoEnchantsTestMod.breakEvent(), h, h.absolutePos(relative));
    }

    boolean vetoed() { return vetoed; }

    private <E extends BlockEvent> Consumer<E> register(Class<E> type, GameTestHelper h, BlockPos pos) {
        Consumer<E> listener = e -> {
            if (e.getLevel() == h.getLevel() && e.getPos().equals(pos)) {
                ((ICancellableEvent) e).setCanceled(true);
                vetoed = true;
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, listener);
        return listener;
    }

    @Override
    public void close() {
        NeoForge.EVENT_BUS.unregister(veto);
    }
}
