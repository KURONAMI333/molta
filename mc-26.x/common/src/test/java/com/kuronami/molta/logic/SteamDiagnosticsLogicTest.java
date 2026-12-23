package com.kuronami.molta.logic;

import com.kuronami.molta.logic.SteamDiagnosticsLogic.DiagnosticCode;
import com.kuronami.molta.logic.SteamDiagnosticsLogic.Result;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SteamDiagnosticsLogicTest {

    private static final float EPS = 1e-6f;

    @Test
    void enumOrdinalOrderAndSafeLookup() {
        DiagnosticCode[] expected = {
                DiagnosticCode.NONE,
                DiagnosticCode.VALVE_CLOSED,
                DiagnosticCode.ONE_WAY_BLOCKED,
                DiagnosticCode.THROTTLED,
                DiagnosticCode.NO_STEAM,
                DiagnosticCode.LOW_PRESSURE,
                DiagnosticCode.DOWNSTREAM_FULL,
                DiagnosticCode.NO_DEMAND,
                DiagnosticCode.REGULATOR_CAPPED,
                DiagnosticCode.OVERPRESSURE_NO_RELIEF,
                DiagnosticCode.RELIEF_BLEEDING,
                DiagnosticCode.OPEN_END_VENTING
        };
        assertEquals(expected.length, DiagnosticCode.values().length);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], DiagnosticCode.byOrdinal(i));
        }
        assertEquals(DiagnosticCode.NONE, DiagnosticCode.byOrdinal(-1));
        assertEquals(DiagnosticCode.NONE, DiagnosticCode.byOrdinal(12));
        assertEquals(DiagnosticCode.NONE, DiagnosticCode.byOrdinal(Integer.MAX_VALUE));
        assertEquals(DiagnosticCode.NONE, DiagnosticCode.byOrdinal(Integer.MIN_VALUE));
    }

    @Test
    void classifyValvePriority() {
        assertResult(SteamDiagnosticsLogic.classifyValve(false, 4, false, false),
                DiagnosticCode.VALVE_CLOSED, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(false, 4, true, true),
                DiagnosticCode.VALVE_CLOSED, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 2, true, true),
                DiagnosticCode.ONE_WAY_BLOCKED, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 4, true, true),
                DiagnosticCode.ONE_WAY_BLOCKED, 0.0f);
    }

    @Test
    void classifyValveThrottleStages() {
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 0, false, false),
                DiagnosticCode.THROTTLED, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 1, false, false),
                DiagnosticCode.THROTTLED, 25.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 2, false, false),
                DiagnosticCode.THROTTLED, 50.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 3, false, false),
                DiagnosticCode.THROTTLED, 75.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 4, false, false),
                DiagnosticCode.NONE, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 4, true, false),
                DiagnosticCode.NONE, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, -3, false, false),
                DiagnosticCode.THROTTLED, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyValve(true, 9, false, false),
                DiagnosticCode.NONE, 0.0f);
    }

    @Test
    void classifyPipeOverpressureAndOpenEndPriority() {
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 0, 1000, 0.0, true, false, 0, 0, true),
                DiagnosticCode.OVERPRESSURE_NO_RELIEF, 0.0f);
        // A relief valve present lets lower-priority checks through.
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 0, 1000, 0.0, true, true, 0, 0, false),
                DiagnosticCode.NO_STEAM, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 0, 1000, 0.0, false, false, 0, 0, true),
                DiagnosticCode.OPEN_END_VENTING, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        false, 0, 1000, 0.0, false, false, 0, 0, true),
                DiagnosticCode.OPEN_END_VENTING, 0.0f);
    }

    @Test
    void classifyPipeSteamSupplyStates() {
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 0, 1000, 0.0, false, false, 0, 0, false),
                DiagnosticCode.NO_STEAM, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, -5, 1000, 0.0, false, false, 0, 0, false),
                DiagnosticCode.NO_STEAM, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 500, 1000, 0.99, false, false, 0, 0, false),
                DiagnosticCode.LOW_PRESSURE, 1.0f);
        // 1.0 BAR is no longer low pressure; with no demand and no supply it reports NO_DEMAND.
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 500, 1000, 1.0, false, false, 0, 0, false),
                DiagnosticCode.NO_DEMAND, 0.0f);
        // Empty liquid pipes are not steams and skip steam-only checks.
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        false, 0, 1000, 0.0, false, false, 0, 0, false),
                DiagnosticCode.NONE, 0.0f);
    }

    @Test
    void classifyPipeFullAndNoDemand() {
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 950, 1000, 3.0, false, false, 12, 0, false),
                DiagnosticCode.DOWNSTREAM_FULL, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 949, 1000, 3.0, false, false, 12, 0, false),
                DiagnosticCode.NONE, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 950, 1000, 3.0, false, false, 12, 4, false),
                DiagnosticCode.NONE, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 950, 1000, 3.0, false, false, 0, 0, false),
                DiagnosticCode.NO_DEMAND, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        false, 200, 1000, 0.0, false, false, 0, 0, false),
                DiagnosticCode.NO_DEMAND, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 200, 1000, 3.0, false, false, 12, 4, false),
                DiagnosticCode.NONE, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyPipe(
                        true, 200, 1000, 3.0, false, false, 0, 4, false),
                DiagnosticCode.NONE, 0.0f);
    }

    @Test
    void classifyMachinePriorityAndThresholds() {
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        0, 0.0, 2.0, 0.0, true, false, true, false),
                DiagnosticCode.OVERPRESSURE_NO_RELIEF, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        0, 0.0, 2.0, 0.0, true, true, true, false),
                DiagnosticCode.NO_STEAM, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        0, 2.0, 2.0, 0.0, false, false, true, false),
                DiagnosticCode.NO_STEAM, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        -10, 2.0, 2.0, 0.0, false, false, true, false),
                DiagnosticCode.NO_STEAM, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 1.99, 2.0, 0.0, false, false, true, false),
                DiagnosticCode.LOW_PRESSURE, 2.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 2.0, 2.0, 0.0, false, false, true, false),
                DiagnosticCode.DOWNSTREAM_FULL, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 2.0, 2.0, 0.0, false, false, true, true),
                DiagnosticCode.NONE, 0.0f);
    }

    @Test
    void classifyMachineRegulatorCap() {
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 3.45, 2.0, 3.5, false, false, false, true),
                DiagnosticCode.REGULATOR_CAPPED, 3.5f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 3.44, 2.0, 3.5, false, false, false, true),
                DiagnosticCode.NONE, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 8.0, 2.0, 0.0, false, false, false, true),
                DiagnosticCode.NONE, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 4.0, 2.0, 3.5, false, false, false, false),
                DiagnosticCode.REGULATOR_CAPPED, 3.5f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 1.0, 2.0, 3.5, false, false, true, false),
                DiagnosticCode.LOW_PRESSURE, 2.0f);
        assertResult(SteamDiagnosticsLogic.classifyMachine(
                        500, 4.0, 2.0, 0.0, false, false, true, false),
                DiagnosticCode.DOWNSTREAM_FULL, 0.0f);
    }

    @Test
    void classifyReliefValve() {
        assertResult(SteamDiagnosticsLogic.classifyReliefValve(true),
                DiagnosticCode.RELIEF_BLEEDING, 0.0f);
        assertResult(SteamDiagnosticsLogic.classifyReliefValve(false),
                DiagnosticCode.NONE, 0.0f);
    }

    private static void assertResult(Result result, DiagnosticCode code, float param) {
        assertEquals(code, result.code());
        assertEquals(param, result.param(), EPS);
    }
}
