package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValveOpeningLogicTest {

    @Test
    void constantsMatchDesign() {
        assertEquals(0, ValveOpeningLogic.MIN_STAGE);
        assertEquals(4, ValveOpeningLogic.MAX_STAGE);
    }

    @Test
    void effectiveStageClampsAndZeroesWhenClosed() {
        assertEquals(0, ValveOpeningLogic.effectiveStage(true, 0));
        assertEquals(1, ValveOpeningLogic.effectiveStage(true, 1));
        assertEquals(2, ValveOpeningLogic.effectiveStage(true, 2));
        assertEquals(3, ValveOpeningLogic.effectiveStage(true, 3));
        assertEquals(4, ValveOpeningLogic.effectiveStage(true, 4));
        assertEquals(4, ValveOpeningLogic.effectiveStage(true, 99));
        assertEquals(0, ValveOpeningLogic.effectiveStage(true, -5));
        assertEquals(0, ValveOpeningLogic.effectiveStage(false, 4));
        assertEquals(0, ValveOpeningLogic.effectiveStage(false, 2));
    }

    @Test
    void openingPercentMapsStagesToQuarterSteps() {
        assertEquals(0, ValveOpeningLogic.openingPercent(0));
        assertEquals(25, ValveOpeningLogic.openingPercent(1));
        assertEquals(50, ValveOpeningLogic.openingPercent(2));
        assertEquals(75, ValveOpeningLogic.openingPercent(3));
        assertEquals(100, ValveOpeningLogic.openingPercent(4));
    }

    @Test
    void nextStageCyclesFourToZeroToOne() {
        assertEquals(1, ValveOpeningLogic.nextStage(0));
        assertEquals(2, ValveOpeningLogic.nextStage(1));
        assertEquals(3, ValveOpeningLogic.nextStage(2));
        assertEquals(4, ValveOpeningLogic.nextStage(3));
        assertEquals(0, ValveOpeningLogic.nextStage(4));
        assertEquals(1, ValveOpeningLogic.nextStage(-1));
        assertEquals(0, ValveOpeningLogic.nextStage(5));
    }

    @Test
    void onlyFullyOpenBidirectionalValveIsPoolMember() {
        assertTrue(ValveOpeningLogic.isPoolMember(true, 4, false));
        assertFalse(ValveOpeningLogic.isPoolMember(true, 4, true));
        assertFalse(ValveOpeningLogic.isPoolMember(true, 3, false));
        assertFalse(ValveOpeningLogic.isPoolMember(true, 0, false));
        assertFalse(ValveOpeningLogic.isPoolMember(false, 4, false));
        assertFalse(ValveOpeningLogic.isPoolMember(false, 4, true));
    }

    @Test
    void rateCapScalesByStage() {
        assertEquals(0, ValveOpeningLogic.rateCapMbPerTick(0, 200));
        assertEquals(0, ValveOpeningLogic.rateCapMbPerTick(-3, 200));
        assertEquals(50, ValveOpeningLogic.rateCapMbPerTick(1, 200));
        assertEquals(100, ValveOpeningLogic.rateCapMbPerTick(2, 200));
        assertEquals(150, ValveOpeningLogic.rateCapMbPerTick(3, 200));
        assertEquals(200, ValveOpeningLogic.rateCapMbPerTick(4, 200));
        assertEquals(0, ValveOpeningLogic.rateCapMbPerTick(4, 0));
        assertEquals(0, ValveOpeningLogic.rateCapMbPerTick(4, -50));
    }

    @Test
    void oneWaySideRules() {
        int facing = 2;
        int opposite = 3;
        for (int side = 0; side < 6; side++) {
            assertTrue(ValveOpeningLogic.canFillFrom(side, facing, opposite, false));
            assertTrue(ValveOpeningLogic.canDrainFrom(side, facing, false));
        }
        assertTrue(ValveOpeningLogic.canFillFrom(opposite, facing, opposite, true));
        assertFalse(ValveOpeningLogic.canFillFrom(facing, facing, opposite, true));
        assertFalse(ValveOpeningLogic.canFillFrom(0, facing, opposite, true));
        assertFalse(ValveOpeningLogic.canFillFrom(-1, facing, opposite, true));

        assertTrue(ValveOpeningLogic.canDrainFrom(facing, facing, true));
        assertFalse(ValveOpeningLogic.canDrainFrom(opposite, facing, true));
        assertFalse(ValveOpeningLogic.canDrainFrom(0, facing, true));
        assertFalse(ValveOpeningLogic.canDrainFrom(-1, facing, true));
    }

    @Test
    void steamTransferCapsAtStageRate() {
        // Equal 1000 mB segments, 1 BAR pressure difference: equilibrium is 84 mB,
        // but stage 1 with 200 mB/t max is capped at 50 mB.
        int move = ValveOpeningLogic.computeSteamTransferMb(
                2000, 1000, 2000, 0, 1000, 1000, 1, false, 200);
        assertEquals(50, move);
    }

    @Test
    void steamTransferMovesBothDirectionsAndBlocksReverseWhenOneWay() {
        int forward = ValveOpeningLogic.computeSteamTransferMb(
                2000, 1000, 5000, 0, 1000, 1000, 4, true, 200);
        assertEquals(200, forward);

        int reverse = ValveOpeningLogic.computeSteamTransferMb(
                0, 1000, 1000, 2000, 1000, 5000, 4, false, 200);
        assertEquals(-200, reverse);

        assertEquals(0, ValveOpeningLogic.computeSteamTransferMb(
                0, 1000, 1000, 2000, 1000, 5000, 4, true, 200));
    }

    @Test
    void steamTransferUsesPressureEquilibriumNotOvershoot() {
        // 100 mbar difference across two 1000 mB rated pipes: 100/12 = 8.33 -> ceil 9 mB.
        int move = ValveOpeningLogic.computeSteamTransferMb(
                1000, 1000, 6100, 1000, 1000, 6000, 4, false, 200);
        assertEquals(9, move);
        assertEquals(0, ValveOpeningLogic.computeSteamTransferMb(
                1000, 1000, 6000, 1000, 1000, 6000, 4, false, 200));
    }

    @Test
    void steamTransferMinimumOneMbForAnyPressureDifference() {
        int move = ValveOpeningLogic.computeSteamTransferMb(
                1000, 1000, 6001, 1000, 1000, 6000, 4, false, 200);
        assertEquals(1, move);
    }

    @Test
    void steamTransferNeverExceedsSourceOrDestinationHeadroom() {
        assertEquals(5, ValveOpeningLogic.computeSteamTransferMb(
                5, 1000, 6000, 0, 1000, 0, 4, false, 200));
        assertEquals(0, ValveOpeningLogic.computeSteamTransferMb(
                0, 1000, 6000, 0, 1000, 0, 4, false, 200));
        assertEquals(0, ValveOpeningLogic.computeSteamTransferMb(
                2000, 1000, 9000, 1500, 1000, 1000, 4, false, 200));
        assertEquals(10, ValveOpeningLogic.computeSteamTransferMb(
                2000, 1000, 9000, 1490, 1000, 1000, 4, false, 200));
        // Reverse direction is bounded by the upstream compression headroom too.
        assertEquals(0, ValveOpeningLogic.computeSteamTransferMb(
                1500, 1000, 1000, 2000, 1000, 9000, 4, false, 200));
        assertEquals(-10, ValveOpeningLogic.computeSteamTransferMb(
                1490, 1000, 1000, 2000, 1000, 9000, 4, false, 200));
    }

    @Test
    void steamTransferHandlesClosedStageAndMissingVolumes() {
        assertEquals(0, ValveOpeningLogic.computeSteamTransferMb(
                1000, 1000, 6000, 0, 1000, 0, 0, false, 200));
        assertEquals(0, ValveOpeningLogic.computeSteamTransferMb(
                -100, 1000, 6000, 0, 1000, 0, 4, false, 200));
        assertEquals(200, ValveOpeningLogic.computeSteamTransferMb(
                1000, 0, 6000, 0, 0, 0, 4, false, 200));
        assertEquals(-200, ValveOpeningLogic.computeSteamTransferMb(
                0, 0, 0, 1000, 0, 6000, 4, false, 200));
    }

    @Test
    void liquidTransferEqualizesFillRatio() {
        // 100% upstream vs 0% downstream, equal 1000 mB tanks: equilibrium 500 mB.
        assertEquals(50, ValveOpeningLogic.computeLiquidTransferMb(
                1000, 1000, 0, 1000, 1, false, 200));
        assertEquals(200, ValveOpeningLogic.computeLiquidTransferMb(
                1000, 1000, 0, 1000, 4, false, 200));
        // 60% vs 40%: exact equilibrium is 100 mB.
        assertEquals(100, ValveOpeningLogic.computeLiquidTransferMb(
                600, 1000, 400, 1000, 4, false, 200));
        // 51% vs 49%: 10 mB reaches equality without overshoot.
        assertEquals(10, ValveOpeningLogic.computeLiquidTransferMb(
                510, 1000, 490, 1000, 4, false, 200));
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                500, 1000, 500, 1000, 4, false, 200));
        // Equal ratios with different tank sizes: no flow.
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                500, 1000, 250, 500, 4, false, 200));
    }

    @Test
    void liquidTransferRespectsDirectionAndOneWay() {
        assertEquals(-200, ValveOpeningLogic.computeLiquidTransferMb(
                0, 1000, 500, 1000, 4, false, 200));
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                0, 1000, 500, 1000, 4, true, 200));
        assertEquals(200, ValveOpeningLogic.computeLiquidTransferMb(
                500, 1000, 0, 1000, 4, true, 200));
    }

    @Test
    void liquidTransferBoundsSourceRoomAndInvalidInputs() {
        assertEquals(3, ValveOpeningLogic.computeLiquidTransferMb(
                5, 1000, 0, 1000, 4, false, 200));
        assertEquals(1, ValveOpeningLogic.computeLiquidTransferMb(
                2000, 2000, 999, 1000, 4, false, 200));
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                1000, 1000, 1000, 1000, 4, false, 200));
        assertEquals(50, ValveOpeningLogic.computeLiquidTransferMb(
                1500, 2000, -10, 1000, 1, false, 200));
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                1000, 1000, 0, 1000, 0, false, 200));
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                1000, 0, 0, 1000, 4, false, 200));
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                1000, 1000, 0, -5, 4, false, 200));
        assertEquals(0, ValveOpeningLogic.computeLiquidTransferMb(
                1000, 1000, 0, 1000, 4, false, 0));
    }
}
