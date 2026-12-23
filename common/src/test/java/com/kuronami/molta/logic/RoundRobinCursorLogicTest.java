package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RoundRobinCursorLogicTest {
    @Test
    void orderedIndicesWithoutRoundRobinIsNaturalOrder() {
        assertArrayEquals(new int[] {0, 1, 2}, RoundRobinCursorLogic.orderedIndices(3, 2, false));
        assertArrayEquals(new int[0], RoundRobinCursorLogic.orderedIndices(0, 2, true));
        assertArrayEquals(new int[0], RoundRobinCursorLogic.orderedIndices(-1, 2, false));
    }

    @Test
    void orderedIndicesRotatesFromCursor() {
        assertArrayEquals(new int[] {0, 1, 2}, RoundRobinCursorLogic.orderedIndices(3, 0, true));
        assertArrayEquals(new int[] {1, 2, 0}, RoundRobinCursorLogic.orderedIndices(3, 1, true));
        assertArrayEquals(new int[] {2, 0, 1}, RoundRobinCursorLogic.orderedIndices(3, 2, true));
        assertArrayEquals(new int[] {1, 2, 0}, RoundRobinCursorLogic.orderedIndices(3, 4, true));
        assertArrayEquals(new int[] {2, 0, 1}, RoundRobinCursorLogic.orderedIndices(3, -1, true));
    }

    @Test
    void advanceCursorFollowsUsedIndex() {
        assertEquals(1, RoundRobinCursorLogic.advanceCursor(0, 3, 0));
        assertEquals(2, RoundRobinCursorLogic.advanceCursor(0, 3, 1));
        assertEquals(0, RoundRobinCursorLogic.advanceCursor(0, 3, 2));
        assertEquals(2, RoundRobinCursorLogic.advanceCursor(2, 3, 7));
        assertEquals(1, RoundRobinCursorLogic.advanceCursor(4, 3, -1));
        assertEquals(0, RoundRobinCursorLogic.advanceCursor(2, 0, 0));
    }

    @Test
    void priorityOrderIsDescendingAndStable() {
        int[] priorities = {0, 1, -1, 1, 0};
        assertArrayEquals(new int[] {1, 3, 0, 4, 2},
                RoundRobinCursorLogic.orderedIndicesByPriority(priorities, 0, false));
        assertArrayEquals(new int[0], RoundRobinCursorLogic.orderedIndicesByPriority(null, 0, true));
        assertArrayEquals(new int[0], RoundRobinCursorLogic.orderedIndicesByPriority(new int[0], 0, false));
    }

    @Test
    void priorityOrderRotatesWithinEachTieGroup() {
        int[] priorities = {0, 1, 0, 1, -1};
        assertArrayEquals(new int[] {3, 1, 2, 0, 4},
                RoundRobinCursorLogic.orderedIndicesByPriority(priorities, 2, true));
        assertArrayEquals(new int[] {1, 3, 0, 2, 4},
                RoundRobinCursorLogic.orderedIndicesByPriority(priorities, 0, true));
    }

    @Test
    void uniformPrioritiesMatchPlainRoundRobin() {
        int[] priorities = {0, 0, 0, 0};
        for (int cursor = 0; cursor < 4; cursor++) {
            assertArrayEquals(RoundRobinCursorLogic.orderedIndices(4, cursor, true),
                    RoundRobinCursorLogic.orderedIndicesByPriority(priorities, cursor, true));
        }
    }
}
