package com.kuronami.molta.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java rules for the subterranean bore (no Minecraft types).
 *
 * <p>The bore has no reserves: it keeps extracting while it is fed steam and a
 * drill head is fitted. A {@link DrillTier} sets the steam cost, the cycle
 * speed, the number of raw drops per cycle and the rare-metal chance. Rare
 * metals (tantalum, palladium) only enter the output table while the bore's
 * 3x3 footprint sits directly on bedrock, like Embers' bedrock extraction.
 */
public final class SubterraneanBoreLogic {

    public static final String RAW_TANTALUM = "molta:raw_tantalum";
    public static final String RAW_PALLADIUM = "molta:raw_palladium";

    /** Ticks one extraction cycle takes at drill speed 1.0x. */
    public static final int BASE_CYCLE_TICKS = 60;

    /** Drill heads, from none to the Lv 4 moltanium drill. */
    public enum DrillTier {
        NONE(0, "", 0.0, 0, 1, 1, 0),
        BRONZE_CINDER(2, "bronze_cinder_drill", 1.0, 60, 1, 1, 15),
        TANTALUM_QUENCHED(3, "tantalum_quenched_drill", 1.8, 90, 1, 1, 40),
        MOLTANIUM(4, "moltanium_drill", 3.0, 140, 2, 3, 50);

        private final int level;
        private final String itemPath;
        private final double speedMultiplier;
        private final int steamPerTick;
        private final int minYield;
        private final int maxYield;
        private final int rareChancePercent;

        DrillTier(int level, String itemPath, double speedMultiplier, int steamPerTick,
                int minYield, int maxYield, int rareChancePercent) {
            this.level = level;
            this.itemPath = itemPath;
            this.speedMultiplier = speedMultiplier;
            this.steamPerTick = steamPerTick;
            this.minYield = minYield;
            this.maxYield = maxYield;
            this.rareChancePercent = rareChancePercent;
        }

        public int level() {
            return level;
        }

        public String itemPath() {
            return itemPath;
        }

        public double speedMultiplier() {
            return speedMultiplier;
        }

        public int steamPerTick() {
            return steamPerTick;
        }

        public int minYield() {
            return minYield;
        }

        public int maxYield() {
            return maxYield;
        }

        public int rareChancePercent() {
            return rareChancePercent;
        }

        public boolean isFitted() {
            return this != NONE;
        }

        /** Ticks one cycle takes at this tier's speed (at least 1). */
        public int cycleTicks() {
            if (!isFitted()) {
                return BASE_CYCLE_TICKS;
            }
            return Math.max(1, (int) Math.round(BASE_CYCLE_TICKS / speedMultiplier));
        }

        /** Raw drops per cycle, deterministic from the position seed and cycle index. */
        public int yieldFor(long seed, long cycle) {
            if (minYield == maxYield) {
                return minYield;
            }
            int span = maxYield - minYield + 1;
            return minYield + (int) Math.floorMod(mix(seed, cycle, 0x5EED), span);
        }

        /** Resolves a drill by its level (0 for none). */
        public static DrillTier forLevel(int level) {
            for (DrillTier tier : values()) {
                if (tier.level == level) {
                    return tier;
                }
            }
            return NONE;
        }

        /** Resolves a drill by item id or registry path; anything else is {@link #NONE}. */
        public static DrillTier forItemId(String id) {
            if (id == null || id.isEmpty()) {
                return NONE;
            }
            String path = id.indexOf(':') >= 0 ? id.substring(id.indexOf(':') + 1) : id;
            for (DrillTier tier : values()) {
                if (!tier.itemPath.isEmpty() && tier.itemPath.equals(path)) {
                    return tier;
                }
            }
            return NONE;
        }
    }

    /** Output id and weight. Raw ores and gems only. */
    public record WeightedOutput(String itemId, int weight) {
        public WeightedOutput {
            weight = Math.max(1, weight);
        }
    }

    /**
     * Guaranteed minimum table when worldgen scanning finds too little (GameTest
     * flat worlds, datapacks without ores): vanilla overworld ores plus Molta's
     * tin and lead. Weights sum to 100.
     */
    public static final List<WeightedOutput> FALLBACK_OUTPUT_TABLE = List.of(
            new WeightedOutput("minecraft:coal", 20),
            new WeightedOutput("minecraft:raw_iron", 20),
            new WeightedOutput("minecraft:raw_copper", 18),
            new WeightedOutput("minecraft:raw_gold", 10),
            new WeightedOutput("minecraft:redstone", 10),
            new WeightedOutput("minecraft:lapis_lazuli", 6),
            new WeightedOutput("minecraft:diamond", 4),
            new WeightedOutput("molta:raw_tin", 6),
            new WeightedOutput("molta:raw_lead", 6));

    /** Canonical overworld dimension id. */
    public static final String OVERWORLD_DIMENSION = "minecraft:overworld";

    private SubterraneanBoreLogic() {
    }

    /**
     * True only for the overworld dimension, given a full id ("minecraft:overworld")
     * or a bare path ("overworld"). Null, the nether, the end and anything else are false.
     */
    public static boolean isOverworldDimensionId(String dimensionPathOrId) {
        if (dimensionPathOrId == null || dimensionPathOrId.isEmpty()) {
            return false;
        }
        return OVERWORLD_DIMENSION.equals(dimensionPathOrId) || "overworld".equals(dimensionPathOrId);
    }

    /** Per-position extraction seed from the world seed; the same position always mines the same sequence. */
    public static long positionSeed(long worldSeed, int x, int y, int z) {
        long seed = worldSeed;
        seed ^= (long) x * 0x9E3779B97F4A7C15L;
        seed ^= (long) z * 0xC2B2AE3D27D4EB4FL;
        seed ^= (long) y * 0x165667B19E3779F9L;
        return seed;
    }

    public static int totalWeight(List<WeightedOutput> table) {
        int total = 0;
        for (WeightedOutput output : table) {
            total += output.weight();
        }
        return total;
    }

    /** Weighted pick from {@code table}, deterministic for (seed, cycle, itemIndex). */
    public static String selectWeighted(List<WeightedOutput> table, long seed, long cycle, int itemIndex) {
        if (table == null || table.isEmpty()) {
            return null;
        }
        int total = totalWeight(table);
        int roll = (int) Math.floorMod(mix(seed, cycle, itemIndex + 1), total);
        int cumulative = 0;
        for (WeightedOutput output : table) {
            cumulative += output.weight();
            if (roll < cumulative) {
                return output.itemId();
            }
        }
        return table.get(table.size() - 1).itemId();
    }

    /** Whether this drop is a rare metal: only on bedrock contact and only on the tier's chance roll. */
    public static boolean rollsRareMetal(DrillTier tier, boolean onBedrock, long seed, long cycle,
            int itemIndex) {
        if (tier == null || !tier.isFitted() || !onBedrock || tier.rareChancePercent() <= 0) {
            return false;
        }
        int roll = (int) Math.floorMod(mix(seed, cycle, 0x9A7E + itemIndex), 100);
        return roll < tier.rareChancePercent();
    }

    /** Which rare metal a winning roll yields: tantalum or palladium, deterministic. */
    public static String rareMetal(long seed, long cycle, int itemIndex) {
        return Math.floorMod(mix(seed, cycle, 0xB0DE + itemIndex), 2) == 0 ? RAW_TANTALUM : RAW_PALLADIUM;
    }

    /** The raw drops of one cycle: empty when no drill is fitted. */
    public static List<String> outputsForCycle(List<WeightedOutput> table, DrillTier tier,
            boolean onBedrock, long seed, long cycle) {
        List<String> outputs = new ArrayList<>();
        if (tier == null || !tier.isFitted()) {
            return outputs;
        }
        int yield = tier.yieldFor(seed, cycle);
        for (int i = 0; i < yield; i++) {
            if (rollsRareMetal(tier, onBedrock, seed, cycle, i)) {
                outputs.add(rareMetal(seed, cycle, i));
            } else {
                String normal = selectWeighted(table, seed, cycle, i);
                if (normal != null) {
                    outputs.add(normal);
                }
            }
        }
        return outputs;
    }

    /** SplitMix64-style finalizer; pure and platform-independent. */
    static long mix(long seed, long cycle, long salt) {
        long z = seed + cycle * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
