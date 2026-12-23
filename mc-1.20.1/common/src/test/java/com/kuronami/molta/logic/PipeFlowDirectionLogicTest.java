package com.kuronami.molta.logic;

import com.kuronami.molta.logic.PipeFlowDirectionLogic.Pos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipeFlowDirectionLogicTest {

    private static Pos p(int x, int y, int z) {
        return new Pos(x, y, z);
    }

    @Test
    void straightLinePointsFromSupplyToDemand() {
        Set<Pos> members = Set.of(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0), p(4, 0, 0));
        Map<Pos, Integer> dirs = PipeFlowDirectionLogic.computeFlowDirections(
                members, Set.of(p(1, 0, 0)), Set.of(p(4, 0, 0)));
        assertEquals(5, dirs.get(p(1, 0, 0)));
        assertEquals(5, dirs.get(p(2, 0, 0)));
        assertEquals(5, dirs.get(p(3, 0, 0)));
        assertFalse(dirs.containsKey(p(4, 0, 0)));
    }

    @Test
    void lShapedTurnUsesCardinalOrdinals() {
        Set<Pos> members = Set.of(p(0, 0, 0), p(1, 0, 0), p(1, 0, 1), p(1, 0, 2));
        Map<Pos, Integer> dirs = PipeFlowDirectionLogic.computeFlowDirections(
                members, Set.of(p(0, 0, 0)), Set.of(p(1, 0, 2)));
        assertEquals(5, dirs.get(p(0, 0, 0))); // EAST
        assertEquals(3, dirs.get(p(1, 0, 0))); // SOUTH
        assertEquals(3, dirs.get(p(1, 0, 1))); // SOUTH
    }

    @Test
    void verticalAndNegativeDirections() {
        Set<Pos> members = Set.of(p(0, 0, 0), p(0, 1, 0), p(-1, 1, 0), p(-2, 1, 0));
        Map<Pos, Integer> dirs = PipeFlowDirectionLogic.computeFlowDirections(
                members, Set.of(p(0, 0, 0)), Set.of(p(-2, 1, 0)));
        assertEquals(1, dirs.get(p(0, 0, 0))); // UP
        assertEquals(4, dirs.get(p(0, 1, 0))); // WEST
        assertEquals(4, dirs.get(p(-1, 1, 0))); // WEST
    }

    @Test
    void deadEndBranchOffPathGetsNoDirection() {
        Set<Pos> members = Set.of(p(0, 0, 0), p(1, 0, 0), p(2, 0, 0), p(1, 0, 1));
        Map<Pos, Integer> dirs = PipeFlowDirectionLogic.computeFlowDirections(
                members, Set.of(p(0, 0, 0)), Set.of(p(2, 0, 0)));
        assertEquals(5, dirs.get(p(0, 0, 0)));
        assertEquals(5, dirs.get(p(1, 0, 0)));
        assertFalse(dirs.containsKey(p(1, 0, 1)));
        assertFalse(dirs.containsKey(p(2, 0, 0)));
    }

    @Test
    void supplyOnlyOrDemandOnlyOrDisconnectedGivesEmpty() {
        Set<Pos> members = Set.of(p(0, 0, 0), p(1, 0, 0));
        assertTrue(PipeFlowDirectionLogic.computeFlowDirections(
                members, Set.of(p(0, 0, 0)), Set.of()).isEmpty());
        assertTrue(PipeFlowDirectionLogic.computeFlowDirections(
                members, Set.of(), Set.of(p(1, 0, 0))).isEmpty());
        assertTrue(PipeFlowDirectionLogic.computeFlowDirections(
                Set.of(p(0, 0, 0), p(3, 0, 0)), Set.of(p(0, 0, 0)), Set.of(p(3, 0, 0))).isEmpty());
        // Supply and demand on the same single pipe: nothing in between.
        assertTrue(PipeFlowDirectionLogic.computeFlowDirections(
                Set.of(p(0, 0, 0)), Set.of(p(0, 0, 0)), Set.of(p(0, 0, 0))).isEmpty());
    }

    @Test
    void flowTurnsAroundWhenSupplyAndDemandSwap() {
        Set<Pos> members = Set.of(p(1, 0, 0), p(2, 0, 0), p(3, 0, 0));
        Map<Pos, Integer> dirs = PipeFlowDirectionLogic.computeFlowDirections(
                members, Set.of(p(3, 0, 0)), Set.of(p(1, 0, 0)));
        assertEquals(4, dirs.get(p(3, 0, 0))); // WEST
        assertEquals(4, dirs.get(p(2, 0, 0))); // WEST
    }
}
