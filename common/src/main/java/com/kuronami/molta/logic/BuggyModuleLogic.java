package com.kuronami.molta.logic;

/**
 * Modular steam buggy rules (pure Java, no Minecraft types): steam jump
 * impulse curve, front 3x3 tunnel drill safety geometry, tank capacity and
 * sonar tower constants. Distances are in blocks, speeds in blocks per tick
 * and steam in mB.
 */
public final class BuggyModuleLogic {

    // -- steam jump ----------------------------------------------------------

    /** Steam spent per jump, in mB. */
    public static final int JUMP_STEAM_COST_MB = 400;
    /** Ticks before the jump can fire again (3 s). */
    public static final int JUMP_COOLDOWN_TICKS = 60;
    /** Largest upward velocity a full-power jump gives, in blocks per tick. */
    public static final double JUMP_MAX_VERTICAL_VELOCITY = 0.68D;
    /** Largest forward velocity a full-power jump adds, in blocks per tick. */
    public static final double JUMP_MAX_FORWARD_BOOST = 0.38D;
    /** Smallest fraction of the maximum impulse at zero charge. */
    private static final double JUMP_MIN_FRACTION = 0.3D;

    // -- tunnel drill --------------------------------------------------------

    /** Top speed while the drill is spinning, in blocks per tick. */
    public static final double DRILL_MAX_SPEED_BPT = 0.20D;
    /** Extra steam the drill burns per active tick, in mB. */
    public static final int DRILL_EXTRA_STEAM_PER_TICK = 16;
    /** Blocks at or above this hardness are never drilled. */
    public static final float DRILL_MAX_BLOCK_HARDNESS = 50.0F;

    // -- fluid tank ----------------------------------------------------------

    /** Capacity of the tank module, in mB. */
    public static final int TANK_MODULE_CAPACITY_MB = 64_000;

    // -- sonar tower ---------------------------------------------------------

    /** Ticks between sonar sweeps while ridden. */
    public static final int SONAR_INTERVAL_TICKS = 160;
    /** Sonar sweep radius, in blocks. */
    public static final int SONAR_RADIUS = 14;
    /** Steam spent per sonar sweep, in mB. */
    public static final int SONAR_STEAM_COST_MB = 120;

    private BuggyModuleLogic() {
    }

    // -- steam jump ----------------------------------------------------------

    /** Clamps a jump charge into {@code [0, 100]}. */
    public static int clampJumpPower(int jumpPower) {
        return Math.max(0, Math.min(100, jumpPower));
    }

    /** Upward velocity for a jump charge 0..100; grows smoothly to the maximum. */
    public static double computeJumpVerticalVelocity(int jumpPower) {
        double t = clampJumpPower(jumpPower) / 100.0D;
        return JUMP_MAX_VERTICAL_VELOCITY * (JUMP_MIN_FRACTION + (1.0D - JUMP_MIN_FRACTION) * t);
    }

    /** Forward velocity for a jump charge 0..100; grows smoothly to the maximum. */
    public static double computeJumpForwardBoost(int jumpPower) {
        double t = clampJumpPower(jumpPower) / 100.0D;
        return JUMP_MAX_FORWARD_BOOST * (JUMP_MIN_FRACTION + (1.0D - JUMP_MIN_FRACTION) * t);
    }

    // -- cardinal snapping ---------------------------------------------------

    /** Snaps a yaw (degrees, any range) to the nearest of 0 / 90 / 180 / 270. */
    public static float snapYawToCardinal(float yaw) {
        float normalized = yaw % 360.0F;
        if (normalized < 0.0F) {
            normalized += 360.0F;
        }
        int quadrant = Math.round(normalized / 90.0F) % 4;
        return quadrant * 90.0F;
    }

    /**
     * Cardinal index of a yaw: 0 = +Z (south), 1 = -X (west),
     * 2 = -Z (north), 3 = +X (east), matching Minecraft's yaw convention.
     */
    public static int cardinalIndex(float yaw) {
        return Math.round(snapYawToCardinal(yaw) / 90.0F) % 4;
    }

    private static int[] forwardVector(int cardinalIndex) {
        return switch (Math.floorMod(cardinalIndex, 4)) {
            case 0 -> new int[]{0, 0, 1};
            case 1 -> new int[]{-1, 0, 0};
            case 2 -> new int[]{0, 0, -1};
            default -> new int[]{1, 0, 0};
        };
    }

    /**
     * Relative offsets of the 3x3 tunnel face one block ahead: width 3
     * (side offsets -1..1) and height 3 ({@code y = 0..2}), ordered by
     * height then side.
     */
    public static int[][] drillFaceOffsets(int cardinalIndex) {
        int[] forward = forwardVector(cardinalIndex);
        int[] side = {forward[2], 0, -forward[0]};
        int[][] offsets = new int[9][];
        int i = 0;
        for (int y = 0; y <= 2; y++) {
            for (int s = -1; s <= 1; s++) {
                offsets[i++] = new int[]{
                        forward[0] + side[0] * s,
                        y,
                        forward[2] + side[2] * s};
            }
        }
        return offsets;
    }

    /**
     * Relative offsets of the headroom row above the drilled face
     * ({@code y = 3}, width 3): falling blocks or fluids there stop the drill.
     */
    public static int[][] overheadCheckOffsets(int cardinalIndex) {
        int[] forward = forwardVector(cardinalIndex);
        int[] side = {forward[2], 0, -forward[0]};
        int[][] offsets = new int[3][];
        for (int s = -1; s <= 1; s++) {
            offsets[s + 1] = new int[]{
                    forward[0] + side[0] * s,
                    3,
                    forward[2] + side[2] * s};
        }
        return offsets;
    }

    /**
     * Whether the drill may break a block: unbreakable ({@code < 0}) and
     * very hard ({@code >= 50}) blocks, blacklisted blocks and anything
     * with a block entity are refused.
     */
    public static boolean isBlockDrillable(float destroySpeed, boolean blacklisted, boolean hasBlockEntity) {
        return destroySpeed >= 0.0F
                && destroySpeed < DRILL_MAX_BLOCK_HARDNESS
                && !blacklisted
                && !hasBlockEntity;
    }
}
