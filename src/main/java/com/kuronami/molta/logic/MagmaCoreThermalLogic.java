package com.kuronami.molta.logic;

/**
 * Thermal model of the Magma Core monument (pure Java, no Minecraft types).
 *
 * <p>The core starts at {@link #AMBIENT_K} and heats by
 * {@link #HEAT_PER_TICK_K} per tick while both geothermal fuel and water are
 * supplied. Optimal coolant pulls the temperature back towards
 * {@link #NOMINAL_K}, holding the forge band; without coolant a fuelled core
 * keeps climbing into the emergency band. Reaching {@link #SCRAM_K} triggers a
 * non-destructive emergency dump: the core vents, cools for
 * {@link #SCRAM_COOLDOWN_TICKS} ticks and can then be restarted.
 *
 * <p>Water is the working fluid, not a coolant: {@link #WATER_MB_PER_TICK} of
 * water becomes {@link #STEAM_OUTPUT_MB_PER_TICK} mB of superheated steam
 * ({@link #STEAM_PER_WATER}). No steam enters the core, so it can never
 * multiply its own output.
 *
 * <p>The forge band is {@link #BAND_MIN_K}..{@link #BAND_MAX_K}; inside it the
 * core is considered to sit at the nominal {@link #NOMINAL_K} forging
 * temperature (see {@link #forgeTemperatureK(int)}), which is what the
 * moltanium core-forging recipe requires.
 */
public final class MagmaCoreThermalLogic {

    public static final int AMBIENT_K = 300;
    public static final int NOMINAL_K = 1600;
    public static final int BAND_MIN_K = 1550;
    public static final int BAND_MAX_K = 1700;
    public static final int SCRAM_K = 2000;
    public static final int SCRAM_COOLDOWN_TICKS = 200;

    /** Temperature gained per tick while water and fuel are supplied. */
    public static final int HEAT_PER_TICK_K = 10;
    /** Slow loss towards ambient when the core is neither fuelled nor cooled. */
    public static final int PASSIVE_COOL_PER_TICK_K = 2;
    /** Cooling per tick above nominal with optimal coolant. */
    public static final int COOLANT_COOL_PER_TICK_K = 14;
    /** Emergency dump cooling per tick during the SCRAM cooldown. */
    public static final int SCRAM_COOL_PER_TICK_K = 12;

    /** Water drawn per tick to drive the reaction and the steam output. */
    public static final int WATER_MB_PER_TICK = 128;
    /** Geothermal fuel drawn per tick to drive the reaction. */
    public static final int THERMAL_FUEL_MB_PER_TICK = 2;
    /** Optimal coolant drawn per tick while cooling. */
    public static final int COOLANT_MB_PER_TICK = 8;
    /** Superheated steam produced per tick at full water supply. */
    public static final int STEAM_OUTPUT_MB_PER_TICK = 320;
    /** Steam made per mB of water: 128 mB water becomes 320 mB superheated steam. */
    public static final double STEAM_PER_WATER = 2.5D;

    /** Cooling medium available to the core. */
    public enum Coolant {
        NONE,
        COOLANT
    }

    /** One tick of the thermal model. */
    public record StepResult(int temperatureK, int scramCooldownTicks, boolean forging,
            boolean overclock, boolean scramTriggered) {
    }

    private MagmaCoreThermalLogic() {
    }

    /**
     * Advances the thermal model one tick.
     *
     * @param temperatureK       current core temperature
     * @param scramCooldownTicks remaining emergency cooldown (0 when running)
     * @param waterSupplied      water was available this tick
     * @param fuelSupplied       geothermal fuel was consumed this tick
     * @param coolant            cooling medium available this tick
     */
    public static StepResult step(int temperatureK, int scramCooldownTicks,
            boolean waterSupplied, boolean fuelSupplied, Coolant coolant) {
        int temperature = clamp(AMBIENT_K, SCRAM_K, temperatureK);
        int cooldown = Math.max(0, scramCooldownTicks);
        if (cooldown > 0) {
            int cooled = Math.max(AMBIENT_K, temperature - SCRAM_COOL_PER_TICK_K);
            return new StepResult(cooled, cooldown - 1, false, false, false);
        }
        boolean heating = waterSupplied && fuelSupplied;
        int delta = heating ? HEAT_PER_TICK_K : -PASSIVE_COOL_PER_TICK_K;
        if (temperature > NOMINAL_K && coolant != Coolant.NONE) {
            delta -= COOLANT_COOL_PER_TICK_K;
        }
        temperature = clamp(AMBIENT_K, SCRAM_K, temperature + delta);
        boolean scramTriggered = temperature >= SCRAM_K;
        if (scramTriggered) {
            temperature = SCRAM_K;
            cooldown = SCRAM_COOLDOWN_TICKS;
        }
        boolean forging = !scramTriggered && temperature >= BAND_MIN_K;
        boolean overclock = !scramTriggered && temperature > BAND_MAX_K;
        return new StepResult(temperature, cooldown, forging, overclock, scramTriggered);
    }

    /** Superheated steam produced from {@code waterMb} of water (0 when no water is used). */
    public static int steamFromWaterMb(int waterMb) {
        if (waterMb <= 0) {
            return 0;
        }
        return (int) Math.round(waterMb * STEAM_PER_WATER);
    }

    /**
     * Temperature the core presents to core-forging recipes. Inside the forge
     * band (or above it) the core counts as at least the nominal
     * {@link #NOMINAL_K}, so a 1,600 K recipe runs anywhere in the band while
     * the raw temperature drives the display and the overclock animation.
     */
    public static int forgeTemperatureK(int temperatureK) {
        if (temperatureK < BAND_MIN_K) {
            return temperatureK;
        }
        return Math.max(NOMINAL_K, temperatureK);
    }

    /** True inside the stable forge band (both ends inclusive). */
    public static boolean isForgeBand(int temperatureK) {
        return temperatureK >= BAND_MIN_K && temperatureK <= BAND_MAX_K;
    }

    /** True when the temperature is in the emergency range that dumps the core. */
    public static boolean isEmergency(int temperatureK) {
        return temperatureK >= SCRAM_K;
    }

    /** Fills {@code [0,1]} across ambient..SCRAM for gauges and HUD bars. */
    public static float heatFraction(int temperatureK) {
        float span = SCRAM_K - AMBIENT_K;
        return clamp01((temperatureK - AMBIENT_K) / span);
    }

    private static int clamp(int min, int max, int value) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
