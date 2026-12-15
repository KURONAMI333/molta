package com.kuronami.molta.config;

import com.kuronami.molta.logic.CondensateLoopLogic;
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
    public static final int DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK =
            CondensateLoopLogic.WATER_INTAKE_RATE_MB_PER_TICK;
    public static final boolean DEFAULT_OVERPRESSURE_VENT_KNOCKBACK = true;
    public static final int DEFAULT_CONDENSER_RECOVERY_BONUS_PERCENT = 100;
    public static final int DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT =
            CondensateLoopLogic.DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT;
    public static final boolean DEFAULT_SUBTERRANEAN_BORE_INFINITE = false;
    public static final int DEFAULT_AUTOMATON_WORK_SPEED_PERCENT = 100;
    public static final boolean DEFAULT_AUTOMATON_MINER_ENABLED = true;
    public static final boolean DEFAULT_BUGGY_DRILL_ENABLED = true;
    public static final int DEFAULT_CORE_FORGING_TIME_PERCENT = 100;
    public static final boolean DEFAULT_TIN_ORE_ENABLED = true;
    public static final boolean DEFAULT_LEAD_ORE_ENABLED = true;

    private MoltaConfig() {
    }

    /** Spec holder, initialized lazily so this class stays usable without NeoForge on the classpath. */
    static final class Holder {
        private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

        static final ModConfigSpec.IntValue STEAM_BOILER_OUTPUT_PERCENT = BUILDER
                .comment("Steam output multiplier for boilers, as a percent. 100 is unchanged.")
                .defineInRange("steamBoilerOutputPercent", DEFAULT_BOILER_OUTPUT_PERCENT, 25, 400);
        static final ModConfigSpec.IntValue WATER_INTAKE_RATE_MB_PER_TICK = BUILDER
                .comment("Water the water intake pulls and pushes per tick, in mB.")
                .defineInRange("waterIntakeRateMbPerTick", DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK, 1, 256);
        static final ModConfigSpec.BooleanValue OVERPRESSURE_VENT_KNOCKBACK = BUILDER
                .comment("Overpressure vents knock nearby entities back. False keeps the bleed and effects only.")
                .define("overpressureVentKnockback", DEFAULT_OVERPRESSURE_VENT_KNOCKBACK);
        static final ModConfigSpec.IntValue CONDENSER_RECOVERY_BONUS_PERCENT = BUILDER
                .comment("Condenser recovery bonus as a percent. 100 is the base rate; exhaust stays capped at 95% and raw steam at 80%.")
                .defineInRange("condenserRecoveryBonusPercent", DEFAULT_CONDENSER_RECOVERY_BONUS_PERCENT, 25, 200);
        static final ModConfigSpec.IntValue CONDENSATE_FUEL_BONUS_PERCENT = BUILDER
                .comment("Fuel-efficiency bonus while a boiler runs on preheated condensate, as a percent. 20 is the base bonus, 0 disables it.")
                .defineInRange("condensateFuelBonusPercent", DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT, 0, 100);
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
        static final ModConfigSpec.BooleanValue SUBTERRANEAN_BORE_INFINITE = BUILDER
                .comment("Subterranean bores never deplete their reserves.")
                .define("subterraneanBoreInfinite", DEFAULT_SUBTERRANEAN_BORE_INFINITE);
        static final ModConfigSpec.BooleanValue MAGMA_CORE_SCRAM_ENABLED = BUILDER
                .comment("Magma core scrams after sustained overheating.")
                .define("magmaCoreScramEnabled", true);
        static final ModConfigSpec.BooleanValue DWARVEN_OUTPOST_AUTOMATON_ENABLED = BUILDER
                .comment("Dwarven steam outposts spawn a patrolling automaton.")
                .define("dwarvenOutpostAutomatonEnabled", true);
        static final ModConfigSpec.IntValue AUTOMATON_WORK_SPEED_PERCENT = BUILDER
                .comment("Automaton work speed as a percent. 100 is unchanged, 200 is twice as fast, 50 is half speed.")
                .defineInRange("automatonWorkSpeedPercent", DEFAULT_AUTOMATON_WORK_SPEED_PERCENT, 25, 400);
        static final ModConfigSpec.BooleanValue AUTOMATON_MINER_ENABLED = BUILDER
                .comment("Automaton miners may drill their marked area.")
                .define("automatonMinerEnabled", DEFAULT_AUTOMATON_MINER_ENABLED);
        static final ModConfigSpec.BooleanValue BUGGY_DRILL_ENABLED = BUILDER
                .comment("The dwarven buggy may run its tunnel drill.")
                .define("buggyDrillEnabled", DEFAULT_BUGGY_DRILL_ENABLED);
        static final ModConfigSpec.IntValue CORE_FORGING_TIME_PERCENT = BUILDER
                .comment("Magma core forging time as a percent of the recipe duration. 100 is unchanged, 25 is four times faster.")
                .defineInRange("coreForgingTimePercent", DEFAULT_CORE_FORGING_TIME_PERCENT, 25, 400);
        static final ModConfigSpec.BooleanValue TIN_ORE_ENABLED = BUILDER
                .comment("Tin ore generates in the world.")
                .define("tinOreEnabled", DEFAULT_TIN_ORE_ENABLED);
        static final ModConfigSpec.BooleanValue LEAD_ORE_ENABLED = BUILDER
                .comment("Lead ore generates in the world.")
                .define("leadOreEnabled", DEFAULT_LEAD_ORE_ENABLED);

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

    public static int waterIntakeRateMbPerTick() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.WATER_INTAKE_RATE_MB_PER_TICK.get()
                    : DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK;
        } catch (Throwable ignored) {
            return DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK;
        }
    }

    public static boolean overpressureVentKnockback() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.OVERPRESSURE_VENT_KNOCKBACK.get();
        } catch (Throwable ignored) {
            return DEFAULT_OVERPRESSURE_VENT_KNOCKBACK;
        }
    }

    public static int condenserRecoveryBonusPercent() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.CONDENSER_RECOVERY_BONUS_PERCENT.get()
                    : DEFAULT_CONDENSER_RECOVERY_BONUS_PERCENT;
        } catch (Throwable ignored) {
            return DEFAULT_CONDENSER_RECOVERY_BONUS_PERCENT;
        }
    }

    public static int condensateFuelBonusPercent() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.CONDENSATE_FUEL_BONUS_PERCENT.get()
                    : DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT;
        } catch (Throwable ignored) {
            return DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT;
        }
    }

    public static boolean subterraneanBoreInfinite() {
        try {
            return Holder.SPEC.isLoaded() && Holder.SUBTERRANEAN_BORE_INFINITE.get();
        } catch (Throwable ignored) {
            return DEFAULT_SUBTERRANEAN_BORE_INFINITE;
        }
    }

    public static int automatonWorkSpeedPercent() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.AUTOMATON_WORK_SPEED_PERCENT.get()
                    : DEFAULT_AUTOMATON_WORK_SPEED_PERCENT;
        } catch (Throwable ignored) {
            return DEFAULT_AUTOMATON_WORK_SPEED_PERCENT;
        }
    }

    public static boolean automatonMinerEnabled() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.AUTOMATON_MINER_ENABLED.get();
        } catch (Throwable ignored) {
            return DEFAULT_AUTOMATON_MINER_ENABLED;
        }
    }

    public static boolean buggyDrillEnabled() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.BUGGY_DRILL_ENABLED.get();
        } catch (Throwable ignored) {
            return DEFAULT_BUGGY_DRILL_ENABLED;
        }
    }

    public static int coreForgingTimePercent() {
        try {
            return Holder.SPEC.isLoaded() ? Holder.CORE_FORGING_TIME_PERCENT.get()
                    : DEFAULT_CORE_FORGING_TIME_PERCENT;
        } catch (Throwable ignored) {
            return DEFAULT_CORE_FORGING_TIME_PERCENT;
        }
    }

    public static boolean tinOreEnabled() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.TIN_ORE_ENABLED.get();
        } catch (Throwable ignored) {
            return DEFAULT_TIN_ORE_ENABLED;
        }
    }

    public static boolean leadOreEnabled() {
        try {
            return !Holder.SPEC.isLoaded() || Holder.LEAD_ORE_ENABLED.get();
        } catch (Throwable ignored) {
            return DEFAULT_LEAD_ORE_ENABLED;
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

    /** Condenser recovery percent after the bonus, capped at the exhaust limit (95%). */
    public static int scaleCondenserRecovery(int basePercent, int bonusPercent) {
        return CondensateLoopLogic.scaleRecoveryPercent(basePercent, bonusPercent);
    }

    /** Scales a duration in ticks by a percent: 100 keeps it, 25 makes it a quarter, 400 four times. */
    public static int scaleDurationPercent(int baseTicks, int percent) {
        if (baseTicks <= 0) {
            return 0;
        }
        int clampedPercent = Math.max(1, percent);
        if (clampedPercent == 100) {
            return baseTicks;
        }
        long scaled = (long) baseTicks * clampedPercent / 100L;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, scaled));
    }

    /** Scales a work interval by a speed percent: 100 keeps it, 200 halves it, 50 doubles it. */
    public static int scaleWorkInterval(int baseTicks, int percent) {
        if (baseTicks <= 0) {
            return 0;
        }
        int clampedPercent = Math.max(1, percent);
        if (clampedPercent == 100) {
            return baseTicks;
        }
        long scaled = (long) baseTicks * 100L / clampedPercent;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, scaled));
    }
}
