package com.kuronami.molta.logic;

/**
 * Splits a 32-bit value into two 16-bit halves so it survives the
 * {@code ClientboundContainerSetDataPacket} short truncation (values above
 * 32,767). Pure Java, no Minecraft types.
 */
public final class IntSplitCodec {

    private IntSplitCodec() {
    }

    /** High 16 bits of {@code value}. */
    public static int hi(int value) {
        return (value >>> 16) & 0xFFFF;
    }

    /** Low 16 bits of {@code value}. */
    public static int lo(int value) {
        return value & 0xFFFF;
    }

    /**
     * Recombines two halves. Each half is masked to 16 bits first, so a half
     * that travelled through a signed short (and may be negative) decodes
     * back to the original value.
     */
    public static int join(int hi, int lo) {
        return ((hi & 0xFFFF) << 16) | (lo & 0xFFFF);
    }
}
