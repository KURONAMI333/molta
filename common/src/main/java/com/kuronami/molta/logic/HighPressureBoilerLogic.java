package com.kuronami.molta.logic;

import java.util.Set;

/**
 * Pure-Java multiblock rules for the high-pressure boiler (no Minecraft types).
 *
 * <p>The boiler is a hollow 3xh x3 shell (h in [3,5]) of bronze casing, lead
 * blocks, one controller cell and at least one vent cell; the 1x(h-2)x1
 * interior must be air. Steam and water rates scale with
 * {@link #heightMultiplier(int)} while the per-coal total stays fixed:
 * 64,000 mB normal steam or 32,000 mB superheated steam per coal.
 */
public final class HighPressureBoilerLogic {

    /**
     * Block id view: relative coordinates with the origin at the structure min corner.
     * Implementations return {@code null} for cells in unloaded chunks; the shell scan
     * treats any {@code null} cell as {@link ValidationState#SUSPENDED} and never as a
     * broken shell.
     */
    @FunctionalInterface
    public interface BlockView {
        String blockId(int x, int y, int z);
    }

    public static final String AIR = "minecraft:air";
    public static final String BRONZE_CASING = "molta:bronze_casing";
    public static final String LEAD_BLOCK = "molta:lead_block";
    public static final String CONTROLLER = "molta:high_pressure_boiler_controller";
    public static final String VENT = "molta:high_pressure_boiler_vent";
    /** Placeholder shell block substituted for casing/lead cells while formed. */
    public static final String HP_BOILER_PART = "molta:hp_boiler_part";

    public static final Set<String> SHELL_BLOCKS = Set.of(BRONZE_CASING, LEAD_BLOCK, CONTROLLER, VENT, HP_BOILER_PART);

    public static final int MIN_HEIGHT = 3;
    public static final int MAX_HEIGHT = 5;

    /** Validation outcome of a shell scan. */
    public enum ValidationState {
        VALID,
        INVALID,
        /** At least one scanned cell is in an unloaded chunk; keep the formed state frozen. */
        SUSPENDED
    }

    /** Validation outcome: {@code valid} plus the detected height (0 when invalid). */
    public record Result(boolean valid, int height) {
    }

    /** Status-aware validation outcome: state plus the detected height (0 unless valid). */
    public record StatusResult(ValidationState state, int height) {
        public boolean valid() {
            return state == ValidationState.VALID;
        }

        public boolean suspended() {
            return state == ValidationState.SUSPENDED;
        }
    }

    private HighPressureBoilerLogic() {
    }

    /** True when {@code (x,y,z)} lies in the hollow interior column. */
    public static boolean isInterior(int x, int y, int z, int height) {
        return x == 1 && z == 1 && y >= 1 && y < height - 1;
    }

    /** Validates the hollow 3 x height x 3 shell seen through {@code view}. */
    public static Result validate(BlockView view, int height) {
        StatusResult result = validateWithStatus(view, height);
        return new Result(result.valid(), result.valid() ? result.height() : 0);
    }

    /**
     * Status-aware validation: any {@code null} (unloaded) cell in the scanned
     * volume yields {@link ValidationState#SUSPENDED} so a partially unloaded
     * shell is frozen instead of being torn down.
     */
    public static StatusResult validateWithStatus(BlockView view, int height) {
        if (view == null || height < MIN_HEIGHT || height > MAX_HEIGHT) {
            return new StatusResult(ValidationState.INVALID, 0);
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    if (view.blockId(x, y, z) == null) {
                        return new StatusResult(ValidationState.SUSPENDED, 0);
                    }
                }
            }
        }
        int controllers = 0;
        int vents = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    String id = view.blockId(x, y, z);
                    if (isInterior(x, y, z, height)) {
                        if (!AIR.equals(id)) {
                            return new StatusResult(ValidationState.INVALID, 0);
                        }
                        continue;
                    }
                    if (!SHELL_BLOCKS.contains(id)) {
                        return new StatusResult(ValidationState.INVALID, 0);
                    }
                    if (CONTROLLER.equals(id)) {
                        controllers++;
                    } else if (VENT.equals(id)) {
                        vents++;
                    }
                }
            }
        }
        if (controllers != 1 || vents < 1) {
            return new StatusResult(ValidationState.INVALID, 0);
        }
        return new StatusResult(ValidationState.VALID, height);
    }

    /** Production multiplier for a structure of the given height. */
    public static double heightMultiplier(int height) {
        return switch (height) {
            case 3 -> 1.0;
            case 4 -> 1.25;
            case 5 -> 1.50;
            default -> 0.0;
        };
    }

    /** Steam produced per tick (mB) for the given height and mode. */
    public static int steamPerTick(int height, boolean superheated) {
        double base = superheated ? 120.0 : 240.0;
        return (int) Math.round(base * heightMultiplier(height));
    }

    /** Water consumed per tick (mB) for the given height. */
    public static int waterPerTick(int height) {
        return (int) Math.round(48.0 * heightMultiplier(height));
    }

    /** Total steam (mB) obtained from one coal in the given mode (height-independent). */
    public static int totalSteamPerCoal(boolean superheated) {
        return superheated ? 32_000 : 64_000;
    }
}
