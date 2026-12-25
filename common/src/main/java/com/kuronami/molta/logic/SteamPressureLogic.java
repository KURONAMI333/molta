package com.kuronami.molta.logic;

/**
 * Steam pressure in BAR from a machine tank fill (pure Java, no Minecraft types).
 *
 * <p>One three-band model for every machine, heavy or precision:
 * <ul>
 *   <li>{@link Band#LOW} (below 1.0 BAR): starved, the machine runs slower.</li>
 *   <li>{@link Band#OPTIMAL} (1.0-5.9 BAR, green): ordinary running, x1.0.</li>
 *   <li>{@link Band#HIGH} (6.0-8.9 BAR, orange): high-pressure boost, rising
 *       from x1.0 to x1.5.</li>
 *   <li>{@link Band#OVERPRESSURE} (9.0 BAR and up, red): the safety valve and
 *       pressure regulator band.</li>
 * </ul>
 *
 * <p>{@link #MAX_BAR} clamps reported values only; segment pressure (raw BAR)
 * and band classification for overpressure venting use the unclamped value.
 * The {@link Profile} enum is kept so existing machine and GUI call sites
 * compile unchanged, but it no longer changes the bands.
 */
public final class SteamPressureLogic {

    public enum Profile {
        HEAVY,
        PRECISION
    }

    public enum Band {
        LOW,
        OPTIMAL,
        HIGH,
        OVERPRESSURE
    }

    /**
     * Outcome of checking a machine's live pressure against a recipe's optional
     * {@code minBar} / {@code maxBar} window ({@code <= 0} disables a bound).
     */
    public enum PressureGate {
        OK,
        TOO_LOW,
        TOO_HIGH
    }

    private static final double PRESSURE_EPSILON = 1.0e-4;

    public static final double MAX_BAR = 12.0;
    public static final double BELLOWS_BAR_PER_UNIT = 0.85;
    /** Bellows counted toward BAR; matches the machine-wide bellows cap of 2. */
    public static final int MAX_BELLOWS_FOR_BAR = 2;

    /** Below this the machine is starved. */
    public static final double STARVED_BAR = 1.0;
    /** Start of the orange high-pressure boost. */
    public static final double BOOST_BAR = 6.0;
    /** Start of the red overpressure band. */
    public static final double OVERPRESSURE_BAR = 9.0;
    /** Speed cap at the top of the boost band. */
    public static final double BOOST_MAX_MULTIPLIER = 1.5;
    /** Speed multiplier while starved. */
    public static final double STARVED_MULTIPLIER = 0.5;
    /** Extra byproduct yield while the machine runs in the high boost band or above. */
    public static final float OVERDRIVE_BYPRODUCT_BONUS = 0.15F;

    private SteamPressureLogic() {
    }

    /** Byproduct bonus for a pressure value: +0.15 from the boost band (6.0 BAR) up, else 0. */
    public static float overdriveByproductBonus(double bar) {
        return bar >= BOOST_BAR ? OVERDRIVE_BYPRODUCT_BONUS : 0.0F;
    }

    public static double computeBar(int amountMb, int capacityMb, boolean superheated,
            int bellowsCount, double regulatorCapBar) {
        if (capacityMb <= 0 || amountMb <= 0) {
            return 0.0;
        }
        double ratio = Math.max(0.0, Math.min(1.0, amountMb / (double) capacityMb));
        double baseMax = superheated ? 10.0 : 6.0;
        double raw = ratio * baseMax
                + Math.min(MAX_BELLOWS_FOR_BAR, Math.max(0, bellowsCount)) * BELLOWS_BAR_PER_UNIT;
        if (regulatorCapBar > 0.0) {
            raw = Math.min(raw, regulatorCapBar);
        }
        return Math.max(0.0, Math.min(MAX_BAR, raw));
    }

    /** Kept for call sites that still build a range; the three bands ignore the profile. */
    public record BandRange(double optimalLow, double optimalHigh, double highEnd) {
    }

    public static BandRange bandRange(Profile profile, boolean superheated) {
        return new BandRange(STARVED_BAR, BOOST_BAR, OVERPRESSURE_BAR);
    }

    public static Band classify(double bar, Profile profile, boolean superheated) {
        double value = Math.max(0.0, bar);
        if (value < STARVED_BAR) {
            return Band.LOW;
        }
        if (value < BOOST_BAR) {
            return Band.OPTIMAL;
        }
        if (value < OVERPRESSURE_BAR) {
            return Band.HIGH;
        }
        return Band.OVERPRESSURE;
    }

    /** Boost multiplier for a BAR value: 1.0 below 6 BAR, rising to 1.5 at 9 BAR. */
    public static double boostMultiplier(double bar) {
        double t = (Math.max(0.0, bar) - BOOST_BAR) / (OVERPRESSURE_BAR - BOOST_BAR);
        return 1.0 + Math.max(0.0, Math.min(1.0, t)) * (BOOST_MAX_MULTIPLIER - 1.0);
    }

    public static double speedMultiplier(Band band, Profile profile, double bar, boolean superheated) {
        Band effective = band == null ? classify(bar, profile, superheated) : band;
        return switch (effective) {
            case LOW -> STARVED_MULTIPLIER;
            case OPTIMAL -> 1.0;
            case HIGH, OVERPRESSURE -> boostMultiplier(bar);
        };
    }

    /** Speed multiplier without an explicit steam flag. */
    public static double speedMultiplier(Band band, Profile profile, double bar) {
        return speedMultiplier(band, profile, bar, false);
    }

    public static double speedMultiplier(double bar, Profile profile, boolean superheated) {
        return speedMultiplier(classify(bar, profile, superheated), profile, bar, superheated);
    }

    public static double steamEfficiencyMultiplier(Band band, Profile profile) {
        return 1.0;
    }

    public static double steamEfficiencyMultiplier(double bar, Profile profile, boolean superheated) {
        return 1.0;
    }

    public static boolean hasPrecisionBonus(Band band, Profile profile) {
        return false;
    }

    public static boolean hasPrecisionBonus(double bar, Profile profile, boolean superheated) {
        return false;
    }

    /** Short label of the useful pressure span, shown on hover in the GUI and recipe viewers. */
    public static String rangeLabel(Profile profile, boolean superheated) {
        return String.format("%.1f-%.1f BAR", STARVED_BAR, OVERPRESSURE_BAR - 0.1);
    }

    /** True when a recipe specifies a lower bound, an upper bound, or both. */
    public static boolean hasPressureRequirement(float minBar, float maxBar) {
        return minBar > 0.0F || maxBar > 0.0F;
    }

    /**
     * Checks live steam pressure against a recipe's optional {@code minBar} / {@code maxBar} window.
     * Bounds {@code <= 0} are ignored so legacy recipes remain unrestricted.
     */
    public static PressureGate evaluateRecipePressure(double currentBar, float minBar, float maxBar) {
        if (minBar > 0.0F && currentBar + PRESSURE_EPSILON < minBar) {
            return PressureGate.TOO_LOW;
        }
        if (maxBar > 0.0F && currentBar - PRESSURE_EPSILON > maxBar) {
            return PressureGate.TOO_HIGH;
        }
        return PressureGate.OK;
    }

    /** Human-readable BAR window for JEI, EMI, and Jade badges (empty when unrestricted). */
    public static String formatPressureRequirement(float minBar, float maxBar) {
        if (minBar > 0.0F && maxBar > 0.0F) {
            return String.format(java.util.Locale.ROOT, "%.1f-%.1f BAR", minBar, maxBar);
        }
        if (minBar > 0.0F) {
            return String.format(java.util.Locale.ROOT, ">= %.1f BAR", minBar);
        }
        if (maxBar > 0.0F) {
            return String.format(java.util.Locale.ROOT, "<= %.1f BAR", maxBar);
        }
        return "";
    }
}
