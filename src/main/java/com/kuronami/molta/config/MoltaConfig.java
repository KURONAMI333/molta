package com.kuronami.molta.config;

import com.kuronami.molta.logic.SubterraneanBoreLogic;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config. Defaults match the base balance; getters fall back to defaults before the spec is loaded. */
public final class MoltaConfig {
    public static final int DEFAULT_BOILER_OUTPUT_PERCENT = 100;
    public static final int DEFAULT_FE_PER_MB_STEAM = 1;
    public static final int DEFAULT_FE_PER_MB_SUPERHEATED = 2;
    public static final int DEFAULT_ANCHOR_RADIUS = 1;
    public static final int DEFAULT_BORE_MIN_YIELD = SubterraneanBoreLogic.MIN_RESERVES;
    public static final int DEFAULT_BORE_MAX_YIELD = SubterraneanBoreLogic.MAX_RESERVES;

    private MoltaConfig() {
    }

    /** Spec holder, initialized lazily so this class stays usable without NeoForge on the classpath. */
    static final class Holder {
        private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

        static final ModConfigSpec.IntValue STEAM_BOILER_OUTPUT_PERCENT = BUILDER
                .comment("Steam output multiplier for boilers, as a percent. 100 is unchanged.")
                .defineInRange("steamBoilerOutputPercent", DEFAULT_BOILER_OUTPUT_PERCENT, 25, 400);
        static final ModConfigSpec.IntValue STEAM_DYNAMO_FE_PER_MB_STEAM = BUILDER
                .comment("FE generated per mB of steam in the steam dynamo.")
                .defineInRange("steamDynamoFePerMbSteam", DEFAULT_FE_PER_MB_STEAM, 1, 100);
        static final ModConfigSpec.IntValue STEAM_DYNAMO_FE_PER_MB_SUPERHEATED = BUILDER
                .comment("FE generated per mB of superheated steam in the steam dynamo.")
                .defineInRange("steamDynamoFePerMbSuperheated", DEFAULT_FE_PER_MB_SUPERHEATED, 1, 200);
        static final ModConfigSpec.BooleanValue ANCHOR_CORE_ENABLED = BUILDER
                .comment("Anchor core force-loads chunks while running.")
                .define("anchorCoreEnabled", true);
        static final ModConfigSpec.IntValue ANCHOR_CORE_CHUNK_RADIUS = BUILDER
                .comment("Anchor core force-load radius in chunks. 1 covers 3x3 chunks.")
                .defineInRange("anchorCoreChunkRadius", DEFAULT_ANCHOR_RADIUS, 0, 3);
        static final ModConfigSpec.IntValue SUBTERRANEAN_BORE_MIN_YIELD = BUILDER
                .comment("Minimum initial reserves of a subterranean bore.")
                .defineInRange("subterraneanBoreMinYield", DEFAULT_BORE_MIN_YIELD, 500, 100000);
        static final ModConfigSpec.IntValue SUBTERRANEAN_BORE_MAX_YIELD = BUILDER
                .comment("Maximum initial reserves of a subterranean bore.")
                .defineInRange("subterraneanBoreMaxYield", DEFAULT_BORE_MAX_YIELD, 1000, 200000);
        static final ModConfigSpec.BooleanValue MAGMA_CORE_SCRAM_ENABLED = BUILDER
                .comment("Magma core scrams after sustained overheating.")
                .define("magmaCoreScramEnabled", true);
        static final ModConfigSpec.BooleanValue DWARVEN_OUTPOST_AUTOMATON_ENABLED = BUILDER
                .comment("Dwarven steam outposts spawn a patrolling automaton.")
                .define("dwarvenOutpostAutomatonEnabled", true);

        static final ModConfigSpec SPEC = BUILDER.build();

        private Holder() {
        }
    }

    public static ModConfigSpec spec() {
        return Holder.SPEC;
    }

    public static int steamBoilerOutputPercent() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.STEAM_BOILER_OUTPUT_PERCENT.get() : DEFAULT_BOILER_OUTPUT_PERCENT;
        } catch (Throwable ignored) {
            return DEFAULT_BOILER_OUTPUT_PERCENT;
        }
    }

    public static int steamDynamoFePerMbSteam() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.STEAM_DYNAMO_FE_PER_MB_STEAM.get() : DEFAULT_FE_PER_MB_STEAM;
        } catch (Throwable ignored) {
            return DEFAULT_FE_PER_MB_STEAM;
        }
    }

    public static int steamDynamoFePerMbSuperheated() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.STEAM_DYNAMO_FE_PER_MB_SUPERHEATED.get()
                    : DEFAULT_FE_PER_MB_SUPERHEATED;
        } catch (Throwable ignored) {
            return DEFAULT_FE_PER_MB_SUPERHEATED;
        }
    }

    public static boolean anchorCoreEnabled() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.ANCHOR_CORE_ENABLED.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static int anchorCoreChunkRadius() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.ANCHOR_CORE_CHUNK_RADIUS.get() : DEFAULT_ANCHOR_RADIUS;
        } catch (Throwable ignored) {
            return DEFAULT_ANCHOR_RADIUS;
        }
    }

    public static int subterraneanBoreMinYield() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.SUBTERRANEAN_BORE_MIN_YIELD.get() : DEFAULT_BORE_MIN_YIELD;
        } catch (Throwable ignored) {
            return DEFAULT_BORE_MIN_YIELD;
        }
    }

    public static int subterraneanBoreMaxYield() {
        try {
            int min = Holder.SPEC.isLoaded() ? Holder.SUBTERRANEAN_BORE_MIN_YIELD.get() : DEFAULT_BORE_MIN_YIELD;
            int max = Holder.SPEC.isLoaded() ? Holder.SUBTERRANEAN_BORE_MAX_YIELD.get() : DEFAULT_BORE_MAX_YIELD;
            return clampedBoreMaxYield(min, max);
        } catch (Throwable ignored) {
            return DEFAULT_BORE_MAX_YIELD;
        }
    }

    public static boolean magmaCoreScramEnabled() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.MAGMA_CORE_SCRAM_ENABLED.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean dwarvenOutpostAutomatonEnabled() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.DWARVEN_OUTPOST_AUTOMATON_ENABLED.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** Scales a boiler output amount by a percent. 100 returns the amount unchanged. */
    public static int scaleBoilerOutput(int baseMb, int percent) {
        if (baseMb <= 0) {
            return 0;
        }
        if (percent == 100) {
            return baseMb;
        }
        long scaled = (long) baseMb * percent / 100L;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, scaled));
    }

    public static int scaleBoilerOutput(int baseMb) {
        return scaleBoilerOutput(baseMb, steamBoilerOutputPercent());
    }

    /** Keeps the bore max yield at or above the min yield. */
    public static int clampedBoreMaxYield(int minYield, int maxYield) {
        return Math.max(minYield, maxYield);
    }
}
