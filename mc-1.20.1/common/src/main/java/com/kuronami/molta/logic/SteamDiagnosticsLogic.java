package com.kuronami.molta.logic;

/**
 * Pure classification of pipe, valve and machine states into a single
 * short diagnostic line for the goggles HUD. The order of each classifier
 * is the display priority: the first matching condition wins.
 */
public final class SteamDiagnosticsLogic {

    public enum DiagnosticCode {
        NONE,
        VALVE_CLOSED,
        ONE_WAY_BLOCKED,
        THROTTLED,
        NO_STEAM,
        LOW_PRESSURE,
        DOWNSTREAM_FULL,
        NO_DEMAND,
        REGULATOR_CAPPED,
        OVERPRESSURE_NO_RELIEF,
        RELIEF_BLEEDING,
        OPEN_END_VENTING;

        public static DiagnosticCode byOrdinal(int ordinal) {
            DiagnosticCode[] values = values();
            if (ordinal < 0 || ordinal >= values.length) {
                return NONE;
            }
            return values[ordinal];
        }
    }

    public record Result(DiagnosticCode code, float param) {
    }

    private static final Result NONE = new Result(DiagnosticCode.NONE, 0.0f);

    private SteamDiagnosticsLogic() {
    }

    public static Result classifyValve(boolean open, int effectiveStage, boolean oneWay,
            boolean reverseBlocked) {
        if (!open) {
            return new Result(DiagnosticCode.VALVE_CLOSED, 0.0f);
        }
        if (reverseBlocked) {
            return new Result(DiagnosticCode.ONE_WAY_BLOCKED, 0.0f);
        }
        int stage = Math.max(0, Math.min(4, effectiveStage));
        if (stage < 4) {
            return new Result(DiagnosticCode.THROTTLED, stage * 25.0f);
        }
        return NONE;
    }

    public static Result classifyPipe(boolean isSteam, int amountMb, int capacityMb, double bar,
            boolean overpressured, boolean hasReliefValve, int tickSupplyMb, int tickDemandMb,
            boolean openEndVenting) {
        if (overpressured && !hasReliefValve) {
            return new Result(DiagnosticCode.OVERPRESSURE_NO_RELIEF, 0.0f);
        }
        if (openEndVenting) {
            return new Result(DiagnosticCode.OPEN_END_VENTING, 0.0f);
        }
        if (isSteam && amountMb <= 0) {
            return new Result(DiagnosticCode.NO_STEAM, 0.0f);
        }
        if (isSteam && bar < 1.0) {
            return new Result(DiagnosticCode.LOW_PRESSURE, 1.0f);
        }
        if (amountMb >= capacityMb * 0.95 && tickDemandMb == 0 && tickSupplyMb > 0) {
            return new Result(DiagnosticCode.DOWNSTREAM_FULL, 0.0f);
        }
        if (amountMb > 0 && tickDemandMb == 0 && tickSupplyMb == 0 && !openEndVenting) {
            return new Result(DiagnosticCode.NO_DEMAND, 0.0f);
        }
        return NONE;
    }

    public static Result classifyMachine(int steamMb, double bar, double requiredBar,
            double regulatorCapBar, boolean overpressured, boolean hasReliefValve,
            boolean outputFull, boolean active) {
        if (overpressured && !hasReliefValve) {
            return new Result(DiagnosticCode.OVERPRESSURE_NO_RELIEF, 0.0f);
        }
        if (steamMb <= 0) {
            return new Result(DiagnosticCode.NO_STEAM, 0.0f);
        }
        if (bar < requiredBar) {
            return new Result(DiagnosticCode.LOW_PRESSURE, (float) requiredBar);
        }
        if (outputFull && !active) {
            return new Result(DiagnosticCode.DOWNSTREAM_FULL, 0.0f);
        }
        if (regulatorCapBar > 0.0 && bar >= regulatorCapBar - 0.05) {
            return new Result(DiagnosticCode.REGULATOR_CAPPED, (float) regulatorCapBar);
        }
        return NONE;
    }

    public static Result classifyReliefValve(boolean bleeding) {
        return bleeding ? new Result(DiagnosticCode.RELIEF_BLEEDING, 0.0f) : NONE;
    }
}
