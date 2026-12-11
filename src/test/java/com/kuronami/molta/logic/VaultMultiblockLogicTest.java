package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VaultMultiblockLogicTest {

    private static VaultMultiblockLogic.Pos3i p(int x, int y, int z) {
        return new VaultMultiblockLogic.Pos3i(x, y, z);
    }

    @Test
    void prismOfAcceptsSingleBlock() {
        Optional<VaultMultiblockLogic.Prism> prism = VaultMultiblockLogic.prismOf(List.of(p(5, 64, -3)));
        assertTrue(prism.isPresent());
        assertEquals(1, prism.get().blockCount());
        assertEquals(20, prism.get().slotCapacity());
    }

    @Test
    void prismOfAccepts2x2x2() {
        VaultMultiblockLogic.Prism prism = new VaultMultiblockLogic.Prism(p(0, 0, 0), 2, 2);
        Optional<VaultMultiblockLogic.Prism> found = VaultMultiblockLogic.prismOf(prism.blocks());
        assertTrue(found.isPresent());
        assertEquals(8, found.get().blockCount());
        assertEquals(160, found.get().slotCapacity());
    }

    @Test
    void prismOfRejectsHoleAndWrongDepth() {
        VaultMultiblockLogic.Prism prism = new VaultMultiblockLogic.Prism(p(0, 0, 0), 2, 2);
        Set<VaultMultiblockLogic.Pos3i> withHole = new java.util.LinkedHashSet<>(prism.blocks());
        withHole.remove(p(0, 0, 0));
        assertTrue(VaultMultiblockLogic.prismOf(withHole).isEmpty());
        assertTrue(VaultMultiblockLogic.prismOf(List.of(p(0, 0, 0), p(1, 0, 0))).isEmpty());
    }

    @Test
    void maxCapacityIs1620() {
        VaultMultiblockLogic.Prism prism = new VaultMultiblockLogic.Prism(p(0, 0, 0), 3, 9);
        assertEquals(81, prism.blockCount());
        assertEquals(1620, prism.slotCapacity());
        assertEquals(1620, VaultMultiblockLogic.capacitySlots(81));
    }

    @Test
    void mergeAllBuilds2x2x2() {
        VaultMultiblockLogic.Prism first = new VaultMultiblockLogic.Prism(p(0, 0, 0), 2, 1);
        Optional<VaultMultiblockLogic.MergePlan> plan = VaultMultiblockLogic.planMergeAll(
                p(0, 1, 0), List.of(first.blocks()));
        assertTrue(plan.isEmpty());
        VaultMultiblockLogic.Prism lower = new VaultMultiblockLogic.Prism(p(0, 0, 0), 2, 1);
        VaultMultiblockLogic.Prism upperSingle = new VaultMultiblockLogic.Prism(p(0, 1, 0), 1, 1);
        Optional<VaultMultiblockLogic.MergePlan> merged = VaultMultiblockLogic.planMergeAll(
                p(1, 1, 0), List.of(lower.blocks(), upperSingle.blocks()));
        assertTrue(merged.isEmpty());
        List<VaultMultiblockLogic.Pos3i> upperPartial = List.of(p(0, 1, 0), p(0, 1, 1), p(1, 1, 0));
        Optional<VaultMultiblockLogic.MergePlan> ok = VaultMultiblockLogic.planMergeAll(
                p(1, 1, 1), List.of(lower.blocks(), upperPartial));
        assertTrue(ok.isPresent());
        assertEquals(8, ok.get().prism().blockCount());
        assertEquals(160, ok.get().prism().slotCapacity());
    }

    @Test
    void planBreakSumsToTotal() {
        VaultMultiblockLogic.Prism prism = new VaultMultiblockLogic.Prism(p(0, 0, 0), 2, 2);
        List<VaultMultiblockLogic.Pos3i> remaining = prism.blocks().stream()
                .filter(pos -> !pos.equals(p(0, 0, 0))).toList();
        VaultMultiblockLogic.BreakPlan plan = VaultMultiblockLogic.planBreak(160, remaining);
        int sum = plan.remainingByBlock().values().stream().mapToInt(Integer::intValue).sum()
                + plan.brokenSlots();
        assertEquals(160, sum);
        assertEquals(20, plan.brokenSlots());
    }

    @Test
    void firstFreeSlotFindsLowestFree() {
        BitSet free = new BitSet();
        free.set(3);
        free.set(5);
        free.set(9);
        assertEquals(3, VaultMultiblockLogic.firstFreeSlot(free, 20));
        assertEquals(-1, VaultMultiblockLogic.firstFreeSlot(new BitSet(), 20));
        assertEquals(-1, VaultMultiblockLogic.firstFreeSlot(free, 3));
    }
}
