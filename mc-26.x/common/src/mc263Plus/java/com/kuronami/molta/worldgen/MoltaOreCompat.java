package com.kuronami.molta.worldgen;

import com.kuronami.molta.logic.BoreOreWeightLogic;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;

import java.util.List;

/**
 * 26.3+ shape of ore-feature inspection: {@code PlacedFeature} holds a
 * {@code Feature} directly, ores expose their targets, and
 * {@link CountPlacement} is a record over its {@code IntProvider}.
 */
public final class MoltaOreCompat {

    @FunctionalInterface
    public interface OreVisitor {
        void accept(int size, int placementCount, List<BlockState> targets);
    }

    private MoltaOreCompat() {
    }

    public static void forEachOreFeature(PlacedFeature placed, OreVisitor visitor) {
        if (!(placed.feature().value() instanceof OreFeature oreFeature)) {
            return;
        }
        List<BlockState> targets = oreFeature.targetStates().stream()
                .map(target -> target.state())
                .toList();
        visitor.accept(oreFeature.size(), placementCount(placed), targets);
    }

    private static int placementCount(PlacedFeature placed) {
        int count = 1;
        for (PlacementModifier modifier : placed.placement()) {
            if (modifier instanceof CountPlacement countPlacement) {
                count = BoreOreWeightLogic.safeMultiply(count, countPlacement.count().maxInclusive());
            }
        }
        return count;
    }
}
