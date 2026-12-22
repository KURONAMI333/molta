package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntSplitCodecTest {

    @Test
    void roundtripAcrossFullTankRange() {
        for (int v = 0; v <= 1_152_000; v += 977) {
            assertEquals(v, IntSplitCodec.join(IntSplitCodec.hi(v), IntSplitCodec.lo(v)), "value " + v);
        }
        assertEquals(0, IntSplitCodec.join(IntSplitCodec.hi(0), IntSplitCodec.lo(0)));
        assertEquals(1_152_000,
                IntSplitCodec.join(IntSplitCodec.hi(1_152_000), IntSplitCodec.lo(1_152_000)));
        assertEquals(Integer.MAX_VALUE,
                IntSplitCodec.join(IntSplitCodec.hi(Integer.MAX_VALUE), IntSplitCodec.lo(Integer.MAX_VALUE)));
    }

    @Test
    void halvesSurviveSignedShortTruncation() {
        int[] values = {0, 1, 32_767, 32_768, 65_535, 65_536, 1_152_000, 8000, 64_000};
        for (int v : values) {
            int hiWire = (short) IntSplitCodec.hi(v);
            int loWire = (short) IntSplitCodec.lo(v);
            assertEquals(v, IntSplitCodec.join(hiWire, loWire), "value " + v);
        }
    }
}
