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

    /** Extra heat per tick while a forge recipe is actively running. */
    public static final int FORGE_LOAD_HEAT_PER_TICK_K = 4;
    /** Above this temperature the overclock throttle returns to full coolant flow. */
    public static final int OVERCLOCK_FULL_COOL_THRESHOLD_K = 1780;
    /** Above this temperature the razor throttle engages its high cooling rate. */
    public static final int RAZOR_HEAT_THRESHOLD_K = 1880;
    public static final int OVERCLOCK_SOFT_COOL_K = 8;
    public static final int RAZOR_SOFT_COOL_K = 6;
    /** Cooling rate above {@link #RAZOR_HEAT_THRESHOLD_K} in RAZOR mode: holds 1,880 K idle (+10-12=-2) but climbs under forge load (+14-12=+2). */
    public static final int RAZOR_HIGH_COOL_K = 12;
    /** Speed multiplier for a core running hot past the forge band. */
    public static final double OVERCLOCK_FORGE_SPEED_MULTIPLIER = 2.0D;
    /** Superheated steam output multiplier for a core running hot past the forge band. */
    public static final double OVERCLOCK_STEAM_MULTIPLIER = 1.5D;
    public static final float OVERCLOCK_BONUS_CHANCE = 0.20F;
    public static final float RAZOR_BONUS_CHANCE = 0.35F;
    public static final int RAZOR_BONUS_THRESHOLD_K = 1850;

    /** Cooling medium available to the core. */
    public enum Coolant {
        NONE,
        COOLANT
    }

    /** Coolant throttle setting chosen by the player on the Magma Core. */
    public enum CoolantThrottle {
        /** Full coolant flow: the core is held at the safe nominal temperature. */
        SAFE("safe", 1.0F),
        /** 60 % flow: the core settles around 1 780 K for faster forging. */
        OVERCLOCK("overclock", 0.6F),
        /** 35 % flow: the core creeps up to the razor edge just under SCRAM. */
        RAZOR("razor", 0.35F),
        /** No coolant at all: the core climbs to SCRAM. */
        OFF("off", 0.0F);

        private final String key;
        private final float flow;

        CoolantThrottle(String key, float flow) {
            this.key = key;
            this.flow = flow;
        }

        public String key() {
            return key;
        }

        public float coolantFlow() {
            return flow;
        }

        public CoolantThrottle next() {
            CoolantThrottle[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        public static CoolantThrottle byKey(String key) {
            for (CoolantThrottle value : values()) {
                if (value.key.equals(key)) {
                    return value;
                }
            }
            return SAFE;
        }

        public static CoolantThrottle byOrdinal(int ordinal) {
            CoolantThrottle[] values = values();
            if (ordinal < 0 || ordinal >= values.length) {
                return SAFE;
            }
            return values[ordinal];
        }
    }

    /** One tick of the thermal model. */
    public record StepResult(int temperatureK, int scramCooldownTicks, boolean forging,
            boolean overclock, boolean scramTriggered) {
    }

    private MagmaCoreThermalLogic() {
    }

    /**
     * Advances the thermal model one tick with the safe default throttle and no
     * forge load (the original five-argument behaviour).
     *
     * @param temperatureK       current core temperature
     * @param scramCooldownTicks remaining emergency cooldown (0 when running)
     * @param waterSupplied      water was available this tick
     * @param fuelSupplied       geothermal fuel was consumed this tick
     * @param coolant            cooling medium available this tick
     */
    public static StepResult step(int temperatureK, int scramCooldownTicks,
            boolean waterSupplied, boolean fuelSupplied, Coolant coolant) {
        return step(temperatureK, scramCooldownTicks, waterSupplied, fuelSupplied, coolant,
                false, CoolantThrottle.SAFE);
    }

    /**
     * Advances the thermal model one tick with a forge-load heat and a coolant
     * throttle.
     *
     * @param forgingActive true while a forge recipe is running; adds
     *                      {@link #FORGE_LOAD_HEAT_PER_TICK_K} K per heating tick
     * @param throttle      coolant throttle chosen on the core GUI
     */
    public static StepResult step(int temperatureK, int scramCooldownTicks,
            boolean waterSupplied, boolean fuelSupplied, Coolant coolant,
            boolean forgingActive, CoolantThrottle throttle) {
        int temperature = clamp(AMBIENT_K, SCRAM_K, temperatureK);
        int cooldown = Math.max(0, scramCooldownTicks);
        if (cooldown > 0) {
            int cooled = Math.max(AMBIENT_K, temperature - SCRAM_COOL_PER_TICK_K);
            return new StepResult(cooled, cooldown - 1, false, false, false);
        }
        boolean heating = waterSupplied && fuelSupplied;
        int delta = heating ? HEAT_PER_TICK_K : -PASSIVE_COOL_PER_TICK_K;
        if (heating && forgingActive) {
            delta += FORGE_LOAD_HEAT_PER_TICK_K;
        }
        delta -= coolingPerTick(temperature, coolant, throttle);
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

    /** Kelvin removed per tick by the coolant under the given throttle. */
    public static int coolingPerTick(int temperatureK, Coolant coolant, CoolantThrottle throttle) {
        if (coolant == null || coolant == Coolant.NONE) {
            return 0;
        }
        CoolantThrottle effective = throttle == null ? CoolantThrottle.SAFE : throttle;
        return switch (effective) {
            case SAFE -> temperatureK > NOMINAL_K ? COOLANT_COOL_PER_TICK_K : 0;
            case OVERCLOCK -> temperatureK > OVERCLOCK_FULL_COOL_THRESHOLD_K
                    ? COOLANT_COOL_PER_TICK_K
                    : (temperatureK > NOMINAL_K ? OVERCLOCK_SOFT_COOL_K : 0);
            case RAZOR -> temperatureK > RAZOR_HEAT_THRESHOLD_K
                    ? RAZOR_HIGH_COOL_K
                    : (temperatureK > NOMINAL_K ? RAZOR_SOFT_COOL_K : 0);
            case OFF -> 0;
        };
    }

    /** Coolant mB drawn per tick while the throttle is actually cooling. */
    public static int coolantDrainMb(CoolantThrottle throttle) {
        CoolantThrottle effective = throttle == null ? CoolantThrottle.SAFE : throttle;
        if (effective == CoolantThrottle.OFF) {
            return 0;
        }
        return Math.max(1, Math.round(COOLANT_MB_PER_TICK * effective.coolantFlow()));
    }

    /** Forge speed factor: 2x above the forge band (overclock), 1x in band, 0 below. */
    public static double forgeSpeedMultiplier(int temperatureK) {
        if (temperatureK > BAND_MAX_K) {
            return OVERCLOCK_FORGE_SPEED_MULTIPLIER;
        }
        if (temperatureK >= BAND_MIN_K) {
            return 1.0D;
        }
        return 0.0D;
    }

    /** Superheated steam output factor: 1.5x above the forge band, 1x otherwise. */
    public static double steamOutputMultiplier(int temperatureK) {
        return temperatureK > BAND_MAX_K ? OVERCLOCK_STEAM_MULTIPLIER : 1.0D;
    }

    /** Chance of an extra output while forging at overclock or razor temperatures. */
    public static float overclockBonusChance(int temperatureK) {
        if (temperatureK >= RAZOR_BONUS_THRESHOLD_K) {
            return RAZOR_BONUS_CHANCE;
        }
        if (temperatureK > BAND_MAX_K) {
            return OVERCLOCK_BONUS_CHANCE;
        }
        return 0.0F;
    }

    /** Comparator signal of the core temperature: 0 at ambient, 15 at SCRAM. */
    public static int comparatorOutput(int temperatureK) {
        return clamp(0, 15, Math.round(heatFraction(temperatureK) * 15.0F));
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
