package com.kuronami.molta.logic;

import com.kuronami.molta.logic.MagmaCoreThermalLogic.Coolant;
import com.kuronami.molta.logic.MagmaCoreThermalLogic.CoolantThrottle;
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

    @Test
    void forgingLoadAddsExtraHeatWhileHeating() {
        StepResult idle = MagmaCoreThermalLogic.step(1000, 0, true, true, Coolant.NONE, false, CoolantThrottle.SAFE);
        StepResult forging = MagmaCoreThermalLogic.step(1000, 0, true, true, Coolant.NONE, true, CoolantThrottle.SAFE);
        assertEquals(1010, idle.temperatureK());
        assertEquals(1010 + MagmaCoreThermalLogic.FORGE_LOAD_HEAT_PER_TICK_K, forging.temperatureK());
    }

    @Test
    void throttleStagesControlSteadyTemperatureAndScram() {
        int safeTemp = 300;
        int safeCooldown = 0;
        int overclockTemp = 300;
        int overclockCooldown = 0;
        int razorIdleTemp = 300;
        int razorIdleCooldown = 0;
        for (int tick = 0; tick < 600; tick++) {
            StepResult safe = MagmaCoreThermalLogic.step(safeTemp, safeCooldown, true, true,
                    Coolant.COOLANT, true, CoolantThrottle.SAFE);
            safeTemp = safe.temperatureK();
            safeCooldown = safe.scramCooldownTicks();
            assertFalse(safe.scramTriggered(), "SAFE throttle must never scram");

            StepResult oc = MagmaCoreThermalLogic.step(overclockTemp, overclockCooldown, true, true,
                    Coolant.COOLANT, true, CoolantThrottle.OVERCLOCK);
            overclockTemp = oc.temperatureK();
            overclockCooldown = oc.scramCooldownTicks();
            assertFalse(oc.scramTriggered(), "OVERCLOCK throttle must never scram with coolant");

            StepResult razorIdle = MagmaCoreThermalLogic.step(razorIdleTemp, razorIdleCooldown, true, true,
                    Coolant.COOLANT, false, CoolantThrottle.RAZOR);
            razorIdleTemp = razorIdle.temperatureK();
            razorIdleCooldown = razorIdle.scramCooldownTicks();
            assertFalse(razorIdle.scramTriggered(), "idle RAZOR throttle must hold safely around 1880 K");
        }
        assertTrue(MagmaCoreThermalLogic.isForgeBand(safeTemp),
                "SAFE throttle left the forge band: " + safeTemp);
        assertTrue(overclockTemp > MagmaCoreThermalLogic.BAND_MAX_K
                        && overclockTemp < MagmaCoreThermalLogic.RAZOR_BONUS_THRESHOLD_K,
                "OVERCLOCK throttle settled outside expected overclock band: " + overclockTemp);
        assertTrue(razorIdleTemp >= MagmaCoreThermalLogic.RAZOR_BONUS_THRESHOLD_K
                        && razorIdleTemp < MagmaCoreThermalLogic.SCRAM_K,
                "idle RAZOR throttle settled outside expected razor band: " + razorIdleTemp);

        // Under active forging load (+14 K/t vs -12 K/t cooling above 1,880 K), RAZOR climbs +2 K/t toward SCRAM.
        StepResult razorClimb = MagmaCoreThermalLogic.step(1890, 0, true, true,
                Coolant.COOLANT, true, CoolantThrottle.RAZOR);
        assertEquals(1892, razorClimb.temperatureK(), "forging RAZOR core must climb +2 K/t above 1880 K");
        int razorForgeTemp = 1880;
        int razorForgeCooldown = 0;
        boolean razorForgeScrammed = false;
        for (int tick = 0; tick < 120 && !razorForgeScrammed; tick++) {
            StepResult step = MagmaCoreThermalLogic.step(razorForgeTemp, razorForgeCooldown, true, true,
                    Coolant.COOLANT, true, CoolantThrottle.RAZOR);
            razorForgeTemp = step.temperatureK();
            razorForgeCooldown = step.scramCooldownTicks();
            razorForgeScrammed = step.scramTriggered();
        }
        assertTrue(razorForgeScrammed,
                "unattended forging in RAZOR mode must climb to SCRAM so comparator control matters");

        int offTemp = 1600;
        int offCooldown = 0;
        boolean offScrammed = false;
        for (int tick = 0; tick < 200 && !offScrammed; tick++) {
            StepResult off = MagmaCoreThermalLogic.step(offTemp, offCooldown, true, true,
                    Coolant.COOLANT, false, CoolantThrottle.OFF);
            offTemp = off.temperatureK();
            offCooldown = off.scramCooldownTicks();
            offScrammed = off.scramTriggered();
        }
        assertTrue(offScrammed, "OFF throttle must reach SCRAM even when coolant is present");
    }

    @Test
    void throttleCycleLookupAndCoolantDrain() {
        assertEquals(CoolantThrottle.OVERCLOCK, CoolantThrottle.SAFE.next());
        assertEquals(CoolantThrottle.RAZOR, CoolantThrottle.OVERCLOCK.next());
        assertEquals(CoolantThrottle.OFF, CoolantThrottle.RAZOR.next());
        assertEquals(CoolantThrottle.SAFE, CoolantThrottle.OFF.next());

        assertEquals(CoolantThrottle.OVERCLOCK, CoolantThrottle.byKey("overclock"));
        assertEquals(CoolantThrottle.SAFE, CoolantThrottle.byKey("missing"));
        assertEquals(CoolantThrottle.RAZOR, CoolantThrottle.byOrdinal(2));
        assertEquals(CoolantThrottle.SAFE, CoolantThrottle.byOrdinal(-1));
        assertEquals(CoolantThrottle.SAFE, CoolantThrottle.byOrdinal(99));

        assertEquals(8, MagmaCoreThermalLogic.coolantDrainMb(CoolantThrottle.SAFE));
        assertEquals(5, MagmaCoreThermalLogic.coolantDrainMb(CoolantThrottle.OVERCLOCK));
        assertEquals(3, MagmaCoreThermalLogic.coolantDrainMb(CoolantThrottle.RAZOR));
        assertEquals(0, MagmaCoreThermalLogic.coolantDrainMb(CoolantThrottle.OFF));
    }

    @Test
    void overclockMultipliersAndBonusChanceScaleByTemperature() {
        assertEquals(0.0D, MagmaCoreThermalLogic.forgeSpeedMultiplier(1549), 1e-6);
        assertEquals(1.0D, MagmaCoreThermalLogic.forgeSpeedMultiplier(1550), 1e-6);
        assertEquals(1.0D, MagmaCoreThermalLogic.forgeSpeedMultiplier(1700), 1e-6);
        assertEquals(2.0D, MagmaCoreThermalLogic.forgeSpeedMultiplier(1701), 1e-6);

        assertEquals(1.0D, MagmaCoreThermalLogic.steamOutputMultiplier(1600), 1e-6);
        assertEquals(1.0D, MagmaCoreThermalLogic.steamOutputMultiplier(1700), 1e-6);
        assertEquals(1.5D, MagmaCoreThermalLogic.steamOutputMultiplier(1701), 1e-6);
        assertEquals(480, Math.round(MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK
                * MagmaCoreThermalLogic.steamOutputMultiplier(1780)));

        assertEquals(0.0F, MagmaCoreThermalLogic.overclockBonusChance(1700), 1e-6F);
        assertEquals(MagmaCoreThermalLogic.OVERCLOCK_BONUS_CHANCE,
                MagmaCoreThermalLogic.overclockBonusChance(1701), 1e-6F);
        assertEquals(MagmaCoreThermalLogic.OVERCLOCK_BONUS_CHANCE,
                MagmaCoreThermalLogic.overclockBonusChance(1849), 1e-6F);
        assertEquals(MagmaCoreThermalLogic.RAZOR_BONUS_CHANCE,
                MagmaCoreThermalLogic.overclockBonusChance(1850), 1e-6F);
    }

    @Test
    void comparatorOutputScalesFromAmbientToScram() {
        assertEquals(0, MagmaCoreThermalLogic.comparatorOutput(0));
        assertEquals(0, MagmaCoreThermalLogic.comparatorOutput(MagmaCoreThermalLogic.AMBIENT_K));
        assertEquals(11, MagmaCoreThermalLogic.comparatorOutput(MagmaCoreThermalLogic.NOMINAL_K));
        assertEquals(13, MagmaCoreThermalLogic.comparatorOutput(MagmaCoreThermalLogic.OVERCLOCK_FULL_COOL_THRESHOLD_K));
        assertEquals(15, MagmaCoreThermalLogic.comparatorOutput(MagmaCoreThermalLogic.SCRAM_K));
        assertEquals(15, MagmaCoreThermalLogic.comparatorOutput(2500));
    }
}
