package com.kuronami.molta.logic;

/**
 * Steam pressure in BAR from a machine tank fill (pure Java, no Minecraft types).
 *
 * <p>Ordinary steam tops out at 6 BAR plus bellows, superheated at 10 BAR.
 * Heavy machines are happiest in a broad middle band; precision machines only
 * gain their bonus inside a narrow sweet spot.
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

    public static final double MAX_BAR = 10.0;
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

    public static Band classify(double bar, Profile profile, boolean superheated) {
        Profile effective = profile == null ? Profile.HEAVY : profile;
        double value = Math.max(0.0, Math.min(MAX_BAR, bar));
        if (effective == Profile.HEAVY) {
            if (value < 1.5) {
                return Band.LOW;
            }
            if (value <= 4.5) {
                return Band.OPTIMAL;
            }
            if (value <= 8.8) {
                return Band.HIGH;
            }
            return Band.OVERPRESSURE;
        }
        double sweetLow = superheated ? 5.0 : 2.5;
        double sweetHigh = superheated ? 7.5 : 4.8;
        if (value < sweetLow) {
            return Band.LOW;
        }
        if (value <= sweetHigh) {
            return Band.OPTIMAL;
        }
        if (value <= 8.2) {
            return Band.HIGH;
        }
        return Band.OVERPRESSURE;
    }

    /** Speed multiplier for a band; {@code bar} only interpolates the HEAVY high band. */
    public static double speedMultiplier(Band band, Profile profile, double bar) {
        Profile effective = profile == null ? Profile.HEAVY : profile;
        Band effectiveBand = band == null ? Band.LOW : band;
        if (effective == Profile.PRECISION) {
            return switch (effectiveBand) {
                case LOW -> 0.85;
                case OPTIMAL -> 1.15;
                case HIGH -> 1.00;
                case OVERPRESSURE -> 0.90;
            };
        }
        return switch (effectiveBand) {
            case LOW -> 0.85;
            case OPTIMAL -> 1.00;
            case HIGH -> {
                double t = Math.max(0.0, Math.min(1.0, (bar - 4.5) / (8.8 - 4.5)));
                yield 1.00 + t * 0.45;
            }
            case OVERPRESSURE -> 1.25;
        };
    }

    public static double speedMultiplier(double bar, Profile profile, boolean superheated) {
        return speedMultiplier(classify(bar, profile, superheated), profile, bar);
    }

    public static double steamEfficiencyMultiplier(Band band, Profile profile) {
        return profile == Profile.PRECISION && band == Band.OPTIMAL ? 0.85 : 1.00;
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
        if (profile == Profile.PRECISION) {
            return superheated ? "5.0-7.5 BAR" : "2.5-4.8 BAR";
        }
        return "4.5-8.8 BAR";
    }
}
