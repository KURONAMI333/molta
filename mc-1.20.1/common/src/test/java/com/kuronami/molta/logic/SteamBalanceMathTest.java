package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SteamBalanceMathTest {

    @Test
    void coalYields64000Mb() {
        assertEquals(64_000, SteamBalanceMath.COAL_STEAM_MB);
        // T1 rate: 40 mB/t for 1,600 t of coal.
        assertEquals(SteamBalanceMath.COAL_STEAM_MB,
                SteamBalanceMath.BOILER_STEAM_PER_TICK * 1600);
    }

    @Test
    void lavaBucketIsExplicit120000Mb() {
        assertEquals(120_000, SteamBalanceMath.LAVA_BUCKET_STEAM_MB);
    }

    @Test
    void geothermalFuelPer1000MbIs240000Mb() {
        assertEquals(240_000L, SteamBalanceMath.GEOTHERMAL_FUEL_PER_1000MB_STEAM);
    }

    @Test
    void waterToSteamRatioIsOneToFive() {
        assertEquals(5, SteamBalanceMath.WATER_TO_STEAM_RATIO);
        assertEquals(8, SteamBalanceMath.BOILER_WATER_PER_TICK);
        assertEquals(40, SteamBalanceMath.BOILER_STEAM_PER_TICK);
        assertEquals(SteamBalanceMath.BOILER_STEAM_PER_TICK,
                SteamBalanceMath.steamForWater(SteamBalanceMath.BOILER_WATER_PER_TICK));
        assertEquals(SteamBalanceMath.BOILER_WATER_PER_TICK,
                SteamBalanceMath.waterForSteam(SteamBalanceMath.BOILER_STEAM_PER_TICK));
    }
}
