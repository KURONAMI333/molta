package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GogglesTargetContinuityLogicTest {
    private static final GogglesTargetContinuityLogic.Pos CONTROLLER =
            GogglesTargetContinuityLogic.of(10, 64, 10);
    private static final GogglesTargetContinuityLogic.Pos PART_A =
            GogglesTargetContinuityLogic.of(11, 64, 10);
    private static final GogglesTargetContinuityLogic.Pos PART_B =
            GogglesTargetContinuityLogic.of(12, 64, 10);
    private static final GogglesTargetContinuityLogic.Pos OTHER =
            GogglesTargetContinuityLogic.of(40, 64, 40);

    @Test
    void sameRawBlockAlwaysContinues() {
        assertTrue(GogglesTargetContinuityLogic.shouldContinue(PART_A, PART_A, PART_A, PART_A, null));
    }

    @Test
    void movingInsideOneMultiblockContinues() {
        // Aimed at part B, still holding the snapshot requested for part A.
        assertTrue(GogglesTargetContinuityLogic.shouldContinue(
                PART_B, PART_A, CONTROLLER, CONTROLLER, CONTROLLER));
    }

    @Test
    void canonicalRawMatchesResolvedControllerContinues() {
        assertTrue(GogglesTargetContinuityLogic.shouldContinue(
                PART_B, PART_A, CONTROLLER, PART_A, CONTROLLER));
    }

    @Test
    void leavingTheMultiblockStops() {
        assertFalse(GogglesTargetContinuityLogic.shouldContinue(
                OTHER, PART_A, OTHER, CONTROLLER, CONTROLLER));
    }

    @Test
    void requestFiresImmediatelyWhenCanonicalTargetChanges() {
        assertTrue(GogglesTargetContinuityLogic.shouldRequestNow(null, CONTROLLER));
        assertFalse(GogglesTargetContinuityLogic.shouldRequestNow(CONTROLLER, CONTROLLER));
        assertTrue(GogglesTargetContinuityLogic.shouldRequestNow(CONTROLLER, OTHER));
    }
}
