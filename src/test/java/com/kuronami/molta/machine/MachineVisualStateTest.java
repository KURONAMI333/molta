package com.kuronami.molta.machine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Boundaries, clamping and monotonicity of {@link MachineVisualState#effectiveVisualStage}
 * and the speed table from {@link MachineVisualState#speedForStage}.
 */
class MachineVisualStateTest {

    private static int stage(double bar, boolean overpressure, int bellows, boolean superheated) {
        return MachineVisualState.effectiveVisualStage(bar, overpressure, bellows, superheated);
    }

    @Test
    void baseBandsWithoutBonuses() {
        assertEquals(0, stage(0.0, false, 0, false));
        assertEquals(0, stage(1.99, false, 0, false));
        assertEquals(1, stage(2.0, false, 0, false));
        assertEquals(1, stage(4.99, false, 0, false));
        assertEquals(2, stage(5.0, false, 0, false));
        assertEquals(2, stage(7.99, false, 0, false));
        assertEquals(3, stage(8.0, false, 0, false));
        assertEquals(3, stage(20.0, false, 0, false));
    }

    @Test
    void bellowsBonusNeedsWorkingPressure() {
        assertEquals(0, stage(1.99, false, 2, false), "two bellows below 2.0 BAR");
        assertEquals(2, stage(2.0, false, 2, false), "two bellows at 2.0 BAR");
        assertEquals(2, stage(5.0, false, 1, false), "one bellows gives no bonus");
        assertEquals(3, stage(5.0, false, 2, false), "two bellows at 5.0 BAR");
        assertEquals(3, stage(5.0, false, 5, false), "more bellows still give one bonus");
    }

    @Test
    void overpressureBonusAppliesAtAnyPressure() {
        assertEquals(1, stage(0.0, true, 0, false));
        assertEquals(4, stage(8.0, true, 0, false));
    }

    @Test
    void superheatedBonusNeedsFiveBar() {
        assertEquals(1, stage(4.99, false, 0, true), "superheated below 5.0 BAR");
        assertEquals(3, stage(5.0, false, 0, true), "superheated at 5.0 BAR");
        assertEquals(4, stage(8.0, false, 0, true), "superheated at 8.0 BAR");
    }

    @Test
    void combinedBonusesClampToFour() {
        assertEquals(4, stage(12.0, true, 2, true));
        assertEquals(4, stage(100.0, true, 9, true));
        assertEquals(4, stage(8.0, true, 2, true));
    }

    @Test
    void degeneratePressuresStayInRange() {
        assertEquals(0, stage(-5.0, false, 0, false));
        assertEquals(0, stage(Double.NaN, false, 0, false));
        assertEquals(1, stage(Double.NaN, true, 0, false));
        assertEquals(0, stage(Double.POSITIVE_INFINITY, false, 0, false));
    }

    @Test
    void stageAlwaysWithinZeroToFour() {
        boolean[] flags = {false, true};
        for (double bar = -1.0; bar <= 16.0; bar += 0.25) {
            for (boolean overpressure : flags) {
                for (boolean superheated : flags) {
                    for (int bellows = -1; bellows <= 4; bellows++) {
                        int result = stage(bar, overpressure, bellows, superheated);
                        assertTrue(result >= 0 && result <= 4,
                                "stage out of range for bar=" + bar + " bellows=" + bellows
                                        + " overpressure=" + overpressure + " superheated=" + superheated
                                        + " -> " + result);
                    }
                }
            }
        }
    }

    @Test
    void stageIsMonotoneInEveryInput() {
        boolean[] flags = {false, true};
        // More pressure never lowers the stage.
        for (boolean overpressure : flags) {
            for (boolean superheated : flags) {
                for (int bellows = 0; bellows <= 3; bellows++) {
                    int previous = stage(0.0, overpressure, bellows, superheated);
                    for (double bar = 0.25; bar <= 14.0; bar += 0.25) {
                        int current = stage(bar, overpressure, bellows, superheated);
                        assertTrue(current >= previous,
                                "pressure decrease at bar=" + bar + " bellows=" + bellows
                                        + " overpressure=" + overpressure + " superheated=" + superheated);
                        previous = current;
                    }
                }
            }
        }
        // More bellows never lowers the stage.
        for (double bar = 0.0; bar <= 12.0; bar += 0.5) {
            for (boolean overpressure : flags) {
                for (boolean superheated : flags) {
                    int previous = stage(bar, overpressure, 0, superheated);
                    for (int bellows = 1; bellows <= 4; bellows++) {
                        int current = stage(bar, overpressure, bellows, superheated);
                        assertTrue(current >= previous,
                                "bellows decrease at bar=" + bar + " bellows=" + bellows);
                        previous = current;
                    }
                }
            }
        }
        // Each flag on never lowers the stage.
        for (double bar = 0.0; bar <= 12.0; bar += 0.5) {
            for (int bellows = 0; bellows <= 3; bellows++) {
                assertTrue(stage(bar, true, bellows, false) >= stage(bar, false, bellows, false),
                        "overpressure lowered stage at bar=" + bar);
                assertTrue(stage(bar, false, bellows, true) >= stage(bar, false, bellows, false),
                        "superheated lowered stage at bar=" + bar);
            }
        }
    }

    @Test
    void speedTableCoversZeroToFourAndClamps() {
        assertEquals(0.55, MachineVisualState.speedForStage(-1), 1.0E-9);
        assertEquals(0.55, MachineVisualState.speedForStage(0), 1.0E-9);
        assertEquals(0.72, MachineVisualState.speedForStage(1), 1.0E-9);
        assertEquals(0.90, MachineVisualState.speedForStage(2), 1.0E-9);
        assertEquals(1.05, MachineVisualState.speedForStage(3), 1.0E-9);
        assertEquals(1.20, MachineVisualState.speedForStage(4), 1.0E-9);
        assertEquals(1.20, MachineVisualState.speedForStage(5), 1.0E-9);
        assertEquals(1.20, MachineVisualState.speedForStage(100), 1.0E-9);
    }

    @Test
    void normalWorkStaysOnWorkClipAndSoundKeyframesStayQuiet() {
        assertEquals(MachineVisualState.Phase.WORK, MachineVisualState.select(true, true, 0));
        assertEquals(MachineVisualState.Phase.WORK, MachineVisualState.select(true, true, 1));
        assertEquals(MachineVisualState.Phase.OVERCLOCK, MachineVisualState.select(true, true, 2));
        assertEquals(0.38F, MachineVisualState.soundKeyframeVolume(MachineVisualState.Phase.DEPLOY, "molta:deploy_lock"), 1.0E-6F);
        assertEquals(0, MachineVisualState.soundKeyframeCooldownTicks(MachineVisualState.Phase.DEPLOY, "molta:deploy_lock"));
        assertTrue(MachineVisualState.soundKeyframeVolume(MachineVisualState.Phase.WORK, "molta:steam_puff") <= 0.15F);
        assertTrue(MachineVisualState.soundKeyframeCooldownTicks(MachineVisualState.Phase.WORK, "molta:steam_puff") >= 30);
        assertEquals(0.28F, MachineVisualState.soundKeyframeVolume(MachineVisualState.Phase.WORK, "molta:stamper_clang"), 1.0E-6F);
    }
}
