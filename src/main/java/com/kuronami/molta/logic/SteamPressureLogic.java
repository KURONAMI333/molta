package com.kuronami.molta.logic;

/**
 * Steam pressure in BAR from a machine tank fill (pure Java, no Minecraft types).
 *
 * <p>Ordinary steam tops out at 6 BAR plus bellows, superheated at 10 BAR.
 * {@link #MAX_BAR} clamps reported values only; segment pressure (raw BAR) and
 * band classification for overpressure venting use the unclamped value.
 * Heavy machines are happiest in a broad 2.0-5.0 BAR middle band; precision
 * machines only gain their bonus inside a narrow sweet spot.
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

    public static final double MAX_BAR = 12.0;
    public static final double SUPERHEATED_OVER_BAR = 10.5;
    public static final double NORMAL_OVERPRESSURE_BAR = 8.5;
    public static final double BELLOWS_BAR_PER_UNIT = 0.85;
    /** Bellows counted toward BAR; matches the machine-wide bellows cap of 2. */
    public static final int MAX_BELLOWS_FOR_BAR = 2;

    private SteamPressureLogic() {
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

    /** Band thresholds for one profile; {@code highEnd} is where HIGH ends. */
    public record BandRange(double optimalLow, double optimalHigh, double highEnd) {
    }

    public static BandRange bandRange(Profile profile, boolean superheated) {
        Profile effective = profile == null ? Profile.HEAVY : profile;
        if (effective == Profile.PRECISION) {
            return superheated
                    ? new BandRange(5.5, 7.5, SUPERHEATED_OVER_BAR)
                    : new BandRange(2.8, 4.5, NORMAL_OVERPRESSURE_BAR);
        }
        return superheated
                ? new BandRange(2.0, 5.0, SUPERHEATED_OVER_BAR)
                : new BandRange(2.0, 5.0, NORMAL_OVERPRESSURE_BAR);
    }

    public static Band classify(double bar, Profile profile, boolean superheated) {
        BandRange range = bandRange(profile, superheated);
        double value = Math.max(0.0, bar);
        if (value < range.optimalLow()) {
            return Band.LOW;
        }
        if (value <= range.optimalHigh()) {
            return Band.OPTIMAL;
        }
        if (value <= range.highEnd()) {
            return Band.HIGH;
        }
        return Band.OVERPRESSURE;
    }

    /** Speed multiplier for a band; HEAVY HIGH interpolates to the segment flag's cap. */
    public static double speedMultiplier(Band band, Profile profile, double bar, boolean superheated) {
        Profile effective = profile == null ? Profile.HEAVY : profile;
        Band effectiveBand = band == null ? Band.LOW : band;
        if (effective == Profile.PRECISION) {
            return switch (effectiveBand) {
                case LOW -> 0.80;
                case OPTIMAL -> 1.20;
                case HIGH -> 1.00;
                case OVERPRESSURE -> 0.90;
            };
        }
        return switch (effectiveBand) {
            case LOW -> 0.80;
            case OPTIMAL -> 1.00;
            case HIGH -> {
                BandRange range = bandRange(Profile.HEAVY, superheated);
                double t = Math.max(0.0, Math.min(1.0,
                        (bar - range.optimalHigh()) / (range.highEnd() - range.optimalHigh())));
                yield 1.00 + t * 0.60;
            }
            case OVERPRESSURE -> 1.35;
        };
    }

    /** Speed multiplier without an explicit steam flag; a value past the normal overpressure line reads as superheated. */
    public static double speedMultiplier(Band band, Profile profile, double bar) {
        return speedMultiplier(band, profile, bar, bar > NORMAL_OVERPRESSURE_BAR);
    }

    public static double speedMultiplier(double bar, Profile profile, boolean superheated) {
        return speedMultiplier(classify(bar, profile, superheated), profile, bar, superheated);
    }

    public static double steamEfficiencyMultiplier(Band band, Profile profile) {
        return profile == Profile.PRECISION && band == Band.OPTIMAL ? 0.80 : 1.00;
    }

    public static double steamEfficiencyMultiplier(double bar, Profile profile, boolean superheated) {
        return steamEfficiencyMultiplier(classify(bar, profile, superheated), profile);
    }

    public static boolean hasPrecisionBonus(Band band, Profile profile) {
        return profile == Profile.PRECISION && band == Band.OPTIMAL;
    }

    public static boolean hasPrecisionBonus(double bar, Profile profile, boolean superheated) {
        return hasPrecisionBonus(classify(bar, profile, superheated), profile);
    }

    /** Band-range label shown on hover (pure text, no Minecraft types). */
    public static String rangeLabel(Profile profile, boolean superheated) {
        BandRange range = bandRange(profile, superheated);
        if (profile == Profile.PRECISION) {
            return String.format("%.1f-%.1f BAR", range.optimalLow(), range.optimalHigh());
        }
        return String.format("%.1f-%.1f BAR", range.optimalHigh(), range.highEnd());
    }
}
