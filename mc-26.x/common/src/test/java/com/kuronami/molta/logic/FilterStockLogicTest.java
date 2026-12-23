package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterStockLogicTest {
    @Test
    void priorityClampsAndCycles() {
        assertEquals(-1, FilterStockLogic.clampPriority(-5));
        assertEquals(0, FilterStockLogic.clampPriority(0));
        assertEquals(1, FilterStockLogic.clampPriority(9));
        assertEquals(0, FilterStockLogic.cyclePriority(1));
        assertEquals(-1, FilterStockLogic.cyclePriority(0));
        assertEquals(1, FilterStockLogic.cyclePriority(-1));
        assertEquals(0, FilterStockLogic.cyclePriority(5));
        assertEquals(1, FilterStockLogic.cyclePriority(-5));
    }

    @Test
    void stockLimitClampsAndCycles() {
        assertEquals(0, FilterStockLogic.clampStockLimit(-3));
        assertEquals(0, FilterStockLogic.clampStockLimit(0));
        assertEquals(1, FilterStockLogic.clampStockLimit(1));
        assertEquals(4, FilterStockLogic.clampStockLimit(3));
        assertEquals(16, FilterStockLogic.clampStockLimit(5));
        assertEquals(16, FilterStockLogic.clampStockLimit(16));
        assertEquals(64, FilterStockLogic.clampStockLimit(17));
        assertEquals(64, FilterStockLogic.clampStockLimit(1000));
        assertEquals(1, FilterStockLogic.cycleStockLimit(0));
        assertEquals(4, FilterStockLogic.cycleStockLimit(1));
        assertEquals(16, FilterStockLogic.cycleStockLimit(4));
        assertEquals(64, FilterStockLogic.cycleStockLimit(16));
        assertEquals(0, FilterStockLogic.cycleStockLimit(64));
        assertEquals(16, FilterStockLogic.cycleStockLimit(2));
    }

    @Test
    void allowedToInsertRespectsRemainingRoom() {
        assertEquals(0, FilterStockLogic.allowedToInsert(0, 0, 0));
        assertEquals(0, FilterStockLogic.allowedToInsert(0, 0, -1));
        assertEquals(64, FilterStockLogic.allowedToInsert(0, 0, 64));
        assertEquals(10, FilterStockLogic.allowedToInsert(6, 16, 10));
        assertEquals(0, FilterStockLogic.allowedToInsert(16, 16, 10));
        assertEquals(0, FilterStockLogic.allowedToInsert(20, 16, 10));
        assertEquals(3, FilterStockLogic.allowedToInsert(13, 16, 10));
        assertEquals(10, FilterStockLogic.allowedToInsert(-4, 16, 10));
        assertEquals(1, FilterStockLogic.allowedToInsert(0, 1, 64));
    }

    @Test
    void satisfiedOnlyWhenLimitedAndReached() {
        assertFalse(FilterStockLogic.isStockSatisfied(100, 0));
        assertTrue(FilterStockLogic.isStockSatisfied(1, 1));
        assertTrue(FilterStockLogic.isStockSatisfied(4, 4));
        assertFalse(FilterStockLogic.isStockSatisfied(3, 4));
        assertTrue(FilterStockLogic.isStockSatisfied(20, 16));
    }
}
