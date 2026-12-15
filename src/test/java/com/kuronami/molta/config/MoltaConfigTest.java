package com.kuronami.molta.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoltaConfigTest {

    @Test
    void safeGettersReturnDefaultsBeforeLoad() {
        assertEquals(100, assertDoesNotThrow(MoltaConfig::steamBoilerOutputPercent));
        assertEquals(1, assertDoesNotThrow(MoltaConfig::steamDynamoFePerMbSteam));
        assertEquals(2, assertDoesNotThrow(MoltaConfig::steamDynamoFePerMbSuperheated));
        assertTrue(assertDoesNotThrow(MoltaConfig::anchorCoreEnabled));
        assertEquals(1, assertDoesNotThrow(MoltaConfig::anchorCoreChunkRadius));
        assertEquals(4000, assertDoesNotThrow(MoltaConfig::subterraneanBoreMinYield));
        assertEquals(8000, assertDoesNotThrow(MoltaConfig::subterraneanBoreMaxYield));
        assertTrue(assertDoesNotThrow(MoltaConfig::magmaCoreScramEnabled));
        assertTrue(assertDoesNotThrow(MoltaConfig::dwarvenOutpostAutomatonEnabled));
        assertEquals(16, assertDoesNotThrow(MoltaConfig::waterIntakeRateMbPerTick));
        assertTrue(assertDoesNotThrow(MoltaConfig::overpressureVentKnockback));
        assertEquals(100, assertDoesNotThrow(MoltaConfig::condenserRecoveryBonusPercent));
        assertEquals(20, assertDoesNotThrow(MoltaConfig::condensateFuelBonusPercent));
        assertFalse(assertDoesNotThrow(MoltaConfig::subterraneanBoreInfinite));
        assertEquals(100, assertDoesNotThrow(MoltaConfig::automatonWorkSpeedPercent));
        assertTrue(assertDoesNotThrow(MoltaConfig::automatonMinerEnabled));
        assertTrue(assertDoesNotThrow(MoltaConfig::buggyDrillEnabled));
        assertEquals(100, assertDoesNotThrow(MoltaConfig::coreForgingTimePercent));
        assertTrue(assertDoesNotThrow(MoltaConfig::tinOreEnabled));
        assertTrue(assertDoesNotThrow(MoltaConfig::leadOreEnabled));
    }

    @Test
    void scaleBoilerOutputAt100IsUnchanged() {
        assertEquals(240, MoltaConfig.scaleBoilerOutput(240, 100));
        assertEquals(40, MoltaConfig.scaleBoilerOutput(40, 100));
        assertEquals(240, MoltaConfig.scaleBoilerOutput(240));
    }

    @Test
    void scaleBoilerOutputScalesByPercent() {
        assertEquals(120, MoltaConfig.scaleBoilerOutput(240, 50));
        assertEquals(480, MoltaConfig.scaleBoilerOutput(240, 200));
        assertEquals(60, MoltaConfig.scaleBoilerOutput(240, 25));
    }

    @Test
    void scaleBoilerOutputHandlesZeroAndMinimum() {
        assertEquals(0, MoltaConfig.scaleBoilerOutput(0, 50));
        assertEquals(0, MoltaConfig.scaleBoilerOutput(0, 200));
        assertEquals(1, MoltaConfig.scaleBoilerOutput(1, 25));
        assertEquals(1, MoltaConfig.scaleBoilerOutput(3, 25));
    }

    @Test
    void clampedBoreMaxYieldClampsToMin() {
        assertEquals(8000, MoltaConfig.clampedBoreMaxYield(4000, 8000));
        assertEquals(4000, MoltaConfig.clampedBoreMaxYield(4000, 4000));
        assertEquals(4000, MoltaConfig.clampedBoreMaxYield(4000, 1000));
        assertEquals(5000, MoltaConfig.clampedBoreMaxYield(5000, 100));
    }

    @Test
    void scaleCondenserRecoveryAppliesBonusAndKeepsExhaustCap() {
        assertEquals(80, MoltaConfig.scaleCondenserRecovery(80, 100));
        assertEquals(85, MoltaConfig.scaleCondenserRecovery(85, 100));
        assertEquals(95, MoltaConfig.scaleCondenserRecovery(95, 100));
        assertEquals(20, MoltaConfig.scaleCondenserRecovery(80, 25));
        assertEquals(95, MoltaConfig.scaleCondenserRecovery(80, 200));
        assertEquals(95, MoltaConfig.scaleCondenserRecovery(95, 200));
        assertEquals(23, MoltaConfig.scaleCondenserRecovery(95, 25));
        assertEquals(0, MoltaConfig.scaleCondenserRecovery(0, 100));
    }

    @Test
    void scaleDurationPercentScalesTime() {
        assertEquals(200, MoltaConfig.scaleDurationPercent(200, 100));
        assertEquals(50, MoltaConfig.scaleDurationPercent(200, 25));
        assertEquals(400, MoltaConfig.scaleDurationPercent(200, 200));
        assertEquals(800, MoltaConfig.scaleDurationPercent(200, 400));
        assertEquals(1, MoltaConfig.scaleDurationPercent(1, 25));
        assertEquals(0, MoltaConfig.scaleDurationPercent(0, 50));
    }

    @Test
    void scaleWorkIntervalScalesSpeed() {
        assertEquals(20, MoltaConfig.scaleWorkInterval(20, 100));
        assertEquals(40, MoltaConfig.scaleWorkInterval(20, 50));
        assertEquals(10, MoltaConfig.scaleWorkInterval(20, 200));
        assertEquals(5, MoltaConfig.scaleWorkInterval(20, 400));
        assertEquals(1, MoltaConfig.scaleWorkInterval(1, 400));
        assertEquals(0, MoltaConfig.scaleWorkInterval(0, 50));
    }
}
