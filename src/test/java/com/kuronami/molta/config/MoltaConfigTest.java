package com.kuronami.molta.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
