package com.kuronami.molta.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoltaConfigTest {

    @AfterEach
    void resetAfterTest() {
        MoltaConfig.resetDefaults();
    }

    @Test
    void loadCreatesDefaultJsonAndClampsOverrides(@TempDir Path tempDir) throws Exception {
        MoltaConfig.load(tempDir);
        assertTrue(MoltaConfig.isLoaded());
        Path file = tempDir.resolve(MoltaConfig.FILE_NAME);
        assertTrue(Files.isRegularFile(file));
        assertEquals(100, MoltaConfig.steamBoilerOutputPercent());

        Files.writeString(file, """
                {
                  "steamBoilerOutputPercent": 999,
                  "anchorCoreChunkRadius": -3,
                  "anchorCoreEnabled": false,
                  "waterIntakeRateMbPerTick": 32
                }
                """, StandardCharsets.UTF_8);
        MoltaConfig.load(tempDir);
        assertEquals(400, MoltaConfig.steamBoilerOutputPercent());
        assertEquals(0, MoltaConfig.anchorCoreChunkRadius());
        assertFalse(MoltaConfig.anchorCoreEnabled());
        assertEquals(32, MoltaConfig.waterIntakeRateMbPerTick());
        assertTrue(MoltaConfig.tinOreEnabled());
    }

    @Test
    void corruptJsonFallsBackToDefaultsWithoutThrowing(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve(MoltaConfig.FILE_NAME);
        Files.writeString(file, "{not valid json", StandardCharsets.UTF_8);
        assertDoesNotThrow(() -> MoltaConfig.load(tempDir));
        assertTrue(MoltaConfig.isLoaded());
        assertEquals(100, MoltaConfig.steamBoilerOutputPercent());
    }

    @Test
    void safeGettersReturnDefaultsBeforeLoad() {
        assertEquals(100, assertDoesNotThrow(MoltaConfig::steamBoilerOutputPercent));
        assertTrue(assertDoesNotThrow(MoltaConfig::anchorCoreEnabled));
        assertEquals(1, assertDoesNotThrow(MoltaConfig::anchorCoreChunkRadius));
        assertEquals(100, assertDoesNotThrow(MoltaConfig::subterraneanBoreSteamCostPercent));
        assertTrue(assertDoesNotThrow(MoltaConfig::magmaCoreScramEnabled));
        assertTrue(assertDoesNotThrow(MoltaConfig::dwarvenOutpostAutomatonEnabled));
        assertEquals(16, assertDoesNotThrow(MoltaConfig::waterIntakeRateMbPerTick));
        assertTrue(assertDoesNotThrow(MoltaConfig::overpressureVentKnockback));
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
