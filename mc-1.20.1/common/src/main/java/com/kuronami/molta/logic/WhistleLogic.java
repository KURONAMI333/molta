package com.kuronami.molta.logic;

/**
 * Steam whistle rules (pure Java, no Minecraft types): monitor modes, the
 * 40-tick cooldown, and twelve-semitone pitch selection.
 */
public final class WhistleLogic {

    public static final int COOLDOWN_TICKS = 40;
    public static final int SEMITONE_COUNT = 12;
    public static final int FULL_THRESHOLD_PCT = 95;
    public static final int EMPTY_THRESHOLD_PCT = 5;

    public enum Mode {
        FULL, EMPTY, COMPLETE, REDSTONE
    }

    private WhistleLogic() {
    }

    /** Pitch factor for a semitone offset in [0, 11]; semitone 6 is unity. */
    public static float semitoneToPitch(int semitone) {
        int clamped = Math.max(0, Math.min(SEMITONE_COUNT - 1, semitone));
        return (float) Math.pow(2.0, (clamped - 6) / 12.0);
    }

    /** Next semitone, wrapping after 11 back to 0. */
    public static int nextSemitone(int semitone) {
        int clamped = Math.max(0, Math.min(SEMITONE_COUNT - 1, semitone));
        return (clamped + 1) % SEMITONE_COUNT;
    }

    /** Next monitor mode in declaration order, wrapping REDSTONE to FULL. */
    public static Mode nextMode(Mode mode) {
        Mode[] modes = Mode.values();
        return modes[(mode.ordinal() + 1) % modes.length];
    }

    /**
     * True when {@code mode} fires for the given monitored fill percent,
     * machine-complete flag, and redstone-power flag. Callers combine this
     * with the cooldown: a trigger only blasts when the cooldown has elapsed.
     */
    public static boolean shouldTrigger(Mode mode, int fillPct, boolean complete, boolean redstonePowered) {
        return switch (mode) {
            case FULL -> fillPct >= FULL_THRESHOLD_PCT;
            case EMPTY -> fillPct <= EMPTY_THRESHOLD_PCT;
            case COMPLETE -> complete;
            case REDSTONE -> redstonePowered;
        };
    }

    /** True when a blast may fire now: condition met and cooldown elapsed. */
    public static boolean shouldBlast(Mode mode, int fillPct, boolean complete, boolean redstonePowered,
            int cooldownTicks) {
        return cooldownTicks <= 0 && shouldTrigger(mode, fillPct, complete, redstonePowered);
    }
}
