package com.cyberday1.neoenchants.common.preview;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** What Vein Mine digs in stone. Scroll order; the first is the default. */
public enum StoneShape {
    TUNNEL(0, "tunnel", "3x3 tunnel"),
    NARROW(1, "narrow", "Narrow tunnel"),
    STAIRS_UP(2, "stairs_up", "Stairs up"),
    STAIRS_DOWN(3, "stairs_down", "Stairs down"),
    /** Stone breaks one block at a time; ores still vein mine. */
    OFF(4, "off", "Off");

    public static final StoneShape DEFAULT = TUNNEL;
    private static final StoneShape[] ALL = values();

    /** Command name and saved value. */
    public final String id;
    /** Keep these protocol 1 values stable even if the scrolling order changes. */
    final int wireId;
    private final String label;

    StoneShape(int wireId, String id, String label) {
        this.wireId = wireId;
        this.id = id;
        this.label = label;
    }

    public StoneShape step(boolean forward) {
        return ALL[Math.floorMod(ordinal() + (forward ? 1 : -1), ALL.length)];
    }

    public static StoneShape byId(String id) {
        for (StoneShape s : ALL) {
            if (s.id.equals(id)) { return s; }
        }
        return DEFAULT;
    }

    static StoneShape fromWire(int id) {
        for (StoneShape shape : ALL) {
            if (shape.wireId == id) { return shape; }
        }
        return OFF; // A newer shape has no trustworthy preview on this client.
    }

    /** The fallbacks cover clients without the mod. */
    public MutableComponent message() {
        return Component.translatableWithFallback("neoenchants.shape", "Stone shape: %s",
            Component.translatableWithFallback("neoenchants.shape." + id, label));
    }
}
