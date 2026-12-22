package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TubePathLogicTest {

    private static TubePathLogic.P p(int x, int y, int z) {
        return new TubePathLogic.P(x, y, z);
    }

    /** Builds a parent chain start -> ... -> end along the given positions. */
    private static Map<TubePathLogic.P, TubePathLogic.P> chain(TubePathLogic.P... path) {
        Map<TubePathLogic.P, TubePathLogic.P> parent = new HashMap<>();
        for (int i = 1; i < path.length; i++) {
            parent.put(path[i], path[i - 1]);
        }
        return parent;
    }

    @Test
    void straightLineReconstructsEastSteps() {
        TubePathLogic.P start = p(0, 0, 0);
        TubePathLogic.P end = p(3, 0, 0);
        Map<TubePathLogic.P, TubePathLogic.P> parent = chain(start, p(1, 0, 0), p(2, 0, 0), end);

        assertArrayEquals(new byte[] {TubePathLogic.DIR_EAST, TubePathLogic.DIR_EAST, TubePathLogic.DIR_EAST},
                TubePathLogic.reconstruct(parent, start, end));
    }

    @Test
    void lShapeReconstructsTurn() {
        TubePathLogic.P start = p(0, 0, 0);
        TubePathLogic.P end = p(2, 0, -1);
        Map<TubePathLogic.P, TubePathLogic.P> parent = chain(start, p(1, 0, 0), p(2, 0, 0), end);

        assertArrayEquals(new byte[] {TubePathLogic.DIR_EAST, TubePathLogic.DIR_EAST, TubePathLogic.DIR_NORTH},
                TubePathLogic.reconstruct(parent, start, end));
    }

    @Test
    void branchedParentMapReconstructsOnlyTheReachedBranch() {
        TubePathLogic.P start = p(0, 0, 0);
        TubePathLogic.P junction = p(1, 0, 0);
        TubePathLogic.P northEnd = p(1, 0, -2);
        TubePathLogic.P eastEnd = p(3, 0, 0);
        Map<TubePathLogic.P, TubePathLogic.P> parent = chain(start, junction, p(1, 0, -1), northEnd);
        parent.put(p(2, 0, 0), junction);
        parent.put(eastEnd, p(2, 0, 0));

        assertArrayEquals(new byte[] {TubePathLogic.DIR_EAST, TubePathLogic.DIR_NORTH, TubePathLogic.DIR_NORTH},
                TubePathLogic.reconstruct(parent, start, northEnd));
        assertArrayEquals(new byte[] {TubePathLogic.DIR_EAST, TubePathLogic.DIR_EAST, TubePathLogic.DIR_EAST},
                TubePathLogic.reconstruct(parent, start, eastEnd));
        // The junction itself is one step from the start.
        assertArrayEquals(new byte[] {TubePathLogic.DIR_EAST},
                TubePathLogic.reconstruct(parent, start, junction));
    }

    @Test
    void sameStartAndEndIsEmptyAndUnreachableIsEmpty() {
        TubePathLogic.P start = p(0, 0, 0);
        assertArrayEquals(new byte[0], TubePathLogic.reconstruct(Map.of(), start, start));
        assertArrayEquals(new byte[0],
                TubePathLogic.reconstruct(chain(start, p(1, 0, 0)), start, p(9, 9, 9)));
        // A parent link that is not adjacent invalidates the route.
        Map<TubePathLogic.P, TubePathLogic.P> broken = new HashMap<>();
        broken.put(p(5, 0, 0), start);
        assertArrayEquals(new byte[0], TubePathLogic.reconstruct(broken, start, p(5, 0, 0)));
    }

    @Test
    void reconstructIsCappedAt64Steps() {
        TubePathLogic.P start = p(0, 0, 0);
        Map<TubePathLogic.P, TubePathLogic.P> parent = new HashMap<>();
        TubePathLogic.P cursor = start;
        for (int i = 1; i <= 100; i++) {
            TubePathLogic.P next = p(i, 0, 0);
            parent.put(next, cursor);
            cursor = next;
        }

        byte[] steps = TubePathLogic.reconstruct(parent, start, cursor);

        assertEquals(TubePathLogic.MAX_STEPS, steps.length);
        for (byte step : steps) {
            assertEquals(TubePathLogic.DIR_EAST, step);
        }
    }

    @Test
    void allSixDirectionsRoundTrip() {
        TubePathLogic.P origin = p(4, 4, 4);
        for (int dir = 0; dir < 6; dir++) {
            TubePathLogic.P stepped = TubePathLogic.step(origin, dir);
            assertEquals(dir, TubePathLogic.directionOrdinalBetween(origin, stepped),
                    "direction " + dir + " did not round-trip");
        }
        assertEquals(-1, TubePathLogic.directionOrdinalBetween(origin, p(6, 4, 4)));
        assertEquals(-1, TubePathLogic.directionOrdinalBetween(origin, origin));
        assertEquals(origin, TubePathLogic.step(origin, 99));
    }

    @Test
    void dirStepsFollowsNodePathAndCapsAt64() {
        assertArrayEquals(new byte[] {TubePathLogic.DIR_EAST, TubePathLogic.DIR_UP},
                TubePathLogic.dirSteps(List.of(p(0, 0, 0), p(1, 0, 0), p(1, 1, 0))));
        assertArrayEquals(new byte[0], TubePathLogic.dirSteps(List.of(p(0, 0, 0))));
        assertArrayEquals(new byte[0], TubePathLogic.dirSteps(null));

        java.util.List<TubePathLogic.P> longPath = new java.util.ArrayList<>();
        for (int i = 0; i <= 90; i++) {
            longPath.add(p(i, 0, 0));
        }
        assertEquals(TubePathLogic.MAX_STEPS, TubePathLogic.dirSteps(longPath).length);
    }

    @Test
    void clampCopiesAndCapsSteps() {
        assertArrayEquals(new byte[0], TubePathLogic.clamp(null));
        assertArrayEquals(new byte[] {1, 2}, TubePathLogic.clamp(new byte[] {1, 2}));
        byte[] big = new byte[80];
        assertEquals(TubePathLogic.MAX_STEPS, TubePathLogic.clamp(big).length);
    }

    @Test
    void normalizedDurationIsAlwaysWithinFourToTenTicks() {
        assertEquals(4, TubePathLogic.normalizedDurationTicks(0));
        assertEquals(4, TubePathLogic.normalizedDurationTicks(1));
        assertEquals(4, TubePathLogic.normalizedDurationTicks(2));
        assertEquals(6, TubePathLogic.normalizedDurationTicks(3));
        assertEquals(8, TubePathLogic.normalizedDurationTicks(4));
        assertEquals(10, TubePathLogic.normalizedDurationTicks(5));
        assertEquals(10, TubePathLogic.normalizedDurationTicks(64));
        for (int steps = 0; steps <= 500; steps++) {
            int duration = TubePathLogic.normalizedDurationTicks(steps);
            assertTrue(duration >= TubePathLogic.MIN_DURATION_TICKS && duration <= TubePathLogic.MAX_DURATION_TICKS,
                    "duration out of range for " + steps + " steps: " + duration);
        }
    }

    @Test
    void interpolateWalksStepsLinearly() {
        TubePathLogic.P start = p(0, 2, 0);
        byte[] steps = {TubePathLogic.DIR_EAST, TubePathLogic.DIR_EAST};

        double[] mid = TubePathLogic.interpolate(start, steps, 0.5);
        assertEquals(1.0, mid[0], 1e-9);
        assertEquals(2.0, mid[1], 1e-9);

        double[] halfway = TubePathLogic.interpolate(start, steps, 0.25);
        assertEquals(0.5, halfway[0], 1e-9);

        double[] end = TubePathLogic.interpolate(start, steps, 1.0);
        assertEquals(2.0, end[0], 1e-9);

        double[] clamped = TubePathLogic.interpolate(start, steps, 7.5);
        assertEquals(2.0, clamped[0], 1e-9);
    }
}
