package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenEndJetLogicTest {

    private static final float EPS = 1e-6f;

    @Test
    void deadEndOpenFaceIsOppositeOfTheSingleConnection() {
        for (int dir = 0; dir < 6; dir++) {
            boolean[] connected = new boolean[6];
            boolean[] blocked = new boolean[6];
            boolean[] air = new boolean[6];
            connected[dir] = true;
            air[dir ^ 1] = true;
            assertEquals(dir ^ 1, OpenEndJetLogic.findOpenEndOrdinal(connected, blocked, air));
        }
    }

    @Test
    void directionOrdinalOrderMatchesVanilla() {
        // 0=DOWN, 1=UP, 2=NORTH, 3=SOUTH, 4=WEST, 5=EAST.
        boolean[] connected = new boolean[6];
        boolean[] blocked = new boolean[6];
        boolean[] air = new boolean[6];
        connected[0] = true;
        air[1] = true;
        assertEquals(1, OpenEndJetLogic.findOpenEndOrdinal(connected, blocked, air));
        connected = new boolean[6];
        air = new boolean[6];
        connected[2] = true;
        air[3] = true;
        assertEquals(3, OpenEndJetLogic.findOpenEndOrdinal(connected, blocked, air));
    }

    @Test
    void blockedOrSolidNeighborCancelsJet() {
        boolean[] connected = new boolean[6];
        boolean[] blocked = new boolean[6];
        boolean[] air = new boolean[6];
        connected[2] = true;
        air[3] = true;
        blocked[3] = true;
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(connected, blocked, air));
        blocked[3] = false;
        air[3] = false;
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(connected, blocked, air));
    }

    @Test
    void notADeadEndReturnsMinusOne() {
        boolean[] blocked = new boolean[6];
        boolean[] air = new boolean[6];
        for (int i = 0; i < 6; i++) {
            air[i] = true;
        }
        boolean[] none = new boolean[6];
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(none, blocked, air));

        boolean[] two = new boolean[6];
        two[2] = true;
        two[3] = true;
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(two, blocked, air));

        boolean[] three = new boolean[6];
        three[0] = true;
        three[1] = true;
        three[4] = true;
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(three, blocked, air));
    }

    @Test
    void nullOrShortArraysAreSafe() {
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(null, new boolean[6], new boolean[6]));
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(new boolean[6], null, new boolean[6]));
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(new boolean[6], new boolean[6], null));
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(new boolean[5], new boolean[6], new boolean[6]));
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(new boolean[6], new boolean[2], new boolean[6]));
        assertEquals(-1, OpenEndJetLogic.findOpenEndOrdinal(new boolean[6], new boolean[6], new boolean[0]));
    }

    @Test
    void inactiveWhenNotSteamEmptyOrBelowHalfBar() {
        assertFalse(OpenEndJetLogic.evaluate(2000, false, false, 500).active());
        assertFalse(OpenEndJetLogic.evaluate(2000, false, true, 0).active());
        assertFalse(OpenEndJetLogic.evaluate(2000, false, true, -10).active());
        assertFalse(OpenEndJetLogic.evaluate(499, false, true, 500).active());
        assertFalse(OpenEndJetLogic.evaluate(-100, true, true, 500).active());
        OpenEndJetLogic.JetSpec off = OpenEndJetLogic.evaluate(100, false, true, 500);
        assertEquals(0, off.intervalTicks());
        assertEquals(0, off.particleCount());
        assertEquals(0.0f, off.speed(), EPS);
        assertEquals(0.0f, off.soundVolume(), EPS);
        assertEquals(0.0f, off.soundPitch(), EPS);
    }

    @Test
    void lowTierBounds() {
        OpenEndJetLogic.JetSpec at500 = OpenEndJetLogic.evaluate(500, false, true, 1);
        assertSpec(at500, true, 5, 1, 0.07f, 0.14f, 0.90f);
        OpenEndJetLogic.JetSpec at2999 = OpenEndJetLogic.evaluate(2999, true, true, 1);
        assertSpec(at2999, true, 5, 1, 0.07f, 0.14f, 0.90f);
    }

    @Test
    void middleTierBounds() {
        OpenEndJetLogic.JetSpec at3000 = OpenEndJetLogic.evaluate(3000, false, true, 1);
        assertSpec(at3000, true, 3, 2, 0.14f, 0.25f, 1.08f);
        OpenEndJetLogic.JetSpec at5999 = OpenEndJetLogic.evaluate(5999, true, true, 1);
        assertSpec(at5999, true, 3, 2, 0.14f, 0.25f, 1.08f);
    }

    @Test
    void highTierNormalAndSuperheated() {
        assertSpec(OpenEndJetLogic.evaluate(6000, false, true, 1),
                true, 2, 3, 0.22f, 0.36f, 1.25f);
        assertSpec(OpenEndJetLogic.evaluate(8999, false, true, 1),
                true, 2, 3, 0.22f, 0.36f, 1.25f);
        assertSpec(OpenEndJetLogic.evaluate(9000, false, true, 1),
                true, 2, 4, 0.22f, 0.36f, 1.25f);
        assertSpec(OpenEndJetLogic.evaluate(6000, true, true, 1),
                true, 2, 4, 0.28f, 0.36f, 1.38f);
        assertSpec(OpenEndJetLogic.evaluate(15000, true, true, 1),
                true, 2, 4, 0.28f, 0.36f, 1.38f);
    }

    private static void assertSpec(OpenEndJetLogic.JetSpec spec, boolean active, int interval,
            int count, float speed, float volume, float pitch) {
        assertTrue(spec.active());
        assertEquals(active, spec.active());
        assertEquals(interval, spec.intervalTicks());
        assertEquals(count, spec.particleCount());
        assertEquals(speed, spec.speed(), EPS);
        assertEquals(volume, spec.soundVolume(), EPS);
        assertEquals(pitch, spec.soundPitch(), EPS);
    }
}
