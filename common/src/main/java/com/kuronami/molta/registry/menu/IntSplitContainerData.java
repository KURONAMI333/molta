package com.kuronami.molta.registry.menu;

import com.kuronami.molta.logic.IntSplitCodec;
import net.minecraft.world.inventory.ContainerData;

/**
 * ContainerData view over logical int values: each value occupies two slots
 * (high half, low half) so amounts above 32,767 survive the synced-data short.
 * Slot count and logical values must match on both sides.
 */
public final class IntSplitContainerData implements ContainerData {
    private final int[] values;

    public IntSplitContainerData(int logicalValues) {
        this.values = new int[logicalValues];
    }

    @Override
    public int get(int index) {
        int logical = index / 2;
        int value = logical < values.length ? values[logical] : 0;
        return index % 2 == 0 ? IntSplitCodec.hi(value) : IntSplitCodec.lo(value);
    }

    @Override
    public void set(int index, int value) {
        int logical = index / 2;
        if (logical >= values.length) {
            return;
        }
        if (index % 2 == 0) {
            values[logical] = IntSplitCodec.join(value, IntSplitCodec.lo(values[logical]));
        } else {
            values[logical] = IntSplitCodec.join(IntSplitCodec.hi(values[logical]), value);
        }
    }

    @Override
    public int getCount() {
        return values.length * 2;
    }

    /** Logical value {@code index} (0-based). */
    public int value(int index) {
        return values[index];
    }

    /** Writes a logical value (server side). */
    public void setValue(int index, int value) {
        values[index] = value;
    }
}
