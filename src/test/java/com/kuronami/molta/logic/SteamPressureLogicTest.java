package com.kuronami.molta.logic;

import com.kuronami.molta.logic.SteamPressureLogic.Band;
import com.kuronami.molta.logic.SteamPressureLogic.Profile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SteamPressureLogicTest {
    private static final double EPS = 1e-9;

    @Test
    void computeBarScalesWithFillAndSteamKind() {
        assertEquals(0.0, SteamPressureLogic.computeBar(0, 4000, false, 0, 0.0), EPS);
        assertEquals(3.0, SteamPressureLogic.computeBar(2000, 4000, false, 0, 0.0), EPS);
        assertEquals(6.0, SteamPressureLogic.computeBar(4000, 4000, false, 0, 0.0), EPS);
        assertEquals(10.0, SteamPressureLogic.computeBar(4000, 4000, true, 0, 0.0), EPS);
        assertEquals(6.0, SteamPressureLogic.computeBar(9000, 4000, false, 0, 0.0), EPS);
    }

    @Test
    void computeBarAddsBellowsUpToTwoAndClampsAtTen() {
        assertEquals(6.85, SteamPressureLogic.computeBar(4000, 4000, false, 1, 0.0), EPS);
        assertEquals(7.7, SteamPressureLogic.computeBar(4000, 4000, false, 2, 0.0), EPS);
        // A third bellows adds nothing: the cap is 2 everywhere.
        assertEquals(7.7, SteamPressureLogic.computeBar(4000, 4000, false, 3, 0.0), EPS);
        assertEquals(7.7, SteamPressureLogic.computeBar(4000, 4000, false, 9, 0.0), EPS);
        assertEquals(10.0, SteamPressureLogic.computeBar(4000, 4000, true, 3, 0.0), EPS);
    }

    @Test
    void computeBarHonoursRegulatorCapAndOpenCap() {
        assertEquals(3.5, SteamPressureLogic.computeBar(4000, 4000, false, 0, 3.5), EPS);
        assertEquals(2.0, SteamPressureLogic.computeBar(4000, 4000, true, 0, 2.0), EPS);
        assertEquals(6.0, SteamPressureLogic.computeBar(4000, 4000, false, 0, 0.0), EPS);
    }

    @Test
    void classifyHeavyBands() {
        assertEquals(Band.LOW, SteamPressureLogic.classify(1.4, Profile.HEAVY, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(1.5, Profile.HEAVY, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(4.5, Profile.HEAVY, false));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(4.6, Profile.HEAVY, false));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(8.8, Profile.HEAVY, true));
        assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(8.9, Profile.HEAVY, true));
    }

    @Test
    void classifyPrecisionBandsOrdinaryAndSuperheated() {
        assertEquals(Band.LOW, SteamPressureLogic.classify(2.4, Profile.PRECISION, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(2.5, Profile.PRECISION, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(4.8, Profile.PRECISION, false));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(4.9, Profile.PRECISION, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(5.0, Profile.PRECISION, true));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(7.5, Profile.PRECISION, true));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(8.2, Profile.PRECISION, true));
        assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(8.3, Profile.PRECISION, true));
    }

    @Test
    void speedMultipliersFollowBandAndProfile() {
        assertEquals(0.85, SteamPressureLogic.speedMultiplier(Band.LOW, Profile.HEAVY, 1.0), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(Band.OPTIMAL, Profile.HEAVY, 3.0), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.HEAVY, 4.5), EPS);
        assertEquals(1.45, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.HEAVY, 8.8), EPS);
        assertEquals(1.25, SteamPressureLogic.speedMultiplier(Band.OVERPRESSURE, Profile.HEAVY, 9.5), EPS);
        assertEquals(1.15, SteamPressureLogic.speedMultiplier(3.5, Profile.PRECISION, false), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.PRECISION, 6.0), EPS);
        assertEquals(0.90, SteamPressureLogic.speedMultiplier(Band.OVERPRESSURE, Profile.PRECISION, 9.0), EPS);
    }

    @Test
    void efficiencyAndPrecisionBonusOnlyInPrecisionSweetSpot() {
        assertEquals(0.85, SteamPressureLogic.steamEfficiencyMultiplier(Band.OPTIMAL, Profile.PRECISION), EPS);
        assertEquals(1.00, SteamPressureLogic.steamEfficiencyMultiplier(Band.HIGH, Profile.PRECISION), EPS);
        assertEquals(1.00, SteamPressureLogic.steamEfficiencyMultiplier(Band.OPTIMAL, Profile.HEAVY), EPS);
        assertTrue(SteamPressureLogic.hasPrecisionBonus(3.5, Profile.PRECISION, false));
        assertTrue(SteamPressureLogic.hasPrecisionBonus(6.0, Profile.PRECISION, true));
        assertFalse(SteamPressureLogic.hasPrecisionBonus(3.5, Profile.HEAVY, false));
        assertFalse(SteamPressureLogic.hasPrecisionBonus(6.0, Profile.PRECISION, false));
    }
}
