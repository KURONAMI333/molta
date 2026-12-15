package com.kuronami.molta.logic;

/**
 * Closed-loop steam/water balance shared by the exhaust-steam condenser,
 * the boilers' condensate preheat bonus and the water intake.
 *
 * <p>Pure Java (no Minecraft types) so the balance can be unit-tested
 * without a game instance.
 *
 * <p>Closed loop: a boiler turns 1 mB of water into 5 mB of steam, a
 * processing machine turns consumed steam 1:1 into exhaust steam, and the
 * condenser turns exhaust steam back at {@link #STEAM_PER_CONDENSATE}:1
 * scaled by the cooling tier's recovery rate (80/85/95%). Raw (live) steam
 * fed straight into a condenser is capped at the indoor 80% rate, so the
 * water -> boiler -> steam -> condenser -> water cycle always loses water
 * and can never multiply it.
 */
public final class CondensateLoopLogic {

    /** Water intake rate of the water intake block. */
    public static final int WATER_INTAKE_RATE_MB_PER_TICK = 16;

    /** Base steam-to-condensate ratio of the condenser (5:1 before recovery). */
    public static final int STEAM_PER_CONDENSATE = 5;

    /** Hard cap on exhaust-steam recovery: below 100% so the loop can never gain water. */
    public static final int MAX_EXHAUST_RECOVERY_PERCENT = 95;

    /** Hard cap on raw (live) steam recovery, fixed at the base indoor rate. */
    public static final int MAX_RAW_STEAM_RECOVERY_PERCENT = 80;

    /** Fuel-efficiency divisor applied while a boiler runs on preheated condensate. */
    public static final double CONDENSATE_BURN_DIVISOR = 1.20;

    /** Base fuel-efficiency bonus (percent) of preheated condensate. */
    public static final int DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT = 20;

    /** Fractional-work denominator: recovery is applied in percent. */
    private static final int WORK_DENOMINATOR = STEAM_PER_CONDENSATE * 100;

    private CondensateLoopLogic() {
    }

    /** Where the condenser sits, which decides how much exhaust it recovers. */
    public enum CoolingTier {
        /** Enclosed indoors: 80% recovery. */
        INDOOR(80),
        /** Open to the sky: 85% recovery. */
        OPEN_AIR(85),
        /** Ice parked against the condenser: 95% recovery. */
        ICE_COOLED(95);

        private final int recoveryPercent;

        CoolingTier(int recoveryPercent) {
            this.recoveryPercent = recoveryPercent;
        }

        public int recoveryPercent() {
            return recoveryPercent;
        }
    }

    /**
     * Outcome of one condensing step.
     *
     * @param steamConsumedMb steam actually drained from the input tank
     * @param condensateProducedMb preheated condensate produced
     * @param nextRemainderAccumulator fractional work carried to the next step,
     *        in {@code steamMb * percent} units, always in {@code [0, 500)}
     */
    public record CondenseResult(int steamConsumedMb, int condensateProducedMb,
            int nextRemainderAccumulator) {
    }

    /**
     * Recovery percent for one step: exhaust steam uses the cooling tier,
     * live steam is capped at the indoor rate so the loop cannot gain water.
     */
    public static int effectiveRecoveryPercent(boolean isExhaustSteam, CoolingTier tier) {
        return effectiveRecoveryPercent(isExhaustSteam, tier, 100);
    }

    /**
     * Recovery percent with a bonus multiplier. Exhaust steam never exceeds
     * {@link #MAX_EXHAUST_RECOVERY_PERCENT} and raw steam never exceeds
     * {@link #MAX_RAW_STEAM_RECOVERY_PERCENT}, whatever the bonus.
     */
    public static int effectiveRecoveryPercent(boolean isExhaustSteam, CoolingTier tier, int recoveryBonusPercent) {
        int base = tier == null
                ? CoolingTier.INDOOR.recoveryPercent()
                : (isExhaustSteam ? tier.recoveryPercent() : CoolingTier.INDOOR.recoveryPercent());
        int scaled = scaleRecoveryPercent(base, recoveryBonusPercent);
        return isExhaustSteam
                ? Math.min(MAX_EXHAUST_RECOVERY_PERCENT, scaled)
                : Math.min(MAX_RAW_STEAM_RECOVERY_PERCENT, scaled);
    }

    /** Scales a recovery percent by a bonus, capped at the exhaust limit. 100 is unchanged. */
    public static int scaleRecoveryPercent(int basePercent, int bonusPercent) {
        if (basePercent <= 0) {
            return 0;
        }
        int bonus = Math.max(1, bonusPercent);
        long scaled = (long) basePercent * bonus / 100L;
        return (int) Math.max(1L, Math.min(MAX_EXHAUST_RECOVERY_PERCENT, scaled));
    }

    /**
     * Condense up to {@code inputSteamMb} of steam into condensate.
     *
     * <p>Fractional progress is preserved in {@code remainderAccumulator}
     * (steam-mB x percent units of the previous step), so long runs condense
     * at the exact tier rate instead of truncating every tick. When the
     * output tank ({@code waterRoomMb}) is nearly full, only the steam
     * needed for the condensate that fits is consumed.
     */
    public static CondenseResult condenseStep(int inputSteamMb, boolean isExhaustSteam,
            CoolingTier tier, int waterRoomMb, int remainderAccumulator) {
        return condenseStep(inputSteamMb, isExhaustSteam, tier, waterRoomMb, remainderAccumulator, 100);
    }

    /**
     * Condense up to {@code inputSteamMb} of steam into condensate with a
     * recovery bonus. See {@link #condenseStep(int, boolean, CoolingTier, int, int)}.
     */
    public static CondenseResult condenseStep(int inputSteamMb, boolean isExhaustSteam,
            CoolingTier tier, int waterRoomMb, int remainderAccumulator, int recoveryBonusPercent) {
        int input = Math.max(0, inputSteamMb);
        int room = Math.max(0, waterRoomMb);
        int remainder = Math.floorMod(remainderAccumulator, WORK_DENOMINATOR);
        int recovery = effectiveRecoveryPercent(isExhaustSteam, tier, recoveryBonusPercent);

        long work = remainder + (long) input * recovery;
        int producedUncapped = (int) (work / WORK_DENOMINATOR);
        int produced = Math.min(producedUncapped, room);
        if (producedUncapped == 0) {
            // Below one condensate unit: bank the fractional work and move on.
            return new CondenseResult(input, 0, (int) work);
        }
        if (produced <= 0) {
            return new CondenseResult(0, 0, remainder);
        }
        if (produced == producedUncapped) {
            return new CondenseResult(input, produced, (int) (work % WORK_DENOMINATOR));
        }
        // Output-limited: consume only the steam the produced condensate needs.
        long neededWork = (long) produced * WORK_DENOMINATOR - remainder;
        int consumed = (int) ((neededWork + recovery - 1) / recovery);
        int nextRemainder = (int) (remainder + (long) consumed * recovery
                - (long) produced * WORK_DENOMINATOR);
        return new CondenseResult(consumed, produced, nextRemainder);
    }

    /**
     * Fuel burn step for a boiler: with preheated condensate in the water
     * tank the same fuel step buys {@code 1.20x} runtime (and steam), so the
     * per-tick fuel consumption divides by {@link #CONDENSATE_BURN_DIVISOR}.
     */
    public static double effectiveBurnStep(double baseBurnStep, boolean usingCondensateWater) {
        return effectiveBurnStep(baseBurnStep, usingCondensateWater, DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT);
    }

    /**
     * Fuel burn step with a configurable condensate bonus. A bonus of
     * {@code 20} matches {@link #CONDENSATE_BURN_DIVISOR}; {@code 0} disables
     * the bonus and returns the base step.
     */
    public static double effectiveBurnStep(double baseBurnStep, boolean usingCondensateWater,
            int fuelBonusPercent) {
        if (baseBurnStep <= 0.0) {
            return 0.0;
        }
        if (!usingCondensateWater) {
            return baseBurnStep;
        }
        int bonus = Math.max(0, Math.min(100, fuelBonusPercent));
        if (bonus == 0) {
            return baseBurnStep;
        }
        if (bonus == DEFAULT_CONDENSATE_FUEL_BONUS_PERCENT) {
            return baseBurnStep / CONDENSATE_BURN_DIVISOR;
        }
        return baseBurnStep * 100.0 / (100.0 + bonus);
    }
}
