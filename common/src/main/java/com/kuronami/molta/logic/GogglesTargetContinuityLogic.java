package com.kuronami.molta.logic;

/**
 * Pure continuation rules for the goggles HUD while the crosshair moves
 * between cells of one multiblock. No Minecraft imports: positions are a
 * plain {@link Pos} record.
 */
public final class GogglesTargetContinuityLogic {

    public record Pos(int x, int y, int z) {
    }

    private GogglesTargetContinuityLogic() {
    }

    public static Pos of(int x, int y, int z) {
        return new Pos(x, y, z);
    }

    /**
     * Whether the telemetry snapshot still describes what the crosshair aims
     * at: the same raw block, the same resolved controller, or the same
     * canonical multiblock position on both sides.
     */
    public static boolean shouldContinue(Pos raw, Pos requested, Pos canonicalRaw,
            Pos canonicalRequested, Pos resolved) {
        if (raw.equals(requested)) {
            return true;
        }
        if (resolved != null && canonicalRaw.equals(resolved)) {
            return true;
        }
        return canonicalRaw.equals(canonicalRequested);
    }

    /**
     * Whether a request should fire immediately instead of waiting for the
     * periodic refresh: the canonical target changed since the last request.
     */
    public static boolean shouldRequestNow(Pos lastRequestedCanonical, Pos currentCanonical) {
        return lastRequestedCanonical == null || !lastRequestedCanonical.equals(currentCanonical);
    }
}
