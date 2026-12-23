package com.kuronami.molta.logic;

/**
 * Pure rules for the open-end steam jet of a dead-end steam pipe. Direction
 * slots follow the vanilla {@code Direction} ordinal order:
 * 0=DOWN, 1=UP, 2=NORTH, 3=SOUTH, 4=WEST, 5=EAST, so the opposite of slot
 * {@code i} is {@code i ^ 1}.
 */
public final class OpenEndJetLogic {

    public static final int DIRECTION_COUNT = 6;
    public static final int MIN_JET_PRESSURE_MBAR = 500;

    public record JetSpec(boolean active, int intervalTicks, int particleCount, float speed,
            float soundVolume, float soundPitch) {
    }

    private OpenEndJetLogic() {
    }

    /**
     * Returns the ordinal (0..5) of the open vent face, or -1 when this pipe
     * is not a dead end or its open face is blocked / not adjacent to air.
     */
    public static int findOpenEndOrdinal(boolean[] connected6, boolean[] blocked6,
            boolean[] neighborAir6) {
        if (connected6 == null || blocked6 == null || neighborAir6 == null
                || connected6.length < DIRECTION_COUNT || blocked6.length < DIRECTION_COUNT
                || neighborAir6.length < DIRECTION_COUNT) {
            return -1;
        }
        int connectedOrdinal = -1;
        int connectedCount = 0;
        for (int i = 0; i < DIRECTION_COUNT; i++) {
            if (connected6[i]) {
                connectedOrdinal = i;
                connectedCount++;
            }
        }
        if (connectedCount != 1) {
            return -1;
        }
        int openOrdinal = connectedOrdinal ^ 1;
        if (!blocked6[openOrdinal] && neighborAir6[openOrdinal]) {
            return openOrdinal;
        }
        return -1;
    }

    public static JetSpec evaluate(int pressureMbar, boolean superheated, boolean compressibleSteam,
            int amountMb) {
        if (!compressibleSteam || amountMb <= 0 || pressureMbar < MIN_JET_PRESSURE_MBAR) {
            return new JetSpec(false, 0, 0, 0.0f, 0.0f, 0.0f);
        }
        if (pressureMbar < 3000) {
            return new JetSpec(true, 5, 1, 0.07f, 0.14f, 0.90f);
        }
        if (pressureMbar < 6000) {
            return new JetSpec(true, 3, 2, 0.14f, 0.25f, 1.08f);
        }
        int count = (superheated || pressureMbar >= 9000) ? 4 : 3;
        float speed = superheated ? 0.28f : 0.22f;
        float pitch = superheated ? 1.38f : 1.25f;
        return new JetSpec(true, 2, count, speed, 0.36f, pitch);
    }
}
