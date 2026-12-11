package com.kuronami.molta.logic;

import com.kuronami.molta.logic.TankMultiblockLogic.BreakPlan;
import com.kuronami.molta.logic.TankMultiblockLogic.MergePlan;
import com.kuronami.molta.logic.TankMultiblockLogic.Pos3i;
import com.kuronami.molta.logic.TankMultiblockLogic.Prism;
import com.kuronami.molta.logic.TankMultiblockLogic.StructureInput;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TankMultiblockLogicTest {

    private static Pos3i p(int x, int y, int z) {
        return new Pos3i(x, y, z);
    }

    private static Set<Pos3i> prismBlocks(int minX, int minY, int minZ, int width, int height) {
        return new Prism(new Pos3i(minX, minY, minZ), width, height).blocks();
    }

    @Test
    void singleBlockIsOneByOnePrism() {
        Optional<Prism> prism = TankMultiblockLogic.prismOf(Set.of(p(4, 7, -2)));
        assertTrue(prism.isPresent());
        assertEquals(p(4, 7, -2), prism.get().min());
        assertEquals(1, prism.get().width());
        assertEquals(1, prism.get().height());
        assertEquals(8000, prism.get().capacityMb());
    }

    @Test
    void growingOneByOneToOneByTwoMerges() {
        Optional<MergePlan> plan = TankMultiblockLogic.planMerge(
                p(0, 1, 0), null, 0, Set.of(p(0, 0, 0)), null, 0);
        assertTrue(plan.isPresent());
        assertEquals(p(0, 0, 0), plan.get().prism().min());
        assertEquals(1, plan.get().prism().width());
        assertEquals(2, plan.get().prism().height());
        assertEquals(16000, plan.get().prism().capacityMb());
        assertEquals(0, plan.get().totalAmountMb());
        assertNull(plan.get().fluidId());
    }

    @Test
    void growingColumnWithFluidKeepsTotal() {
        Optional<MergePlan> plan = TankMultiblockLogic.planMerge(
                p(0, 1, 0), "minecraft:water", 500, Set.of(p(0, 0, 0)), "minecraft:water", 7000);
        assertTrue(plan.isPresent());
        assertEquals(7500, plan.get().totalAmountMb());
        assertEquals("minecraft:water", plan.get().fluidId());
        assertEquals(2, plan.get().prism().height());
    }

    @Test
    void completingTwoByTwoByTwoFromAdjacentStructuresMerges() {
        // Three independent 1x1 blocks around the missing corner, then the
        // fourth block completes the 2x2 layer; stacking a second layer
        // the same way yields 2x2x2.
        Set<Pos3i> layer = prismBlocks(0, 0, 0, 2, 1);
        Optional<MergePlan> plan = TankMultiblockLogic.planMerge(
                p(0, 0, 0), null, 0, layerMinus(p(0, 0, 0)), null, 0);
        assertTrue(plan.isPresent());
        assertEquals(2, plan.get().prism().width());
        assertEquals(1, plan.get().prism().height());

        List<StructureInput> below = new ArrayList<>();
        for (Pos3i block : layer) {
            below.add(new StructureInput(Set.of(block), null, 0));
        }
        Optional<MergePlan> stacked = TankMultiblockLogic.planMergeAll(
                p(1, 1, 1), null, 0, below);
        assertFalse(stacked.isPresent(), "seven blocks without the top layer are not a prism");

        List<StructureInput> allButLast = new ArrayList<>();
        for (int x = 0; x < 2; x++) {
            for (int y = 0; y < 2; y++) {
                for (int z = 0; z < 2; z++) {
                    if (x == 1 && y == 1 && z == 1) {
                        continue;
                    }
                    allButLast.add(new StructureInput(Set.of(p(x, y, z)), null, 0));
                }
            }
        }
        Optional<MergePlan> full = TankMultiblockLogic.planMergeAll(p(1, 1, 1), null, 0, allButLast);
        assertTrue(full.isPresent());
        assertEquals(p(0, 0, 0), full.get().prism().min());
        assertEquals(2, full.get().prism().width());
        assertEquals(2, full.get().prism().height());
        assertEquals(64000, full.get().prism().capacityMb());
        assertEquals(8, full.get().prism().blockCount());
    }

    private static Set<Pos3i> layerMinus(Pos3i corner) {
        Set<Pos3i> layer = prismBlocks(0, 0, 0, 2, 1);
        layer.remove(corner);
        return layer;
    }

    @Test
    void maxSizeThreeByThreeBySixteenIsValid() {
        Set<Pos3i> all = prismBlocks(-5, 60, 3, 3, 16);
        Optional<Prism> prism = TankMultiblockLogic.prismOf(all);
        assertTrue(prism.isPresent());
        assertEquals(p(-5, 60, 3), prism.get().min());
        assertEquals(144, prism.get().blockCount());
        assertEquals(1152000, prism.get().capacityMb());

        Set<Pos3i> minusLast = new LinkedHashSet<>(all);
        minusLast.remove(p(-3, 75, 5));
        Optional<MergePlan> plan = TankMultiblockLogic.planMerge(
                p(-3, 75, 5), null, 0, minusLast, "molta:steam", 1000000);
        assertTrue(plan.isPresent());
        assertEquals(3, plan.get().prism().width());
        assertEquals(16, plan.get().prism().height());
        assertEquals(1000000, plan.get().totalAmountMb());
    }

    @Test
    void lShapeDoesNotMerge() {
        Set<Pos3i> existing = Set.of(p(0, 0, 0), p(1, 0, 0));
        assertTrue(TankMultiblockLogic.planMerge(p(0, 0, 1), null, 0, existing, null, 0).isEmpty());
        assertTrue(TankMultiblockLogic.planMerge(p(2, 0, 0), null, 0,
                Set.of(p(0, 0, 0), p(1, 0, 0), p(0, 0, 1)), null, 0).isEmpty(),
                "an L beside the new block is not a prism");
    }

    @Test
    void addingBesideFlatTwoByTwoLeavesExistingAlone() {
        Set<Pos3i> existing = prismBlocks(0, 0, 0, 2, 1);
        Optional<MergePlan> plan = TankMultiblockLogic.planMerge(p(2, 0, 0), null, 0, existing, null, 0);
        assertTrue(plan.isEmpty());
        assertEquals(Set.of(p(0, 0, 0), p(1, 0, 0), p(0, 0, 1), p(1, 0, 1)), existing);
    }

    @Test
    void mixedFluidsRefuseToMerge() {
        Optional<MergePlan> plan = TankMultiblockLogic.planMerge(
                p(0, 1, 0), "minecraft:lava", 1000, Set.of(p(0, 0, 0)), "minecraft:water", 5000);
        assertTrue(plan.isEmpty());

        // Two different fluids among the neighbours can never merge.
        List<StructureInput> conflict = List.of(
                new StructureInput(Set.of(p(0, 0, 0)), "minecraft:water", 100),
                new StructureInput(Set.of(p(1, 0, 0)), "minecraft:lava", 100));
        assertTrue(TankMultiblockLogic.planMergeAll(p(0, 1, 0), null, 0, conflict).isEmpty());
    }

    @Test
    void emptyStructureAcceptsAnyFluid() {
        Optional<MergePlan> plan = TankMultiblockLogic.planMerge(
                p(0, 1, 0), "molta:steam", 8000, Set.of(p(0, 0, 0)), null, 0);
        assertTrue(plan.isPresent());
        assertEquals("molta:steam", plan.get().fluidId());
        assertEquals(8000, plan.get().totalAmountMb());

        Optional<MergePlan> drained = TankMultiblockLogic.planMerge(
                p(0, 1, 0), null, 0, Set.of(p(0, 0, 0)), "minecraft:water", 3000);
        assertTrue(drained.isPresent());
        assertEquals("minecraft:water", drained.get().fluidId());
    }

    @Test
    void exceedingMaxSizeRefusesAndKeepsExisting() {
        Set<Pos3i> maxed = prismBlocks(0, 0, 0, 3, 16);
        assertTrue(TankMultiblockLogic.planMerge(p(3, 0, 0), null, 0, maxed, null, 0).isEmpty());
        assertTrue(TankMultiblockLogic.planMerge(p(0, 16, 0), null, 0, maxed, null, 0).isEmpty());
        assertEquals(144, maxed.size());

        Set<Pos3i> tall = prismBlocks(0, 0, 0, 1, 16);
        assertTrue(TankMultiblockLogic.planMerge(p(0, 16, 0), null, 0, tall, null, 0).isEmpty(),
                "height 17 must not merge");
    }

    @Test
    void tooWideRefuses() {
        Set<Pos3i> wide = prismBlocks(0, 0, 0, 3, 1);
        assertTrue(TankMultiblockLogic.planMerge(p(3, 0, 0), null, 0, wide, null, 0).isEmpty());
        assertTrue(TankMultiblockLogic.prismOf(prismBlocks(0, 0, 0, 4, 1)).isEmpty());
        assertTrue(TankMultiblockLogic.prismOf(prismBlocks(0, 0, 0, 3, 17)).isEmpty());
        assertFalse(TankMultiblockLogic.isValidSize(0, 1));
        assertFalse(TankMultiblockLogic.isValidSize(4, 1));
        assertFalse(TankMultiblockLogic.isValidSize(1, 17));
    }

    @Test
    void holeInPrismIsNotValid() {
        Set<Pos3i> withHole = prismBlocks(0, 0, 0, 2, 2);
        withHole.remove(p(1, 1, 1));
        assertTrue(TankMultiblockLogic.prismOf(withHole).isEmpty());
        assertTrue(TankMultiblockLogic.prismOf(Set.of()).isEmpty());
    }

    @Test
    void breakRedistributesAndConservesWithBrokenShare() {
        BreakPlan plan = TankMultiblockLogic.planBreak("minecraft:water", 12000, Set.of(p(0, 0, 0)));
        assertEquals(Map.of(p(0, 0, 0), 8000), plan.remainingByBlock());
        assertEquals(4000, plan.brokenShareMb());
        assertEquals(12000, sum(plan));

        BreakPlan two = TankMultiblockLogic.planBreak("minecraft:water", 20000,
                Set.of(p(0, 1, 0), p(0, 0, 0)));
        assertEquals(8000, two.remainingByBlock().get(p(0, 0, 0)));
        assertEquals(8000, two.remainingByBlock().get(p(0, 1, 0)));
        assertEquals(4000, two.brokenShareMb());
        assertEquals(20000, sum(two));
    }

    @Test
    void breakWithSmallTotalStaysInRemainingBlocks() {
        BreakPlan plan = TankMultiblockLogic.planBreak("minecraft:water", 5000,
                Set.of(p(0, 2, 0), p(0, 0, 0), p(0, 1, 0)));
        assertEquals(5000, plan.remainingByBlock().get(p(0, 0, 0)));
        assertEquals(0, plan.remainingByBlock().get(p(0, 1, 0)));
        assertEquals(0, plan.remainingByBlock().get(p(0, 2, 0)));
        assertEquals(0, plan.brokenShareMb());
        assertEquals(5000, sum(plan));
    }

    @Test
    void breakOfFullTankGivesBrokenBlockFullShare() {
        BreakPlan plan = TankMultiblockLogic.planBreak("minecraft:water", 16000, Set.of(p(0, 0, 0)));
        assertEquals(8000, plan.remainingByBlock().get(p(0, 0, 0)));
        assertEquals(8000, plan.brokenShareMb());
        assertEquals(16000, sum(plan));

        BreakPlan empty = TankMultiblockLogic.planBreak(null, 0, Set.of(p(0, 0, 0)));
        assertEquals(0, empty.remainingByBlock().get(p(0, 0, 0)));
        assertEquals(0, empty.brokenShareMb());
        assertNull(empty.fluidId());
    }

    @Test
    void breakLastBlockGoesEntirelyToBrokenShare() {
        BreakPlan plan = TankMultiblockLogic.planBreak("minecraft:water", 8000, Set.of());
        assertTrue(plan.remainingByBlock().isEmpty());
        assertEquals(8000, plan.brokenShareMb());
        assertEquals(8000, sum(plan));
    }

    @Test
    void invalidInputsAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> TankMultiblockLogic.planBreak("minecraft:water", 16001, Set.of(p(0, 0, 0))));
        assertThrows(IllegalArgumentException.class,
                () -> TankMultiblockLogic.planMerge(p(0, 1, 0), null, 9000, Set.of(p(0, 0, 0)), null, 0));
        assertThrows(IllegalArgumentException.class,
                () -> TankMultiblockLogic.planMerge(p(0, 1, 0), null, 100, Set.of(p(0, 0, 0)), null, 0));
        assertThrows(IllegalArgumentException.class,
                () -> TankMultiblockLogic.planMergeAll(p(0, 0, 0), null, 0,
                        List.of(new StructureInput(Set.of(p(0, 0, 0)), null, 0))));
    }

    private static int sum(BreakPlan plan) {
        int total = plan.brokenShareMb();
        for (int amount : plan.remainingByBlock().values()) {
            total += amount;
        }
        return total;
    }
}
