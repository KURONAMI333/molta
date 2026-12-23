package com.kuronami.molta.logic;

/**
 * Pure rules for the copper valve opening stages (0..4) and its one-way
 * check mode. No Minecraft references.
 *
 * <p>Stage 0 is fully closed, 1..3 are 25/50/75% throttled and 4 is fully
 * open. A valve is a pool member only when fully open and bidirectional;
 * otherwise it acts as a pool boundary that transfers between its two
 * segments at a stage-capped rate.</p>
 */
public final class ValveOpeningLogic {

    public static final int MIN_STAGE = 0;
    public static final int MAX_STAGE = 4;

    /** Reference base pressure of a normal steam pool: 6.0 BAR at rated volume. */
    private static final long STEAM_BASE_MBAR = 6_000L;

    private ValveOpeningLogic() {
    }

    public static int effectiveStage(boolean open, int stage) {
        return open ? clampStage(stage) : MIN_STAGE;
    }

    public static int openingPercent(int effectiveStage) {
        return effectiveStage * 25;
    }

    public static int nextStage(int currentStage) {
        return (clampStage(currentStage) + 1) % (MAX_STAGE + 1);
    }

    public static boolean isPoolMember(boolean open, int stage, boolean oneWay) {
        return open && stage == MAX_STAGE && !oneWay;
    }

    public static int rateCapMbPerTick(int effectiveStage, int maxFlowMbPerTick) {
        if (effectiveStage <= 0) {
            return 0;
        }
        int maxFlow = Math.max(0, maxFlowMbPerTick);
        return (int) (((long) maxFlow * effectiveStage) / 4L);
    }

    /** One-way valves only accept fluid from the upstream (opposite facing) side; no-face is rejected. */
    public static boolean canFillFrom(int sideOrdinal, int facingOrdinal, int oppositeFacingOrdinal,
            boolean oneWay) {
        return !oneWay || (sideOrdinal >= 0 && sideOrdinal == oppositeFacingOrdinal);
    }

    /** One-way valves only drain toward the downstream (facing) side; no-face is rejected. */
    public static boolean canDrainFrom(int sideOrdinal, int facingOrdinal, boolean oneWay) {
        return !oneWay || (sideOrdinal >= 0 && sideOrdinal == facingOrdinal);
    }

    /**
     * Signed steam transfer between an upstream segment and a downstream
     * segment for one throttled valve tick. Positive moves upstream to
     * downstream, negative moves downstream to upstream. One-way valves
     * never return a negative amount. The magnitude is capped by the stage
     * rate, the source/destination amounts, the destination compression
     * headroom (1.5x rated volume) and the pressure-difference equilibrium
     * transfer.
     */
    public static int computeSteamTransferMb(int upAmount, int upRated, int upMbar,
            int downAmount, int downRated, int downMbar, int effectiveStage,
            boolean oneWay, int maxFlowMbPerTick) {
        int rateCap = rateCapMbPerTick(effectiveStage, maxFlowMbPerTick);
        if (rateCap <= 0) {
            return 0;
        }
        int up = Math.max(0, upAmount);
        int down = Math.max(0, downAmount);
        if (upMbar == downMbar) {
            return 0;
        }
        boolean forward = upMbar > downMbar;
        if (!forward && oneWay) {
            return 0;
        }
        int sourceAmount = forward ? up : down;
        int destAmount = forward ? down : up;
        if (sourceAmount <= 0) {
            return 0;
        }
        int sourceRated = Math.max(0, forward ? upRated : downRated);
        int destRated = Math.max(0, forward ? downRated : upRated);
        int deltaMbar = Math.abs(upMbar - downMbar);

        long equilibrium;
        if (sourceRated <= 0 || destRated <= 0) {
            equilibrium = rateCap;
        } else {
            long numerator = (long) deltaMbar * sourceRated * destRated;
            long denominator = STEAM_BASE_MBAR * ((long) sourceRated + destRated);
            equilibrium = Math.max(1L, (numerator + denominator - 1L) / denominator);
        }
        long destRoom = destRated <= 0
                ? Integer.MAX_VALUE
                : Math.max(0L, (long) destRated + destRated / 2L - destAmount);
        long move = Math.min((long) rateCap,
                Math.min(equilibrium, Math.min(sourceAmount, destRoom)));
        if (move <= 0L) {
            return 0;
        }
        return forward ? (int) move : -(int) move;
    }

    /**
     * Signed liquid transfer between an upstream and downstream tank for one
     * throttled valve tick. Positive moves upstream to downstream, negative
     * moves downstream to upstream, based on fill-ratio difference. One-way
     * valves never return a negative amount. The magnitude is capped by the
     * stage rate, the source amount, the destination free capacity and the
     * exact level-equilibrium transfer.
     */
    public static int computeLiquidTransferMb(int upAmount, int upCap, int downAmount, int downCap,
            int effectiveStage, boolean oneWay, int maxFlowMbPerTick) {
        int rateCap = rateCapMbPerTick(effectiveStage, maxFlowMbPerTick);
        if (rateCap <= 0 || upCap <= 0 || downCap <= 0) {
            return 0;
        }
        int up = Math.max(0, Math.min(upCap, upAmount));
        int down = Math.max(0, Math.min(downCap, downAmount));
        long upScaled = (long) up * downCap;
        long downScaled = (long) down * upCap;
        if (upScaled == downScaled) {
            return 0;
        }
        boolean forward = upScaled > downScaled;
        if (!forward && oneWay) {
            return 0;
        }
        long denominator = (long) upCap + downCap;
        long equilibrium = (Math.abs(upScaled - downScaled) + denominator - 1L) / denominator;
        equilibrium = Math.max(1L, equilibrium);
        int sourceAmount = forward ? up : down;
        int destRoom = forward ? downCap - down : upCap - up;
        long move = Math.min((long) rateCap,
                Math.min(equilibrium, Math.min(sourceAmount, (long) destRoom)));
        if (move <= 0L) {
            return 0;
        }
        return forward ? (int) move : -(int) move;
    }

    private static int clampStage(int stage) {
        return Math.max(MIN_STAGE, Math.min(MAX_STAGE, stage));
    }
}
