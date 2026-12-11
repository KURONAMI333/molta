package com.kuronami.molta.logic;

/**
 * Steam-gear balance rules (pure Java, no Minecraft types): the worn steam
 * backtank's capacity and charge rate, and the steam costs / cooldowns of
 * the grapple, sonar hammer, greaves dash, goggles and boots.
 */
public final class SteamGearLogic {

    /** Steam the worn backtank holds, in mB. */
    public static final int BACKTANK_CAPACITY_MB = 24_000;
    /** Steam moved per tick while charging a backtank, in mB. */
    public static final int CHARGE_RATE_MB_PER_TICK = 200;
    /** Grapple reach, in blocks. */
    public static final double GRAPPLE_RANGE = 28.0;
    /** Steam one grapple shot costs, in mB. */
    public static final int GRAPPLE_COST_MB = 200;
    /** Grapple cooldown, in ticks (1.5 s). */
    public static final int GRAPPLE_COOLDOWN_TICKS = 30;
    /** Sonar scan radius, in blocks. */
    public static final int SONAR_RADIUS = 12;
    /** Steam one sonar ping costs, in mB. */
    public static final int SONAR_COST_MB = 400;
    /** Sonar hammer cooldown, in ticks (15 s, forced). */
    public static final int SONAR_COOLDOWN_TICKS = 300;
    /** How long a sonar ping highlights ores, in ticks (4 s). */
    public static final int SONAR_HIGHLIGHT_TICKS = 80;
    /** Steam one greaves dash costs, in mB. */
    public static final int DASH_COST_MB = 150;
    /** Greaves dash cooldown, in ticks (3 s). */
    public static final int DASH_COOLDOWN_TICKS = 60;
    /** Steam the boots burn per tick while in lava or on fire, in mB. */
    public static final int BOOTS_LAVA_COST_MB_PER_TICK = 4;

    private SteamGearLogic() {
    }

    /** Clamps a steam amount into {@code [0, BACKTANK_CAPACITY_MB]}. */
    public static int clampSteam(int steamMb) {
        return Math.max(0, Math.min(BACKTANK_CAPACITY_MB, steamMb));
    }

    /** Free space left in a backtank holding {@code steamMb}. */
    public static int spaceLeft(int steamMb) {
        return BACKTANK_CAPACITY_MB - clampSteam(steamMb);
    }

    /** True when a backtank holding {@code steamMb} can pay {@code costMb}. */
    public static boolean canAfford(int steamMb, int costMb) {
        return costMb >= 0 && clampSteam(steamMb) >= costMb;
    }

    /** Steam left after paying {@code costMb}; unchanged when unaffordable. */
    public static int afterConsume(int steamMb, int costMb) {
        int current = clampSteam(steamMb);
        return canAfford(current, costMb) ? current - costMb : current;
    }

    /**
     * Steam actually moved in one charge tick: limited by the charge rate,
     * the source tank's amount and the backtank's free space.
     */
    public static int chargeAmount(int sourceMb, int backtankMb) {
        return chargeAmount(sourceMb, backtankMb, CHARGE_RATE_MB_PER_TICK);
    }

    /** As {@link #chargeAmount(int, int)} with an explicit per-tick rate. */
    public static int chargeAmount(int sourceMb, int backtankMb, int rateMbPerTick) {
        return Math.max(0, Math.min(rateMbPerTick,
                Math.min(Math.max(0, sourceMb), spaceLeft(backtankMb))));
    }

    /** True when a cooldown with {@code remainingTicks} left permits use. */
    public static boolean isReady(int remainingTicks) {
        return remainingTicks <= 0;
    }
}
