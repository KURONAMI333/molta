package com.kuronami.molta.logic;

import com.kuronami.molta.logic.MagmaCoreThermalLogic.Coolant;
import com.kuronami.molta.logic.MagmaCoreThermalLogic.StepResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MagmaCoreThermalLogicTest {

    @Test
    void fuelledCoreHeatsTenPerTick() {
        StepResult result = MagmaCoreThermalLogic.step(300, 0, true, true, Coolant.NONE);
        assertEquals(310, result.temperatureK());
        assertFalse(result.forging());
        assertFalse(result.scramTriggered());
    }

    @Test
    void fuelWithoutWaterDoesNotHeat() {
        StepResult result = MagmaCoreThermalLogic.step(1000, 0, false, true, Coolant.NONE);
        assertEquals(998, result.temperatureK());
        assertFalse(result.forging());
    }

    @Test
    void coolantHoldsTheForgeBand() {
        int temperature = 300;
        int cooldown = 0;
        for (int tick = 0; tick < 2000; tick++) {
            StepResult result = MagmaCoreThermalLogic.step(temperature, cooldown, true, true, Coolant.COOLANT);
            temperature = result.temperatureK();
            cooldown = result.scramCooldownTicks();
            assertFalse(result.scramTriggered(), "optimal coolant must never scram");
            if (tick > 400) {
                assertTrue(result.forging(), "core left the forge band at tick " + tick);
                assertTrue(MagmaCoreThermalLogic.isForgeBand(temperature),
                        "temperature " + temperature + " left the band at tick " + tick);
            }
        }
    }

    @Test
    void noCoolantLetsTheFuelledCoreReachScram() {
        int temperature = 1600;
        int cooldown = 0;
        boolean scrammed = false;
        for (int tick = 0; tick < 500 && !scrammed; tick++) {
            StepResult result = MagmaCoreThermalLogic.step(temperature, cooldown, true, true, Coolant.NONE);
            temperature = result.temperatureK();
            cooldown = result.scramCooldownTicks();
            scrammed = result.scramTriggered();
        }
        assertTrue(scrammed, "a fuelled core without coolant should reach the emergency stop");
        assertEquals(MagmaCoreThermalLogic.SCRAM_K, temperature);
        assertEquals(MagmaCoreThermalLogic.SCRAM_COOLDOWN_TICKS, cooldown);
    }

    @Test
    void scramCoolsDownAndAllowsRestart() {
        StepResult triggered = MagmaCoreThermalLogic.step(1995, 0, true, true, Coolant.NONE);
        assertTrue(triggered.scramTriggered());
        assertEquals(MagmaCoreThermalLogic.SCRAM_COOLDOWN_TICKS, triggered.scramCooldownTicks());
        int temperature = triggered.temperatureK();
        int cooldown = triggered.scramCooldownTicks();
        for (int tick = 0; tick < MagmaCoreThermalLogic.SCRAM_COOLDOWN_TICKS; tick++) {
            StepResult result = MagmaCoreThermalLogic.step(temperature, cooldown, true, true, Coolant.NONE);
            temperature = result.temperatureK();
            cooldown = result.scramCooldownTicks();
            assertFalse(result.forging(), "a scrammed core must not forge");
            assertFalse(result.scramTriggered(), "a scrammed core must not re-trigger while cooling");
        }
        assertEquals(0, cooldown);
        assertEquals(MagmaCoreThermalLogic.AMBIENT_K, temperature);
        StepResult restarted = MagmaCoreThermalLogic.step(temperature, cooldown, true, true, Coolant.COOLANT);
        assertFalse(restarted.scramTriggered());
        assertTrue(restarted.temperatureK() > temperature, "core must heat again after the cooldown");
    }

    @Test
    void steamOutputScalesWithWater() {
        assertEquals(0, MagmaCoreThermalLogic.steamFromWaterMb(0));
        assertEquals(0, MagmaCoreThermalLogic.steamFromWaterMb(-5));
        assertEquals(160, MagmaCoreThermalLogic.steamFromWaterMb(64));
        assertEquals(MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK,
                MagmaCoreThermalLogic.steamFromWaterMb(MagmaCoreThermalLogic.WATER_MB_PER_TICK));
    }

    @Test
    void forgeTemperatureTreatsTheBandAsNominal() {
        assertEquals(1000, MagmaCoreThermalLogic.forgeTemperatureK(1000));
        assertEquals(1600, MagmaCoreThermalLogic.forgeTemperatureK(1550));
        assertEquals(1600, MagmaCoreThermalLogic.forgeTemperatureK(1580));
        assertEquals(1680, MagmaCoreThermalLogic.forgeTemperatureK(1680));
    }

    @Test
    void overclockOnlyAboveTheBand() {
        assertFalse(MagmaCoreThermalLogic.step(1650, 0, true, true, Coolant.NONE).overclock());
        assertTrue(MagmaCoreThermalLogic.step(1750, 0, true, true, Coolant.NONE).overclock());
    }
}
