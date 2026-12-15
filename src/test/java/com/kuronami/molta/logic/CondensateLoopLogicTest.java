package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves the condensate closed loop: tier recovery rates, the live-steam
 * cap that makes water multiplication impossible, fractional carry-over,
 * output room limits and the +20% preheat fuel bonus.
 */
class CondensateLoopLogicTest {

    /** Feeds {@code totalSteam} through the condenser in chunks, returns total condensate. */
    private static int condenseAll(int totalSteam, boolean exhaust, CondensateLoopLogic.CoolingTier tier) {
        return condenseAll(totalSteam, exhaust, tier, 100);
    }

    private static int condenseAll(int totalSteam, boolean exhaust, CondensateLoopLogic.CoolingTier tier,
            int recoveryBonusPercent) {
        int accumulator = 0;
        int produced = 0;
        int remaining = totalSteam;
        int chunk = 37; // deliberately unaligned with every ratio
        while (remaining > 0) {
            int stepIn = Math.min(chunk, remaining);
            var result = CondensateLoopLogic.condenseStep(
                    stepIn, exhaust, tier, Integer.MAX_VALUE / 2, accumulator, recoveryBonusPercent);
            produced += result.condensateProducedMb();
            accumulator = result.nextRemainderAccumulator();
            assertEquals(stepIn, result.steamConsumedMb(), "unbounded room must consume all offered steam");
            remaining -= stepIn;
        }
        return produced;
    }

    @Test
    void intakeRateIsSixteenMbPerTick() {
        assertEquals(16, CondensateLoopLogic.WATER_INTAKE_RATE_MB_PER_TICK);
    }

    @Test
    void exhaustRecoveryRatesMatchTiers() {
        // 5,000 mB exhaust steam -> 1,000 mB at 100%, scaled by the tier.
        assertEquals(800, condenseAll(5000, true, CondensateLoopLogic.CoolingTier.INDOOR));
        assertEquals(850, condenseAll(5000, true, CondensateLoopLogic.CoolingTier.OPEN_AIR));
        assertEquals(950, condenseAll(5000, true, CondensateLoopLogic.CoolingTier.ICE_COOLED));
    }

    @Test
    void tiersRankIceAboveOpenAirAboveIndoor() {
        int indoor = condenseAll(5000, true, CondensateLoopLogic.CoolingTier.INDOOR);
        int openAir = condenseAll(5000, true, CondensateLoopLogic.CoolingTier.OPEN_AIR);
        int ice = condenseAll(5000, true, CondensateLoopLogic.CoolingTier.ICE_COOLED);
        assertTrue(indoor < openAir && openAir < ice,
                "recovery must rank ICE_COOLED > OPEN_AIR > INDOOR");
    }

    @Test
    void liveSteamIsCappedAtIndoorRateEvenWhenIceCooled() {
        // Raw steam straight into the condenser never beats 80%, ice or not.
        assertEquals(800, condenseAll(5000, false, CondensateLoopLogic.CoolingTier.ICE_COOLED));
        assertEquals(800, condenseAll(5000, false, CondensateLoopLogic.CoolingTier.OPEN_AIR));
        assertEquals(CondensateLoopLogic.CoolingTier.INDOOR.recoveryPercent(),
                CondensateLoopLogic.effectiveRecoveryPercent(false, CondensateLoopLogic.CoolingTier.ICE_COOLED));
    }

    @Test
    void waterLoopCanNeverMultiplyWater() {
        // Boiler: 1 mB water -> 5 mB steam (WATER_TO_STEAM_RATIO).
        // Condenser: 5 mB live steam -> at best 5 * 0.80 / 5 = 0.8 mB back.
        int startWater = 10_000;
        int steam = startWater * SteamBalanceMath.WATER_TO_STEAM_RATIO;
        int backIceCooledLive = condenseAll(steam, false, CondensateLoopLogic.CoolingTier.ICE_COOLED);
        assertEquals(8_000, backIceCooledLive);
        assertTrue(backIceCooledLive < startWater, "live-steam loop must lose water");

        // Even the best exhaust path (95%, ice) cannot beat break-even:
        // a machine passes steam through 1:1, so 10,000 water -> 50,000 steam
        // -> 50,000 exhaust -> 9,500 condensate at best.
        int backExhaustIce = condenseAll(steam, true, CondensateLoopLogic.CoolingTier.ICE_COOLED);
        assertEquals(9_500, backExhaustIce);
        assertTrue(backExhaustIce < startWater, "exhaust loop must lose water");
    }

    @Test
    void fractionalRemainderIsPreservedAcrossTicks() {
        // 1 mB/t of exhaust steam indoors: work per tick = 80, condensate
        // needs 500 work units, so the first condensate appears at tick 7
        // (7*80=560) and the long-run rate is exact.
        int accumulator = 0;
        int produced = 0;
        int firstAtTick = -1;
        for (int tick = 1; tick <= 1000; tick++) {
            var result = CondensateLoopLogic.condenseStep(
                    1, true, CondensateLoopLogic.CoolingTier.INDOOR, 1_000_000, accumulator);
            accumulator = result.nextRemainderAccumulator();
            produced += result.condensateProducedMb();
            if (produced > 0 && firstAtTick < 0) {
                firstAtTick = tick;
            }
        }
        assertEquals(7, firstAtTick);
        assertEquals(160, produced); // 1000 mB * 0.80 / 5, exactly
    }

    @Test
    void remainderStaysInRange() {
        int accumulator = 0;
        for (int i = 0; i < 500; i++) {
            var result = CondensateLoopLogic.condenseStep(
                    13, true, CondensateLoopLogic.CoolingTier.ICE_COOLED, 1_000_000, accumulator);
            accumulator = result.nextRemainderAccumulator();
            assertTrue(accumulator >= 0 && accumulator < 500,
                    "remainder out of range: " + accumulator);
        }
    }

    @Test
    void fullOutputTankStopsConsumption() {
        var result = CondensateLoopLogic.condenseStep(
                1000, true, CondensateLoopLogic.CoolingTier.ICE_COOLED, 0, 123);
        assertEquals(0, result.steamConsumedMb());
        assertEquals(0, result.condensateProducedMb());
        assertEquals(123, result.nextRemainderAccumulator());
    }

    @Test
    void nearlyFullOutputOnlyConsumesNeededSteam() {
        // Room for 10 mB: at 95% that needs ceil((10*500 - 0) / 95) = 53 mB steam.
        var result = CondensateLoopLogic.condenseStep(
                1000, true, CondensateLoopLogic.CoolingTier.ICE_COOLED, 10, 0);
        assertEquals(10, result.condensateProducedMb());
        assertEquals(53, result.steamConsumedMb());
        assertTrue(result.nextRemainderAccumulator() >= 0
                        && result.nextRemainderAccumulator() < 500,
                "remainder out of range after room-limited step");
        // Chaining the remainder must not invent condensate: the same
        // 53 mB offered again with room produces at most 10 more.
        var next = CondensateLoopLogic.condenseStep(
                53, true, CondensateLoopLogic.CoolingTier.ICE_COOLED, 10,
                result.nextRemainderAccumulator());
        assertTrue(next.condensateProducedMb() <= 10,
                "room-limited chaining produced more than the room allows");
    }

    @Test
    void negativeInputsClampToZero() {
        var result = CondensateLoopLogic.condenseStep(
                -50, true, CondensateLoopLogic.CoolingTier.INDOOR, -10, -5);
        assertEquals(0, result.steamConsumedMb());
        assertEquals(0, result.condensateProducedMb());
        assertTrue(result.nextRemainderAccumulator() >= 0
                && result.nextRemainderAccumulator() < 500);
    }

    @Test
    void preheatBurnStepIsExactlyOnePointTwoTimesEfficient() {
        double base = 1.0;
        double withCondensate = CondensateLoopLogic.effectiveBurnStep(base, true);
        assertEquals(base / 1.20, withCondensate, 1.0E-9);
        // Same total fuel buys 1.20x the ticks (and therefore steam).
        assertEquals(1.20, base / withCondensate, 1.0E-9);
        assertEquals(base, CondensateLoopLogic.effectiveBurnStep(base, false), 1.0E-9);
        assertEquals(2.5 / 1.20,
                CondensateLoopLogic.effectiveBurnStep(2.5, true), 1.0E-9);
        assertEquals(0.0, CondensateLoopLogic.effectiveBurnStep(0.0, true), 1.0E-9);
    }

    @Test
    void nullTierFallsBackToIndoor() {
        assertEquals(CondensateLoopLogic.CoolingTier.INDOOR.recoveryPercent(),
                CondensateLoopLogic.effectiveRecoveryPercent(true, null));
        assertEquals(800, condenseAll(5000, true, null));
    }

    @Test
    void recoveryBonusNeverBreaksWaterSafetyCaps() {
        assertEquals(95, CondensateLoopLogic.effectiveRecoveryPercent(true,
                CondensateLoopLogic.CoolingTier.ICE_COOLED, 200));
        assertEquals(80, CondensateLoopLogic.effectiveRecoveryPercent(false,
                CondensateLoopLogic.CoolingTier.ICE_COOLED, 200));
        assertEquals(20, CondensateLoopLogic.effectiveRecoveryPercent(true,
                CondensateLoopLogic.CoolingTier.INDOOR, 25));
        // Exhaust at the 95% cap over 5:1 still loses water.
        assertTrue(condenseAll(5000, true, CondensateLoopLogic.CoolingTier.ICE_COOLED, 200) < 1000);
    }

    @Test
    void fuelBonusScalesBurnStep() {
        assertEquals(1.0, CondensateLoopLogic.effectiveBurnStep(1.0, true, 0), 1.0E-9);
        assertEquals(1.0 / 1.20, CondensateLoopLogic.effectiveBurnStep(1.0, true, 20), 1.0E-9);
        assertEquals(0.5, CondensateLoopLogic.effectiveBurnStep(1.0, true, 100), 1.0E-9);
        assertEquals(1.0, CondensateLoopLogic.effectiveBurnStep(1.0, false, 100), 1.0E-9);
    }
}
