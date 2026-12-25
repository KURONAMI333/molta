package com.kuronami.molta.machine;

import java.util.Locale;
import java.util.Set;

/**
 * Pure selection of the visual phase of a machine.
 *
 * <p>The machine is in one of four phases:
 * <ul>
 *   <li>{@link Phase#DEPLOY} - just placed, playing the deploy animation once</li>
 *   <li>{@link Phase#IDLE} - placed, not processing</li>
 *   <li>{@link Phase#WORK} - processing at stage 0</li>
 *   <li>{@link Phase#OVERCLOCK} - processing at stage 1 or above</li>
 * </ul>
 *
 * <p>The animation names are {@code animation.<machineId>.<phase>} with the phase in lower case:
 * {@code deploy}, {@code idle}, {@code work}, {@code overclock}. The machines in
 * {@link #WORKING_CLIP_MACHINES} name their work clip {@code working} in their animation
 * files instead of {@code work}, so the WORK phase resolves to that name for them.
 */
public final class MachineVisualState {

    /**
     * Machines whose animation file calls the work clip {@code working} rather than
     * {@code work}. Their WORK phase must resolve to {@code animation.<id>.working}.
     */
    public static final Set<String> WORKING_CLIP_MACHINES = Set.of(
            "distillation_alembic",
            "steam_digester",
            "magma_boiler",
            "quenching_bath",
            "steam_pump",
            "subterranean_bore",
            "steam_scavenger_dock",
            "steam_harvester_dock",
            "steam_drone_port");

    private MachineVisualState() {
    }

    /** Visual phase of a machine. */
    public enum Phase {
        DEPLOY,
        IDLE,
        WORK,
        OVERCLOCK
    }

    /**
     * Selects the visual phase from the current runtime flags.
     *
     * @param deployFinished true when the one-shot deploy animation has completed
     * @param active         true when the machine is currently processing
     * @param stage          the boost stage, 0 or above (2 and above selects OVERCLOCK)
     * @return the phase to render
     */
    public static Phase select(boolean deployFinished, boolean active, int stage) {
        if (!deployFinished) {
            return Phase.DEPLOY;
        }
        if (!active) {
            return Phase.IDLE;
        }
        if (stage >= 2) {
            return Phase.OVERCLOCK;
        }
        return Phase.WORK;
    }

    /**
     * Effective visual stage {@code 0..4} from the real pool pressure.
     *
     * <p>The bar bands alone give stages 0-3: below 2.0 BAR stays subdued
     * (0), 2.0-5.0 BAR is normal work (1), 5.0-8.0 BAR is strong (2) and
     * 8.0 BAR and above is near the ceiling (3). Two bellows at working
     * pressure, an overpressure core (or an overpressured segment) and
     * superheated steam at working pressure each lift the stage by one,
     * clamped to 4, so combined high pressure reaches the top stage and
     * every input is monotone: more pressure, more bellows or either
     * flag never lowers the result.
     */
    public static int effectiveVisualStage(double bar, boolean hasOverpressure, int bellowsCount,
            boolean superheated) {
        double pressure = Double.isFinite(bar) ? Math.max(0.0, bar) : 0.0;
        int stage = pressure < 2.0 ? 0 : pressure < 5.0 ? 1 : pressure < 8.0 ? 2 : 3;
        if (bellowsCount >= 2 && pressure >= 2.0) {
            stage++;
        }
        if (hasOverpressure) {
            stage++;
        }
        if (superheated && pressure >= 5.0) {
            stage++;
        }
        return Math.max(0, Math.min(4, stage));
    }

    /**
     * Weighty industrial animation speed multiplier per stage:
     * stage 0 = 0.55, 1 = 0.72, 2 = 0.90, 3 = 1.05, 4 = 1.20.
     *
     * <p>Kept strictly monotone and bounded so rotating blades, crushers and
     * rollers stay readable instead of turning into strobe blur at high BAR.
     */
    public static double speedForStage(int stage) {
        return switch (Math.max(0, Math.min(4, stage))) {
            case 0 -> 0.55;
            case 1 -> 0.72;
            case 2 -> 0.90;
            case 3 -> 1.05;
            case 4 -> 1.20;
            default -> 0.72;
        };
    }

    /**
     * Playback compensation applied when a machine plays its already-faster
     * {@code overclock} clip so stage multipliers do not double-accelerate it.
     */
    public static final double OVERCLOCK_CLIP_COMPENSATION = 0.72;

    /** Latest client factory mix gain ({@code 1 / sqrt(N)}), safe to read from common classes. */
    private static volatile float factoryMixGain = 1.0F;

    public static float factoryMixGain() {
        return factoryMixGain;
    }

    public static void setFactoryMixGain(float gain) {
        factoryMixGain = Math.max(0.0F, Math.min(1.0F, gain));
    }

    /**
     * Base client volume for a GeckoLib sound keyframe in the given phase.
     * Replaces GeckoLib's default 1.0F full-blast playback so looping machines
     * stay calm and factory-friendly.
     */
    public static float soundKeyframeVolume(Phase phase, String effectId) {
        if (phase == Phase.DEPLOY) {
            return 0.68F;
        }
        if ("molta:stamper_clang".equals(effectId)) {
            return 0.28F;
        }
        return 0.14F;
    }

    /**
     * Minimum ticks between animation sound keyframes on a single machine.
     * Deploy beats play unthrottled; looping work accents are rate-limited so
     * brisk loops never machine-gun steam puffs or thuds.
     */
    public static int soundKeyframeCooldownTicks(Phase phase, String effectId) {
        if (phase == Phase.DEPLOY) {
            return 0;
        }
        if ("molta:stamper_clang".equals(effectId)) {
            return 20;
        }
        return 35;
    }

    /**
     * Returns the GeckoLib animation name for a machine and phase.
     * Format: {@code animation.<machineId>.<phaseName>}
     * where phaseName is {@code deploy}, {@code idle}, {@code work}, or {@code overclock}.
     * For the machines in {@link #WORKING_CLIP_MACHINES} the WORK phase is named
     * {@code working} instead of {@code work}, matching their animation files.
     */
    public static String animationName(String machineId, Phase phase) {
        String phaseName = phase.name().toLowerCase(Locale.ROOT);
        if (phase == Phase.WORK && WORKING_CLIP_MACHINES.contains(machineId)) {
            phaseName = "working";
        }
        return "animation." + machineId + "." + phaseName;
    }
}
