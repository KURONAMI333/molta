package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoltenTroughLogicTest {
    private static final String LAVA = "minecraft:lava";
    private static final String COPPER = "molta:molten_copper";
    private static final String IRON = "molta:molten_iron";

    private static MoltenTroughLogic.TankState tank(String fluid, int amount, int capacity) {
        return new MoltenTroughLogic.TankState(fluid, amount, capacity, true);
    }

    @Test
    void constantsMatchDesign() {
        assertEquals(1152, MoltenTroughLogic.TROUGH_CAPACITY_MB);
        assertEquals(72, MoltenTroughLogic.TRANSFER_PER_STEP_MB);
        assertEquals(24, MoltenTroughLogic.FLOW_HOLD_TICKS);
        assertEquals(40, MoltenTroughLogic.LIT_HYSTERESIS_TICKS);
        assertEquals(288, MoltenTroughLogic.SPOUT_CAPACITY_MB);
        assertEquals(144, MoltenTroughLogic.SPOUT_BATCH_THRESHOLD_MB);
        assertEquals(10, MoltenTroughLogic.SPOUT_STALE_TICKS);
        assertEquals(12, MoltenTroughLogic.SPOUT_POUR_RATE_MB_PER_TICK);
        assertEquals(5, MoltenTroughLogic.SPOUT_MAX_DROP_BLOCKS);
        assertEquals(1000, MoltenTroughLogic.MIN_HOT_TEMPERATURE);
    }

    @Test
    void equalizeConservesTotalAndClampsRate() {
        var source = tank(LAVA, 576, 576);
        var dest = MoltenTroughLogic.TankState.empty(576);
        var result = MoltenTroughLogic.stepEqualize(source, dest);
        assertEquals(72, result.moved());
        assertEquals(576, result.source().amount() + result.destination().amount());
        assertEquals(LAVA, result.destination().fluidId());

        // Half the difference governs small transfers.
        var small = MoltenTroughLogic.stepEqualize(tank(LAVA, 100, 576), tank(LAVA, 0, 576));
        assertEquals(50, small.moved());
        assertEquals(100, small.source().amount() + small.destination().amount());

        // Never moves uphill and never overflows the destination.
        assertEquals(0, MoltenTroughLogic.equalizeAmount(tank(LAVA, 10, 576), tank(LAVA, 500, 576)));
        assertEquals(19, MoltenTroughLogic.equalizeAmount(tank(LAVA, 576, 576), tank(LAVA, 538, 576)));
    }

    @Test
    void equalizeRepeatedlyConvergesConservingTotal() {
        var a = tank(COPPER, 400, 576);
        var b = tank(COPPER, 16, 576);
        int total = a.amount() + b.amount();
        for (int i = 0; i < 40; i++) {
            var r1 = MoltenTroughLogic.stepEqualize(a, b);
            a = r1.source();
            b = r1.destination();
            var r2 = MoltenTroughLogic.stepEqualize(b, a);
            b = r2.source();
            a = r2.destination();
            assertEquals(total, a.amount() + b.amount());
        }
        assertTrue(Math.abs(a.amount() - b.amount()) <= 1, "tanks did not converge: " + a.amount() + "/" + b.amount());
    }

    @Test
    void spoutStepMovesFullRateAndConserves() {
        var result = MoltenTroughLogic.stepToSpout(tank(LAVA, 30, 576),
                MoltenTroughLogic.TankState.empty(288));
        assertEquals(30, result.moved());
        assertEquals(0, result.source().amount());
        assertEquals("", result.source().fluidId());
        assertEquals(LAVA, result.destination().fluidId());

        var capped = MoltenTroughLogic.stepToSpout(tank(LAVA, 576, 576), tank(LAVA, 260, 288));
        assertEquals(28, capped.moved());
        assertEquals(836, capped.source().amount() + capped.destination().amount());
    }

    @Test
    void differentHotFluidsNeverMix() {
        var copper = tank(COPPER, 200, 576);
        var iron = tank(IRON, 100, 576);
        assertFalse(MoltenTroughLogic.canMix(copper, iron));
        assertEquals(0, MoltenTroughLogic.stepEqualize(copper, iron).moved());
        assertEquals(0, MoltenTroughLogic.stepToSpout(copper, iron).moved());
        assertTrue(MoltenTroughLogic.canMix(copper, MoltenTroughLogic.TankState.empty(576)));
        assertTrue(MoltenTroughLogic.canMix(copper, tank(COPPER, 5, 576)));
    }

    @Test
    void unloadedBoundaryStopsTransfer() {
        var loaded = tank(LAVA, 400, 576);
        var unloadedDest = new MoltenTroughLogic.TankState("", 0, 576, false);
        var unloadedSource = new MoltenTroughLogic.TankState(LAVA, 400, 576, false);
        assertEquals(0, MoltenTroughLogic.stepEqualize(loaded, unloadedDest).moved());
        assertEquals(0, MoltenTroughLogic.stepEqualize(unloadedSource, loaded).moved());
        assertEquals(0, MoltenTroughLogic.stepToSpout(loaded, unloadedDest).moved());
        assertEquals(0, MoltenTroughLogic.stepToSpout(unloadedSource, loaded).moved());
    }

    @Test
    void flowHoldCountsDownFrom24() {
        assertEquals(24, MoltenTroughLogic.tickFlowHold(-1, true));
        assertEquals(24, MoltenTroughLogic.tickFlowHold(3, true));
        assertEquals(23, MoltenTroughLogic.tickFlowHold(24, false));
        assertEquals(0, MoltenTroughLogic.tickFlowHold(1, false));
        assertEquals(-1, MoltenTroughLogic.tickFlowHold(0, false));
        assertEquals(-1, MoltenTroughLogic.tickFlowHold(-1, false));
        assertTrue(MoltenTroughLogic.isFlowHoldActive(24));
        assertFalse(MoltenTroughLogic.isFlowHoldActive(0));
        assertFalse(MoltenTroughLogic.isFlowHoldActive(-1));
    }

    @Test
    void litHysteresisHolds40Ticks() {
        assertTrue(MoltenTroughLogic.updateLit(false, true, 999));
        assertFalse(MoltenTroughLogic.updateLit(false, false, 0));
        assertTrue(MoltenTroughLogic.updateLit(true, false, 0));
        assertTrue(MoltenTroughLogic.updateLit(true, false, 39));
        assertFalse(MoltenTroughLogic.updateLit(true, false, 40));
        assertFalse(MoltenTroughLogic.updateLit(true, false, 400));

        assertEquals(0, MoltenTroughLogic.nextTicksSinceHot(true, 123));
        assertEquals(1, MoltenTroughLogic.nextTicksSinceHot(false, 0));
        assertEquals(41, MoltenTroughLogic.nextTicksSinceHot(false, 40));
    }

    @Test
    void redstoneGateOpensOnSelfOrSharedTroughSignal() {
        assertFalse(MoltenTroughLogic.isRedstoneGateOpen(false, false));
        assertTrue(MoltenTroughLogic.isRedstoneGateOpen(true, false));
        assertTrue(MoltenTroughLogic.isRedstoneGateOpen(false, true));
        assertTrue(MoltenTroughLogic.isRedstoneGateOpen(true, true));
    }

    @Test
    void spoutBatchStartsAtThresholdOrStaleResidual() {
        assertTrue(MoltenTroughLogic.shouldStartSpoutBatch(144, 0));
        assertTrue(MoltenTroughLogic.shouldStartSpoutBatch(288, 0));
        assertFalse(MoltenTroughLogic.shouldStartSpoutBatch(143, 0));
        assertFalse(MoltenTroughLogic.shouldStartSpoutBatch(143, 9));
        assertTrue(MoltenTroughLogic.shouldStartSpoutBatch(143, 10));
        assertTrue(MoltenTroughLogic.shouldStartSpoutBatch(1, 10));
        assertFalse(MoltenTroughLogic.shouldStartSpoutBatch(0, 999));
    }
}
