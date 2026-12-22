package com.kuronami.molta.worldgen;

import com.kuronami.molta.logic.BoreOreWeightLogic;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 26.1.2/26.2 shape of ore-feature inspection: {@code PlacedFeature} holds a
 * {@code ConfiguredFeature}, ores carry an {@link OreConfiguration}, and
 * {@link CountPlacement} does not expose its {@code IntProvider}.
 */
public final class MoltaOreCompat {

    @FunctionalInterface
    public interface OreVisitor {
        void accept(int size, int placementCount, List<BlockState> targets);
    }

    private MoltaOreCompat() {
    }

    public static void forEachOreFeature(PlacedFeature placed, OreVisitor visitor) {
        net.minecraft.world.level.levelgen.feature.ConfiguredFeature<?, ?> configured =
                placed.feature().value();
        if (!(configured.feature() instanceof OreFeature)) {
            return;
        }
        OreConfiguration config = (OreConfiguration) configured.config();
        List<BlockState> targets = new ArrayList<>();
        for (OreConfiguration.TargetBlockState target : config.targetStates) {
            targets.add(target.state);
        }
        visitor.accept(config.size, placementCount(placed), targets);
    }

    private static int placementCount(PlacedFeature placed) {
        int count = 1;
        for (PlacementModifier modifier : placed.placement()) {
            if (modifier instanceof CountPlacement countPlacement) {
                count = BoreOreWeightLogic.safeMultiply(count, maxCount(countPlacement));
            }
        }
        return count;
    }

    /** Upper bound of a count modifier, read back through its public codec. */
    private static int maxCount(CountPlacement placement) {
        com.google.gson.JsonElement encoded = CountPlacement.CODEC
                .encode(placement, com.mojang.serialization.JsonOps.INSTANCE,
                        com.mojang.serialization.JsonOps.INSTANCE.mapBuilder())
                .build(com.mojang.serialization.JsonOps.INSTANCE.empty())
                .getOrThrow();
        return maxInclusive(encoded.getAsJsonObject().get("count"));
    }

    /** Approximate upper bound of an encoded {@code IntProvider}: only used to weight ore drops. */
    private static int maxInclusive(com.google.gson.JsonElement count) {
        if (count == null) {
            return 1;
        }
        if (count.isJsonPrimitive()) {
            return count.getAsInt();
        }
        com.google.gson.JsonObject obj = count.getAsJsonObject();
        for (String key : new String[] {"max_inclusive", "max", "value"}) {
            if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
                return obj.get(key).getAsInt();
            }
        }
        if (obj.has("distribution")) {
            int max = 1;
            for (com.google.gson.JsonElement entry : obj.getAsJsonArray("distribution")) {
                com.google.gson.JsonElement data = entry.getAsJsonObject().get("data");
                max = Math.max(max, maxInclusive(data));
            }
            return max;
        }
        return 1;
    }
}
