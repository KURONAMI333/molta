package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuggyModuleLogicTest {

    private static final double EPS = 1.0E-9;

    // -- steam jump ----------------------------------------------------------

    @Test
    void jumpConstants() {
        assertEquals(400, BuggyModuleLogic.JUMP_STEAM_COST_MB);
        assertEquals(60, BuggyModuleLogic.JUMP_COOLDOWN_TICKS);
        assertEquals(64_000, BuggyModuleLogic.TANK_MODULE_CAPACITY_MB);
    }

    @Test
    void jumpImpulseScalesSmoothlyToMaximum() {
        assertEquals(0.68D, BuggyModuleLogic.computeJumpVerticalVelocity(100), EPS);
        assertEquals(0.38D, BuggyModuleLogic.computeJumpForwardBoost(100), EPS);

        double previousV = -1.0;
        double previousF = -1.0;
        for (int power = 0; power <= 100; power += 10) {
            double v = BuggyModuleLogic.computeJumpVerticalVelocity(power);
            double f = BuggyModuleLogic.computeJumpForwardBoost(power);
            assertTrue(v <= 0.68D, "vertical impulse above the maximum at " + power);
            assertTrue(f <= 0.38D, "forward impulse above the maximum at " + power);
            assertTrue(v > previousV, "vertical impulse did not grow at " + power);
            assertTrue(f > previousF, "forward impulse did not grow at " + power);
            previousV = v;
            previousF = f;
        }
        // Out-of-range charges clamp.
        assertEquals(BuggyModuleLogic.computeJumpVerticalVelocity(100),
                BuggyModuleLogic.computeJumpVerticalVelocity(150), EPS);
        assertEquals(BuggyModuleLogic.computeJumpVerticalVelocity(0),
                BuggyModuleLogic.computeJumpVerticalVelocity(-20), EPS);
    }

    // -- cardinal snapping ---------------------------------------------------

    @Test
    void snapsYawInAllQuadrants() {
        assertEquals(0.0F, BuggyModuleLogic.snapYawToCardinal(0.0F), EPS);
        assertEquals(0.0F, BuggyModuleLogic.snapYawToCardinal(44.0F), EPS);
        assertEquals(90.0F, BuggyModuleLogic.snapYawToCardinal(46.0F), EPS);
        assertEquals(90.0F, BuggyModuleLogic.snapYawToCardinal(90.0F), EPS);
        assertEquals(90.0F, BuggyModuleLogic.snapYawToCardinal(134.0F), EPS);
        assertEquals(180.0F, BuggyModuleLogic.snapYawToCardinal(136.0F), EPS);
        assertEquals(180.0F, BuggyModuleLogic.snapYawToCardinal(180.0F), EPS);
        assertEquals(180.0F, BuggyModuleLogic.snapYawToCardinal(224.0F), EPS);
        assertEquals(270.0F, BuggyModuleLogic.snapYawToCardinal(226.0F), EPS);
        assertEquals(270.0F, BuggyModuleLogic.snapYawToCardinal(270.0F), EPS);
        assertEquals(270.0F, BuggyModuleLogic.snapYawToCardinal(314.0F), EPS);
        assertEquals(0.0F, BuggyModuleLogic.snapYawToCardinal(316.0F), EPS);
        // Wrapped and negative yaws normalize to the same answer.
        assertEquals(0.0F, BuggyModuleLogic.snapYawToCardinal(360.0F), EPS);
        assertEquals(270.0F, BuggyModuleLogic.snapYawToCardinal(-90.0F), EPS);
        assertEquals(90.0F, BuggyModuleLogic.snapYawToCardinal(-270.0F), EPS);
    }

    @Test
    void cardinalIndexMatchesMinecraftYawConvention() {
        assertEquals(0, BuggyModuleLogic.cardinalIndex(0.0F));    // south, +Z
        assertEquals(1, BuggyModuleLogic.cardinalIndex(90.0F));   // west, -X
        assertEquals(2, BuggyModuleLogic.cardinalIndex(180.0F));  // north, -Z
        assertEquals(3, BuggyModuleLogic.cardinalIndex(270.0F));  // east, +X
        assertEquals(0, BuggyModuleLogic.cardinalIndex(350.0F));
    }

    // -- drill geometry ------------------------------------------------------

    @Test
    void drillFaceIsThreeByThreeOneBlockAhead() {
        for (int index = 0; index < 4; index++) {
            int[][] offsets = BuggyModuleLogic.drillFaceOffsets(index);
            assertEquals(9, offsets.length);
            assertEquals(9, distinct(offsets).size(), "duplicate face offset at index " + index);
            int[] forward = switch (index) {
                case 0 -> new int[]{0, 0, 1};
                case 1 -> new int[]{-1, 0, 0};
                case 2 -> new int[]{0, 0, -1};
                default -> new int[]{1, 0, 0};
            };
            int[] heights = new int[3];
            for (int[] offset : offsets) {
                // Every offset lies on the face plane: one step ahead along the
                // forward axis and within -1..1 on the side axis.
                assertEquals(1, offset[0] * forward[0] + offset[2] * forward[2],
                        "offset is not one block ahead at index " + index);
                int side = forward[0] == 0 ? offset[0] : offset[2];
                assertTrue(side >= -1 && side <= 1, "offset leaves the 3-wide face at index " + index);
                assertTrue(offset[1] >= 0 && offset[1] <= 2);
                heights[offset[1]]++;
            }
            assertEquals(3, heights[0]);
            assertEquals(3, heights[1]);
            assertEquals(3, heights[2]);
        }
    }

    @Test
    void overheadCheckIsThreeWideRowAtY3() {
        for (int index = 0; index < 4; index++) {
            int[][] offsets = BuggyModuleLogic.overheadCheckOffsets(index);
            assertEquals(3, offsets.length);
            assertEquals(3, distinct(offsets).size());
            for (int[] offset : offsets) {
                assertEquals(3, offset[1], "overhead row must sit at y = 3");
            }
        }
        // South-facing buggy: the row sits at z = +1, x = -1..1.
        Set<String> south = new HashSet<>();
        for (int[] offset : BuggyModuleLogic.overheadCheckOffsets(0)) {
            assertEquals(1, offset[2]);
            south.add(offset[0] + "," + offset[2]);
        }
        assertEquals(Set.of("-1,1", "0,1", "1,1"), south);
        // West-facing buggy: the row sits at x = -1, z = -1..1.
        Set<String> west = new HashSet<>();
        for (int[] offset : BuggyModuleLogic.overheadCheckOffsets(1)) {
            assertEquals(-1, offset[0]);
            west.add(offset[0] + "," + offset[2]);
        }
        assertEquals(Set.of("-1,-1", "-1,0", "-1,1"), west);
    }

    private static Set<String> distinct(int[][] offsets) {
        Set<String> seen = new HashSet<>();
        for (int[] offset : offsets) {
            assertTrue(seen.add(offset[0] + "," + offset[1] + "," + offset[2]),
                    "duplicate offset " + offset[0] + "," + offset[1] + "," + offset[2]);
        }
        return seen;
    }

    // -- drill safety --------------------------------------------------------

    @Test
    void hardnessBoundaries() {
        assertFalse(BuggyModuleLogic.isBlockDrillable(-1.0F, false, false), "bedrock-like hardness must be refused");
        assertTrue(BuggyModuleLogic.isBlockDrillable(0.0F, false, false), "zero hardness is drillable");
        assertTrue(BuggyModuleLogic.isBlockDrillable(49.9F, false, false));
        assertFalse(BuggyModuleLogic.isBlockDrillable(50.0F, false, false), "50.0 hardness must be refused");
        assertFalse(BuggyModuleLogic.isBlockDrillable(100.0F, false, false));
    }

    @Test
    void blacklistAndBlockEntityAreRefused() {
        assertTrue(BuggyModuleLogic.isBlockDrillable(1.5F, false, false));
        assertFalse(BuggyModuleLogic.isBlockDrillable(1.5F, true, false), "blacklisted block must be refused");
        assertFalse(BuggyModuleLogic.isBlockDrillable(1.5F, false, true), "block entity must be refused");
        assertFalse(BuggyModuleLogic.isBlockDrillable(1.5F, true, true));
    }

    // -- drill speed and sonar constants --------------------------------------

    @Test
    void drillAndSonarConstants() {
        assertEquals(0.20D, BuggyModuleLogic.DRILL_MAX_SPEED_BPT, EPS);
        assertEquals(16, BuggyModuleLogic.DRILL_EXTRA_STEAM_PER_TICK);
        assertEquals(160, BuggyModuleLogic.SONAR_INTERVAL_TICKS);
        assertEquals(14, BuggyModuleLogic.SONAR_RADIUS);
        assertEquals(120, BuggyModuleLogic.SONAR_STEAM_COST_MB);
        assertTrue(BuggyModuleLogic.DRILL_MAX_SPEED_BPT < BuggyPhysicsLogic.CRUISE_SPEED,
                "drilling must be slower than cruising");
        // 8 s per sonar sweep at 20 ticks per second.
        assertEquals(8, BuggyModuleLogic.SONAR_INTERVAL_TICKS / 20);
    }
}
