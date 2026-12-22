package com.kuronami.molta.logic;

import com.kuronami.molta.logic.SteamPressureNetworkLogic.BoilerKind;
import com.kuronami.molta.logic.SteamPressureNetworkLogic.LoadResult;
import com.kuronami.molta.logic.SteamPressureNetworkLogic.PoolState;
import com.kuronami.molta.logic.SteamPressureNetworkLogic.UnloadResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SteamPressureNetworkLogicTest {

    private static final double EPS = 1e-9;
    private static final String STEAM = "molta:steam";
    private static final String SUPER_STEAM = "molta:superheated_steam";

    private static PoolState steamPool(long volumeMb, long amountMb) {
        return new PoolState(STEAM, true, false, volumeMb, amountMb);
    }

    private static PoolState superPool(long volumeMb, long amountMb) {
        return new PoolState(SUPER_STEAM, true, true, volumeMb, amountMb);
    }

    private record SimResult(long amountMb, int maxPressureMbar, int finalPressureMbar,
                             boolean everVenting, long reliefTotalMb) {
    }

    private static SimResult simulateBoiler(long volumeMb, long initialAmountMb, int baseOutputMb,
                                            int supplyRatedMbar, int reliefThresholdMbar,
                                            boolean superheated, int ticks) {
        long amount = initialAmountMb;
        int cap = reliefThresholdMbar > 0 ? reliefThresholdMbar : 0;
        int maxPressure = SteamPressureNetworkLogic.networkPressureMbar(
                amount, volumeMb, superheated, supplyRatedMbar, 0, 0, cap);
        boolean venting = false;
        boolean everVenting = false;
        long reliefTotal = 0;
        for (int tick = 0; tick < ticks; tick++) {
            int current = SteamPressureNetworkLogic.networkPressureMbar(
                    amount, volumeMb, superheated, supplyRatedMbar, 0, 0, cap);
            int push = SteamPressureNetworkLogic.computeBoilerPushMb(baseOutputMb, current, supplyRatedMbar);
            long accepted = Math.min(push, SteamPressureNetworkLogic.maxPoolAmount(volumeMb, true) - amount);
            amount += Math.max(0, accepted);
            int appliedCap = 0;
            if (reliefThresholdMbar > 0) {
                PoolState pool = superheated ? superPool(volumeMb, amount) : steamPool(volumeMb, amount);
                int raw = SteamPressureNetworkLogic.networkPressureMbar(
                        amount, volumeMb, superheated, supplyRatedMbar, Math.max(0, accepted), 0, 0);
                if (raw > reliefThresholdMbar) {
                    appliedCap = reliefThresholdMbar;
                }
                int bleed = SteamPressureNetworkLogic.computeReliefBleedMb(
                        pool, reliefThresholdMbar, SteamPressureNetworkLogic.RELIEF_MAX_RATE_MB_PER_TICK,
                        supplyRatedMbar, Math.max(0, accepted), 0);
                amount -= bleed;
                reliefTotal += bleed;
            }
            int after = SteamPressureNetworkLogic.networkPressureMbar(
                    amount, volumeMb, superheated, supplyRatedMbar, Math.max(0, accepted), 0, appliedCap);
            maxPressure = Math.max(maxPressure, after);
            venting = SteamPressureNetworkLogic.nextOverpressureState(venting, after, superheated);
            everVenting |= venting;
        }
        int finalCap = (reliefThresholdMbar > 0 && supplyRatedMbar > reliefThresholdMbar) ? reliefThresholdMbar : 0;
        int finalPressure = SteamPressureNetworkLogic.networkPressureMbar(
                amount, volumeMb, superheated, supplyRatedMbar, 0, 0, finalCap);
        return new SimResult(amount, maxPressure, finalPressure, everVenting, reliefTotal);
    }

    @Test
    void maxPoolCompressionBoundaries() {
        assertEquals(15_000, SteamPressureNetworkLogic.maxPoolAmount(10_000, true));
        assertEquals(10_000, SteamPressureNetworkLogic.maxPoolAmount(10_000, false));
        assertEquals(4, SteamPressureNetworkLogic.maxPoolAmount(3, true));
        assertEquals(3, SteamPressureNetworkLogic.maxPoolAmount(3, false));
        assertEquals(1, SteamPressureNetworkLogic.maxPoolAmount(1, true));
        assertEquals(0, SteamPressureNetworkLogic.maxPoolAmount(0, true));
        assertEquals(0, SteamPressureNetworkLogic.maxPoolAmount(-5, true));
        assertEquals(144_000, SteamPressureNetworkLogic.maxPoolAmount(
                SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB, true));
        assertEquals(512, SteamPressureNetworkLogic.MAX_SEGMENT_BLOCKS);
    }

    @Test
    void pressureMbarAndBarBoundaries() {
        assertEquals(0, SteamPressureNetworkLogic.pressureMbar(0, 10_000, false));
        assertEquals(0, SteamPressureNetworkLogic.pressureMbar(100, 0, false));
        assertEquals(0, SteamPressureNetworkLogic.pressureMbar(-1, 10_000, false));
        assertEquals(6_000, SteamPressureNetworkLogic.pressureMbar(10_000, 10_000, false));
        assertEquals(6_000, SteamPressureNetworkLogic.pressureMbar(15_000, 10_000, false));
        assertEquals(6_000, SteamPressureNetworkLogic.pressureMbar(5_000, 10_000, false));
        assertEquals(8_000, SteamPressureNetworkLogic.pressureMbar(10_000, 10_000, true));
        assertEquals(8_000, SteamPressureNetworkLogic.pressureMbar(15_000, 10_000, true));
        assertEquals(6.0, SteamPressureNetworkLogic.pressureBar(15_000, 10_000, false), EPS);
        assertEquals(8.0, SteamPressureNetworkLogic.pressureBar(15_000, 10_000, true), EPS);
        assertEquals(6.0, SteamPressureNetworkLogic.pressureBar(10_000, 10_000, false), EPS);

        // Supply/load model: supply rating governs steady pressure when active;
        // stored residual pressure (up to 6.0 / 8.0 BAR) takes over when unpowered.
        assertEquals(6_000, SteamPressureNetworkLogic.networkPressureMbar(1_000, 1_000, false, 0, 0, 0, 0));
        assertEquals(3_000, SteamPressureNetworkLogic.networkPressureMbar(500, 1_000, false, 0, 0, 0, 0));
        assertEquals(0, SteamPressureNetworkLogic.networkPressureMbar(0, 1_000, false, 0, 0, 0, 0));
        assertEquals(8_000, SteamPressureNetworkLogic.networkPressureMbar(1_000, 1_000, true, 0, 0, 0, 0));
        assertEquals(7_000, SteamPressureNetworkLogic.networkPressureMbar(1_000, 1_000, false, 7_000, 40, 40, 0));
        assertEquals(7_000, SteamPressureNetworkLogic.networkPressureMbar(1_000, 20_000, false, 7_000, 40, 40, 0));
        assertEquals(9_000, SteamPressureNetworkLogic.networkPressureMbar(1_000, 10_000, false, 11_500, 0, 0, 0));
        assertEquals(11_500, SteamPressureNetworkLogic.networkPressureMbar(1_000, 10_000, true, 11_500, 0, 0, 0));
        assertEquals(12_000, SteamPressureNetworkLogic.networkPressureMbar(1_000, 10_000, true, 15_000, 0, 0, 0));
        assertEquals(8_200, SteamPressureNetworkLogic.networkPressureMbar(1_000, 10_000, false, 9_000, 0, 0, 8_200));
    }

    @Test
    void storedPressureAllowsResidualDrainAndZeroWhenEmpty() {
        assertEquals(0, SteamPressureNetworkLogic.storedPressureMbar(0, 96_000, false));
        assertEquals(0, SteamPressureNetworkLogic.storedPressureMbar(1_000, 0, false));
        assertEquals(6_000, SteamPressureNetworkLogic.storedPressureMbar(96_000, 96_000, false));
        assertEquals(6_000, SteamPressureNetworkLogic.storedPressureMbar(144_000, 96_000, false));
        assertEquals(3_000, SteamPressureNetworkLogic.storedPressureMbar(48_000, 96_000, false));
        assertEquals(8_000, SteamPressureNetworkLogic.storedPressureMbar(96_000, 96_000, true));
        assertEquals(8_000, SteamPressureNetworkLogic.storedPressureMbar(144_000, 96_000, true));
        // Even 1 mB left in a huge drum keeps 1 mbar so consumers can empty it.
        assertEquals(1, SteamPressureNetworkLogic.storedPressureMbar(1, 96_000, false));
    }

    @Test
    void bufferUsesActualStoredSteamAmountNotRatedVolume() {
        int draw = SteamPressureNetworkLogic.greatForgePressImpactDrawMb(1);
        int nearlyEmptyDrum = SteamPressureNetworkLogic.networkPressureMbar(
                1_000, 96_000, false, 6_000, 0, draw, 0);
        int fullDrum = SteamPressureNetworkLogic.networkPressureMbar(
                96_000, 96_000, false, 6_000, 0, draw, 0);
        assertEquals(0, nearlyEmptyDrum, "1,000 mB in a 96,000 mB drum must sag completely under 3,200 mB draw");
        assertTrue(fullDrum > 5_700, "full 96,000 mB drum must damp 3,200 mB impact, got " + fullDrum);
    }

    @Test
    void poolStatePressureHelpersAndEmptyNormalization() {
        PoolState pool = steamPool(10_000, 14_000);
        assertEquals(6_000, pool.pressureMbar());
        assertEquals(6.0, pool.pressureBar(), EPS);
        assertEquals(15_000, pool.maxAmountMb());
        assertFalse(pool.isEmpty());
        PoolState emptied = new PoolState(STEAM, true, false, 10_000, 0);
        assertEquals("", emptied.fluidId());
        assertTrue(emptied.isEmpty());
        assertEquals(0, emptied.pressureMbar());
        assertEquals(0, SteamPressureNetworkLogic.pressureBar((PoolState) null), EPS);
        PoolState clamped = new PoolState(null, true, false, -3, -7);
        assertEquals("", clamped.fluidId());
        assertEquals(0, clamped.ratedVolumeMb());
        assertEquals(0, clamped.amountMb());
    }

    @Test
    void allocateSharesExactEvenVolumesAndCaps() {
        assertArrayEquals(new long[]{1_000, 1_000, 8_000},
                SteamPressureNetworkLogic.allocateShares(10_000, new long[]{1_000, 1_000, 8_000}, true));
        assertArrayEquals(new long[]{1_500, 1_500, 12_000},
                SteamPressureNetworkLogic.allocateShares(15_000, new long[]{1_000, 1_000, 8_000}, true));
        assertArrayEquals(new long[]{1_500, 1_500, 12_000},
                SteamPressureNetworkLogic.allocateShares(99_000, new long[]{1_000, 1_000, 8_000}, true));
        assertArrayEquals(new long[]{1_000, 1_000, 8_000},
                SteamPressureNetworkLogic.allocateShares(99_000, new long[]{1_000, 1_000, 8_000}, false));
        assertArrayEquals(new long[]{0, 0},
                SteamPressureNetworkLogic.allocateShares(100, new long[]{0, 0}, true));
        assertEquals(0, SteamPressureNetworkLogic.allocateShares(100, new long[0], true).length);
        assertArrayEquals(new long[]{0, 0},
                SteamPressureNetworkLogic.allocateShares(0, new long[]{1_000, 8_000}, true));
        assertArrayEquals(new long[]{0, 0},
                SteamPressureNetworkLogic.allocateShares(-5, new long[]{1_000, 8_000}, true));
    }

    @Test
    void allocateSharesRemainderGoesToFrontWithinCaps() {
        // 11 mB over 3+5 at 1.5x: floors 4 and 6, remainder skips the capped first member.
        assertArrayEquals(new long[]{4, 7},
                SteamPressureNetworkLogic.allocateShares(11, new long[]{3, 5}, true));
        // Even volumes at exactly 8.4 BAR pressure ratio split exactly.
        assertArrayEquals(new long[]{1_400, 1_400, 11_200},
                SteamPressureNetworkLogic.allocateShares(14_000, new long[]{1_000, 1_000, 8_000}, true));
    }

    @Test
    void allocateSharesConservationAcross100Patterns() {
        Random random = new Random(20261215L);
        long[] choices = {1, 3, 7, 11, 97, 1_000, 8_000, 8_003, 96_000};
        for (int iteration = 0; iteration < 100; iteration++) {
            int count = 1 + random.nextInt(6);
            long[] volumes = new long[count];
            for (int i = 0; i < count; i++) {
                volumes[i] = choices[random.nextInt(choices.length)];
            }
            boolean compressible = iteration % 2 == 0;
            long volumeTotal = 0;
            long capTotal = 0;
            for (long volume : volumes) {
                volumeTotal += volume;
                capTotal += SteamPressureNetworkLogic.maxPoolAmount(volume, compressible);
            }
            long total = capTotal == 0 ? 0 : (long) (random.nextDouble() * (capTotal + 1));
            long[] shares = SteamPressureNetworkLogic.allocateShares(total, volumes, compressible);
            assertEquals(count, shares.length);
            long sum = 0;
            for (int i = 0; i < count; i++) {
                long cap = SteamPressureNetworkLogic.maxPoolAmount(volumes[i], compressible);
                assertTrue(shares[i] >= 0 && shares[i] <= cap,
                        "share out of bounds at iteration " + iteration);
                sum += shares[i];
            }
            long expected = Math.min(total, SteamPressureNetworkLogic.maxPoolAmount(volumeTotal, compressible));
            assertEquals(Math.min(expected, capTotal), sum, "conservation failed at iteration " + iteration);
        }
    }

    @Test
    void unloadSequentialPipesAndDrumKeepsRatioAndReloadsExactly() {
        long drum = SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB;
        PoolState pool = steamPool(106_000, 148_400);
        assertEquals(6_000, pool.pressureMbar());
        int[] members = {1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, (int) drum};
        List<Integer> savedOrder = new ArrayList<>();
        PoolState current = pool;
        for (int member : members) {
            UnloadResult result = SteamPressureNetworkLogic.unloadMember(current, member);
            savedOrder.add(result.savedShareMb());
            current = result.remainingPool();
            if (current.ratedVolumeMb() > 0) {
                assertEquals(current.ratedVolumeMb() * 14, current.amountMb() * 10);
                long ratioMbar = (current.amountMb() * 6_000L) / current.ratedVolumeMb();
                assertEquals(8_400L, ratioMbar, "amount-to-volume ratio jumped after unload");
            } else {
                assertEquals(0, current.pressureMbar());
            }
        }
        assertEquals(0, current.ratedVolumeMb());
        assertEquals(0, current.amountMb());
        long savedTotal = savedOrder.stream().mapToLong(Integer::longValue).sum();
        assertEquals(148_400, savedTotal);

        PoolState reloaded = PoolState.empty();
        for (int i = 0; i < members.length; i++) {
            LoadResult loaded = SteamPressureNetworkLogic.loadMember(
                    reloaded, members[i], savedOrder.get(i), STEAM, true, false);
            assertEquals(0, loaded.leftoverMb());
            reloaded = loaded.pool();
        }
        assertEquals(106_000, reloaded.ratedVolumeMb());
        assertEquals(148_400, reloaded.amountMb());
        assertEquals(8_400L, (reloaded.amountMb() * 6_000L) / reloaded.ratedVolumeMb());
    }

    @Test
    void unloadDrumFirstBulkKeepsRatio() {
        PoolState pool = steamPool(106_000, 148_400);
        UnloadResult drumOut = SteamPressureNetworkLogic.unloadMember(
                pool, (int) SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB);
        assertEquals(134_400, drumOut.savedShareMb());
        assertEquals(10_000, drumOut.remainingPool().ratedVolumeMb());
        assertEquals(14_000, drumOut.remainingPool().amountMb());
        assertEquals(8_400L, (drumOut.remainingPool().amountMb() * 6_000L) / drumOut.remainingPool().ratedVolumeMb());

        UnloadResult pipeOut = SteamPressureNetworkLogic.unloadMember(drumOut.remainingPool(), 5_000);
        assertEquals(7_000, pipeOut.savedShareMb());
        assertEquals(8_400L, (pipeOut.remainingPool().amountMb() * 6_000L) / pipeOut.remainingPool().ratedVolumeMb());
    }

    @Test
    void unloadAt80BarKeepsRatioAndNeverApproachesOverpressure() {
        PoolState pool = steamPool(106_000, 141_333);
        assertEquals(6_000, pool.pressureMbar());
        int[] members = {96_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000};
        PoolState current = pool;
        long savedTotal = 0;
        for (int member : members) {
            UnloadResult result = SteamPressureNetworkLogic.unloadMember(current, member);
            savedTotal += result.savedShareMb();
            current = result.remainingPool();
            if (current.ratedVolumeMb() > 0) {
                long ratioMbar = (current.amountMb() * 6_000L) / current.ratedVolumeMb();
                assertTrue(ratioMbar >= 7_900 && ratioMbar <= 8_500, "ratioMbar=" + ratioMbar);
            } else {
                assertEquals(0, current.pressureMbar());
            }
        }
        assertEquals(141_333, savedTotal);
        // Unloading a single pipe from a small pool keeps the ratio too.
        UnloadResult single = SteamPressureNetworkLogic.unloadMember(steamPool(10_000, 14_000), 1_000);
        assertEquals(1_400, single.savedShareMb());
        assertEquals(8_400L, (single.remainingPool().amountMb() * 6_000L) / single.remainingPool().ratedVolumeMb());
        // Zero and oversized members are safe.
        assertEquals(0, SteamPressureNetworkLogic.unloadMember(pool, 0).savedShareMb());
        UnloadResult all = SteamPressureNetworkLogic.unloadMember(steamPool(1_000, 1_400), 8_000);
        assertEquals(1_400, all.savedShareMb());
        assertEquals(0, all.remainingPool().amountMb());
    }

    @Test
    void splitAndMergeExactConservation() {
        PoolState pool = steamPool(106_000, 148_400);
        long[] partitions = {1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 96_000};
        List<PoolState> parts = SteamPressureNetworkLogic.splitPool(pool, partitions);
        assertEquals(11, parts.size());
        assertEquals(148_400, parts.stream().mapToLong(PoolState::amountMb).sum());
        assertEquals(106_000, parts.stream().mapToLong(PoolState::ratedVolumeMb).sum());
        PoolState merged = SteamPressureNetworkLogic.mergePools(parts);
        assertEquals(pool.ratedVolumeMb(), merged.ratedVolumeMb());
        assertEquals(pool.amountMb(), merged.amountMb());
        assertEquals(STEAM, merged.fluidId());
        assertEquals(6_000, merged.pressureMbar());

        List<PoolState> coarse = SteamPressureNetworkLogic.splitPool(pool, new long[]{3_000, 7_000, 96_000});
        assertEquals(4_200, coarse.get(0).amountMb());
        assertEquals(9_800, coarse.get(1).amountMb());
        assertEquals(134_400, coarse.get(2).amountMb());
        assertEquals(148_400, SteamPressureNetworkLogic.mergePools(coarse).amountMb());
        assertTrue(SteamPressureNetworkLogic.splitPool(pool, new long[0]).isEmpty());
        assertTrue(SteamPressureNetworkLogic.splitPool(null, partitions).isEmpty());
    }

    @Test
    void splitOddVolumesRemainderAndMerge() {
        PoolState pool = steamPool(10_000, 9_999);
        List<PoolState> parts = SteamPressureNetworkLogic.splitPool(pool, new long[]{3_333, 3_333, 3_334});
        assertEquals(3_333, parts.get(0).amountMb());
        assertEquals(3_333, parts.get(1).amountMb());
        assertEquals(3_333, parts.get(2).amountMb());
        assertEquals(9_999, parts.stream().mapToLong(PoolState::amountMb).sum());
        assertEquals(9_999, SteamPressureNetworkLogic.mergePools(parts).amountMb());
    }

    @Test
    void loadMemberCompatibleCapAndLeftover() {
        PoolState base = steamPool(10_000, 14_000);
        LoadResult ok = SteamPressureNetworkLogic.loadMember(base, 1_000, 1_400, STEAM, true, false);
        assertEquals(0, ok.leftoverMb());
        assertEquals(11_000, ok.pool().ratedVolumeMb());
        assertEquals(15_400, ok.pool().amountMb());

        LoadResult overflow = SteamPressureNetworkLogic.loadMember(base, 1_000, 10_000, STEAM, true, false);
        assertEquals(16_500, overflow.pool().maxAmountMb());
        assertEquals(16_500, overflow.pool().amountMb());
        assertEquals(7_500, overflow.leftoverMb());

        LoadResult zeroMember = SteamPressureNetworkLogic.loadMember(base, 0, 500, STEAM, true, false);
        assertEquals(500, zeroMember.leftoverMb());
        assertEquals(base.amountMb(), zeroMember.pool().amountMb());
    }

    @Test
    void loadMemberIncompatibleRejectedAndEmptyAdoptsFluid() {
        PoolState base = steamPool(10_000, 14_000);
        LoadResult rejected = SteamPressureNetworkLogic.loadMember(
                base, 1_000, 500, "minecraft:water", false, false);
        assertEquals(500, rejected.leftoverMb());
        assertEquals(10_000, rejected.pool().ratedVolumeMb());
        assertEquals(14_000, rejected.pool().amountMb());
        assertEquals(STEAM, rejected.pool().fluidId());

        LoadResult adopted = SteamPressureNetworkLogic.loadMember(
                PoolState.empty(), (int) SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB, 134_400, STEAM, true, false);
        assertEquals(0, adopted.leftoverMb());
        assertEquals(96_000, adopted.pool().ratedVolumeMb());
        assertEquals(134_400, adopted.pool().amountMb());
        assertEquals(6_000, adopted.pool().pressureMbar());

        PoolState emptyVolume = new PoolState("", false, false, 8_000, 0);
        LoadResult intoEmpty = SteamPressureNetworkLogic.loadMember(emptyVolume, 1_000, 1_400, SUPER_STEAM, true, true);
        assertEquals(SUPER_STEAM, intoEmpty.pool().fluidId());
        assertTrue(intoEmpty.pool().superheated());
        assertEquals(9_000, intoEmpty.pool().ratedVolumeMb());
    }

    @Test
    void mergePoolsSameFluidEmptyAndIncompatibleExcluded() {
        PoolState merged = SteamPressureNetworkLogic.mergePools(List.of(
                steamPool(10_000, 14_000),
                new PoolState("", false, false, 8_000, 0),
                steamPool(96_000, 134_400)));
        assertEquals(114_000, merged.ratedVolumeMb());
        assertEquals(148_400, merged.amountMb());

        PoolState mixed = SteamPressureNetworkLogic.mergePools(List.of(
                steamPool(10_000, 10_000),
                new PoolState("minecraft:water", false, false, 10_000, 5_000)));
        assertEquals(STEAM, mixed.fluidId());
        assertEquals(10_000, mixed.ratedVolumeMb());
        assertEquals(10_000, mixed.amountMb());

        assertEquals(0, SteamPressureNetworkLogic.mergePools(List.of()).amountMb());
        assertEquals(0, SteamPressureNetworkLogic.mergePools(null).ratedVolumeMb());
    }

    @Test
    void boilerPressureCapsTable() {
        assertEquals(4_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 0, 3, false, false, false));
        assertEquals(5_800, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 1, 3, false, false, false));
        assertEquals(7_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, false, false));
        assertEquals(7_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 9, 3, false, false, false));
        assertEquals(4_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, -1, 3, false, false, false));

        assertEquals(5_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_BOILER, 0, 3, false, false, false));
        assertEquals(6_800, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_BOILER, 1, 3, false, false, false));
        assertEquals(8_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_BOILER, 2, 3, false, false, false));
        assertEquals(8_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_BOILER, 5, 3, false, false, false));

        assertEquals(7_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.HIGH_PRESSURE_BOILER, 2, 5, false, false, false));
        assertEquals(9_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.HIGH_PRESSURE_BOILER, 0, 3, true, false, false));
        assertEquals(9_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.HIGH_PRESSURE_BOILER, 0, 5, true, false, false));

        assertEquals(10_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_CORE, 0, 3, true, false, false));
        assertEquals(4_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                null, 0, 3, false, false, false));
    }

    @Test
    void boilerPressureCapsOverdriveAndAuxBurner() {
        assertEquals(9_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, true, false));
        assertEquals(9_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, false, true));
        assertEquals(9_000, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 0, 3, false, true, false));
        assertEquals(9_200, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_BOILER, 0, 3, false, true, false));
        assertEquals(11_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.HIGH_PRESSURE_BOILER, 0, 5, true, true, false));
        assertEquals(11_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_CORE, 0, 3, true, false, true));
        assertEquals(11_500, SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_CORE, 0, 3, true, true, true));
        // Normal ratings stay well below the overpressure enter threshold without overdrive.
        assertFalse(SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, false, false) > 8_500);
        assertFalse(SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.MAGMA_BOILER, 2, 3, false, false, false) > 8_500);
    }

    @Test
    void boilerPushCurve() {
        // In the supply/load model a running boiler delivers its rated output regardless of pressure.
        assertEquals(100, SteamPressureNetworkLogic.computeBoilerPushMb(100, 7_000, 7_000));
        assertEquals(100, SteamPressureNetworkLogic.computeBoilerPushMb(100, 9_000, 7_000));
        assertEquals(0, SteamPressureNetworkLogic.computeBoilerPushMb(0, 0, 7_000));
        assertEquals(0, SteamPressureNetworkLogic.computeBoilerPushMb(100, 0, 0));
        assertEquals(100, SteamPressureNetworkLogic.computeBoilerPushMb(100, 0, 7_000));
        assertEquals(100, SteamPressureNetworkLogic.computeBoilerPushMb(100, 6_000, 7_000));
    }

    @Test
    void consumerDrawCurve() {
        assertEquals(0, SteamPressureNetworkLogic.computeConsumerDrawMb(0, 4_000, false));
        assertEquals(0, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 0, false));
        assertEquals(100, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 4_000, false));
        assertEquals(50, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 2_000, false));
        assertEquals(25, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 1_000, false));
        assertEquals(100, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 9_000, false));
        assertEquals(1, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 10, false));
        assertEquals(100, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 6_000, true));
        assertEquals(50, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 3_000, true));
        assertEquals(67, SteamPressureNetworkLogic.computeConsumerDrawMb(100, 4_000, true));
    }

    @Test
    void greatForgeImpactScaling() {
        int previous = 0;
        for (int batch = 1; batch <= 8; batch++) {
            int draw = SteamPressureNetworkLogic.greatForgePressImpactDrawMb(batch);
            assertTrue(draw > previous, "impact draw must grow with batch");
            previous = draw;
        }
        assertEquals(3_200, SteamPressureNetworkLogic.greatForgePressImpactDrawMb(1));
        assertEquals(6_400, SteamPressureNetworkLogic.greatForgePressImpactDrawMb(8));
        assertEquals(4_571, SteamPressureNetworkLogic.greatForgePressImpactDrawMb(4));
        assertEquals(6_400, SteamPressureNetworkLogic.greatForgePressImpactDrawMb(99));
        assertEquals(0, SteamPressureNetworkLogic.greatForgePressImpactDrawMb(0));
    }

    @Test
    void overpressureHysteresisBoundaries() {
        assertFalse(SteamPressureNetworkLogic.nextOverpressureState(false, 8_500, false));
        assertTrue(SteamPressureNetworkLogic.nextOverpressureState(false, 8_501, false));
        assertTrue(SteamPressureNetworkLogic.nextOverpressureState(true, 8_500, false));
        assertTrue(SteamPressureNetworkLogic.nextOverpressureState(true, 8_200, false));
        assertTrue(SteamPressureNetworkLogic.nextOverpressureState(true, 8_001, false));
        assertFalse(SteamPressureNetworkLogic.nextOverpressureState(true, 8_000, false));
        assertFalse(SteamPressureNetworkLogic.nextOverpressureState(false, 11_000, true));
        assertTrue(SteamPressureNetworkLogic.nextOverpressureState(false, 11_001, true));
        assertTrue(SteamPressureNetworkLogic.nextOverpressureState(true, 10_700, true));
        assertFalse(SteamPressureNetworkLogic.nextOverpressureState(true, 10_500, true));
    }

    @Test
    void hysteresisNoChatterSequence() {
        boolean venting = false;
        venting = SteamPressureNetworkLogic.nextOverpressureState(venting, 8_400, false);
        assertFalse(venting);
        venting = SteamPressureNetworkLogic.nextOverpressureState(venting, 8_600, false);
        assertTrue(venting);
        venting = SteamPressureNetworkLogic.nextOverpressureState(venting, 8_400, false);
        assertTrue(venting);
        venting = SteamPressureNetworkLogic.nextOverpressureState(venting, 8_600, false);
        assertTrue(venting);
        venting = SteamPressureNetworkLogic.nextOverpressureState(venting, 8_100, false);
        assertTrue(venting);
        venting = SteamPressureNetworkLogic.nextOverpressureState(venting, 8_000, false);
        assertFalse(venting);
        venting = SteamPressureNetworkLogic.nextOverpressureState(venting, 8_200, false);
        assertFalse(venting);
    }

    @Test
    void reliefBleedUnit() {
        PoolState fullNormal = steamPool(10_000, 15_000);
        // Supply at 9.0 BAR (> 8.2 BAR AUTO): target = 8200 * 10000 / 9000 = 9111, excess = 5889 -> rate capped at 600.
        assertEquals(600, SteamPressureNetworkLogic.computeReliefBleedMb(
                fullNormal, SteamPressureNetworkLogic.RELIEF_DEFAULT_NORMAL_MBAR,
                SteamPressureNetworkLogic.RELIEF_MAX_RATE_MB_PER_TICK, 9_000, 0, 0));
        // Just above target: bleeds only the excess, never draining steam to zero.
        assertEquals(100, SteamPressureNetworkLogic.computeReliefBleedMb(
                steamPool(9_000, 8_300), 8_200, 600, 9_000, 0, 0));
        // At or below threshold: bleeds 0 mB (never wastes steam).
        assertEquals(0, SteamPressureNetworkLogic.computeReliefBleedMb(
                fullNormal, SteamPressureNetworkLogic.RELIEF_DEFAULT_NORMAL_MBAR, 600, 7_000, 0, 0));
        assertEquals(0, SteamPressureNetworkLogic.computeReliefBleedMb(
                fullNormal, SteamPressureNetworkLogic.RELIEF_DEFAULT_NORMAL_MBAR, 600, 8_200, 0, 0));
        assertEquals(0, SteamPressureNetworkLogic.computeReliefBleedMb(
                steamPool(9_000, 8_200), 8_200, 600, 9_000, 0, 0));
        assertEquals(0, SteamPressureNetworkLogic.computeReliefBleedMb(fullNormal, 8_200, 0, 9_000, 0, 0));
        assertEquals(0, SteamPressureNetworkLogic.computeReliefBleedMb(null, 8_200, 600, 9_000, 0, 0));

        // Superheated supply at 11.5 BAR (> 10.5 BAR AUTO): target = 10500 * 10000 / 11500 = 9130.
        assertEquals(600, SteamPressureNetworkLogic.computeReliefBleedMb(
                superPool(10_000, 15_000), SteamPressureNetworkLogic.RELIEF_DEFAULT_SUPER_MBAR, 600, 11_500, 0, 0));
        assertEquals(0, SteamPressureNetworkLogic.computeReliefBleedMb(
                superPool(10_000, 15_000), SteamPressureNetworkLogic.RELIEF_DEFAULT_SUPER_MBAR, 600, 9_500, 0, 0));
    }

    @Test
    void regulatorTransferMaintainsDownstreamTarget() {
        PoolState upstream = steamPool(10_000, 13_333);
        assertEquals(6_000, upstream.pressureMbar());
        PoolState downstream = new PoolState("", false, false, 10_000, 0);
        long totalBefore = upstream.amountMb() + downstream.amountMb();
        for (int tick = 0; tick < 100; tick++) {
            int moved = SteamPressureNetworkLogic.computeRegulatorTransferMb(
                    upstream, downstream, 3_600, SteamPressureNetworkLogic.REGULATOR_MAX_TRANSFER_MB_PER_TICK);
            upstream = steamPool(upstream.ratedVolumeMb(), upstream.amountMb() - moved);
            downstream = steamPool(downstream.ratedVolumeMb(), downstream.amountMb() + moved);
            assertTrue(downstream.amountMb() <= 6_000, "downstream overshot its target");
            assertTrue(downstream.pressureMbar() <= 6_000);
            if (moved == 0) {
                break;
            }
        }
        assertEquals(6_000, downstream.amountMb());
        assertEquals(7_333, upstream.amountMb());
        assertEquals(totalBefore, upstream.amountMb() + downstream.amountMb());
        assertEquals(0, SteamPressureNetworkLogic.computeRegulatorTransferMb(
                upstream, downstream, 3_600, SteamPressureNetworkLogic.REGULATOR_MAX_TRANSFER_MB_PER_TICK));
    }

    @Test
    void regulatorBlocksIncompatibleEmptyUpstreamAndRateLimit() {
        PoolState upstream = steamPool(10_000, 13_333);
        PoolState waterDown = new PoolState("minecraft:water", false, false, 10_000, 1_000);
        assertEquals(0, SteamPressureNetworkLogic.computeRegulatorTransferMb(upstream, waterDown, 3_600, 800));
        PoolState emptyUp = new PoolState("", false, false, 10_000, 0);
        PoolState down = new PoolState("", false, false, 10_000, 0);
        assertEquals(0, SteamPressureNetworkLogic.computeRegulatorTransferMb(emptyUp, down, 3_600, 800));
        assertEquals(800, SteamPressureNetworkLogic.computeRegulatorTransferMb(upstream, down, 3_600, 800));
        assertEquals(0, SteamPressureNetworkLogic.computeRegulatorTransferMb(upstream, down, 3_600, 0));
        assertEquals(0, SteamPressureNetworkLogic.computeRegulatorTransferMb(null, down, 3_600, 800));
        // A superheated upstream fills an empty downstream against the superheated base.
        PoolState superUp = superPool(10_000, 10_000);
        assertEquals(800, SteamPressureNetworkLogic.computeRegulatorTransferMb(superUp, down, 4_800, 800));
        PoolState superDown = superPool(10_000, 0);
        // Empty superheated downstream created above has no fluid; amount 0 target still uses upstream base.
        assertEquals(0, SteamPressureNetworkLogic.computeRegulatorTransferMb(superUp, superDown, 0, 800));
    }

    @Test
    void normalOperationEquilibratesQuietlyWithoutOverpressure() {
        int rated = SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, false, false);
        assertEquals(7_000, rated);
        SimResult singlePipe = simulateBoiler(1_000, 0, 72, rated, -1, false, 1_000);
        SimResult loopPipes = simulateBoiler(20_000, 0, 72, rated, -1, false, 1_000);
        assertFalse(singlePipe.everVenting());
        assertFalse(loopPipes.everVenting());
        assertTrue(singlePipe.maxPressureMbar() <= 8_500, "normal operation crossed into overpressure");
        assertTrue(loopPipes.maxPressureMbar() <= 8_500, "normal loop crossed into overpressure");
        assertEquals(7_000, singlePipe.finalPressureMbar());
        assertEquals(7_000, loopPipes.finalPressureMbar());
    }

    @Test
    void overdriveBypassEntersOverpressure() {
        int rated = SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, true, false);
        assertEquals(9_000, rated);
        SimResult result = simulateBoiler(10_000, 10_000, 120, rated, -1, false, 1_000);
        assertTrue(result.everVenting(), "bypass operation must reach the vent");
        assertTrue(result.maxPressureMbar() > 8_500);
        assertTrue(result.finalPressureMbar() >= 8_500);
    }

    @Test
    void auxBurnerLitEntersOverpressure() {
        int rated = SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, false, true);
        assertEquals(9_000, rated);
        SimResult result = simulateBoiler(10_000, 10_000, 120, rated, -1, false, 1_000);
        assertTrue(result.everVenting());
        assertTrue(result.maxPressureMbar() > 8_500);
        // Superheated overdrive reaches the 11.0 BAR vent threshold.
        int superRated = SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.HIGH_PRESSURE_BOILER, 0, 5, true, true, false);
        assertEquals(11_500, superRated);
        SimResult superResult = simulateBoiler(10_000, 10_000, 120, superRated, -1, true, 1_000);
        assertTrue(superResult.everVenting());
        assertTrue(superResult.maxPressureMbar() > 11_000);
    }

    @Test
    void reliefValveSuppressesMaxOutputWithBypass() {
        int rated = SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                BoilerKind.STEAM_BOILER, 2, 3, false, true, false);
        assertEquals(9_000, rated);
        // 300 mB/t is the largest boiler output used here; the relief rate is 600 mB/t.
        SimResult result = simulateBoiler(10_000, 10_000, 300, rated,
                SteamPressureNetworkLogic.RELIEF_DEFAULT_NORMAL_MBAR, false, 1_000);
        assertTrue(result.reliefTotalMb() > 0, "relief valve never bled");
        assertFalse(result.everVenting());
        assertTrue(result.maxPressureMbar() <= 8_200, "relief failed to hold pressure at 8.2 BAR");
        assertEquals(8_200, result.finalPressureMbar());
        assertTrue(result.amountMb() > 0, "relief valve starved steam");
    }

    @Test
    void forgeImpactPipesVsDrumPressureDrop() {
        int draw = SteamPressureNetworkLogic.greatForgePressImpactDrawMb(1);
        assertEquals(3_200, draw);

        PoolState pipesOnly = steamPool(10_000, 10_000);
        int afterPipes = SteamPressureNetworkLogic.networkPressureMbar(
                pipesOnly.amountMb(), pipesOnly.ratedVolumeMb(), false, 6_000, 0, draw, 0);
        assertTrue(6_000 - afterPipes > 1_000, "pipes-only pool should sag hard on one impact, drop=" + (6_000 - afterPipes));

        PoolState withDrum = steamPool(106_000, 106_000);
        int afterDrum = SteamPressureNetworkLogic.networkPressureMbar(
                withDrum.amountMb(), withDrum.ratedVolumeMb(), false, 6_000, 0, draw, 0);
        int drop = 6_000 - afterDrum;
        assertTrue(drop > 0 && drop < 300, "drum pool drop must stay under 0.3 BAR, was " + drop);
    }

    @Test
    void pipeCountDoesNotDiluteSteadyPressure() {
        int single = SteamPressureNetworkLogic.networkPressureMbar(1_000, 1_000, false, 7_000, 72, 16, 0);
        int loop20 = SteamPressureNetworkLogic.networkPressureMbar(20_000, 20_000, false, 7_000, 72, 16, 0);
        assertEquals(7_000, single);
        assertEquals(7_000, loop20);
    }

    @Test
    void constantsMatchDesignTable() {
        assertEquals(1_000, SteamPressureNetworkLogic.PIPE_VOLUME_MB);
        assertEquals(8_000, SteamPressureNetworkLogic.TANK_BLOCK_VOLUME_MB);
        assertEquals(96_000, SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB);
        assertEquals(6_000, SteamPressureNetworkLogic.NORMAL_BASE_MBAR);
        assertEquals(8_000, SteamPressureNetworkLogic.SUPERHEATED_BASE_MBAR);
        assertEquals(8_500, SteamPressureNetworkLogic.OVERPRESSURE_ENTER_NORMAL_MBAR);
        assertEquals(8_000, SteamPressureNetworkLogic.OVERPRESSURE_EXIT_NORMAL_MBAR);
        assertEquals(11_000, SteamPressureNetworkLogic.OVERPRESSURE_ENTER_SUPER_MBAR);
        assertEquals(10_500, SteamPressureNetworkLogic.OVERPRESSURE_EXIT_SUPER_MBAR);
        assertEquals(8_200, SteamPressureNetworkLogic.RELIEF_DEFAULT_NORMAL_MBAR);
        assertEquals(10_500, SteamPressureNetworkLogic.RELIEF_DEFAULT_SUPER_MBAR);
        assertEquals(8_200, SteamPressureNetworkLogic.REGULATOR_OPEN_NORMAL_MBAR);
        assertEquals(10_500, SteamPressureNetworkLogic.REGULATOR_OPEN_SUPER_MBAR);
        assertEquals(600, SteamPressureNetworkLogic.RELIEF_MAX_RATE_MB_PER_TICK);
        assertEquals(40, SteamPressureNetworkLogic.VENT_BLEED_MB_PER_TICK);
        assertEquals(120, SteamPressureNetworkLogic.WHISTLE_COOLDOWN_TICKS);
        assertEquals(800, SteamPressureNetworkLogic.REGULATOR_MAX_TRANSFER_MB_PER_TICK);
        assertEquals(3_200, SteamPressureNetworkLogic.GREAT_FORGE_IMPACT_BASE_MB);
        assertEquals(6_400, SteamPressureNetworkLogic.GREAT_FORGE_IMPACT_MAX_MB);
        assertEquals(9_000, SteamPressureNetworkLogic.maxPressureMbar(false));
        assertEquals(12_000, SteamPressureNetworkLogic.maxPressureMbar(true));
    }
}
