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
    void computeBarAddsBellowsUpToTwo() {
        assertEquals(6.85, SteamPressureLogic.computeBar(4000, 4000, false, 1, 0.0), EPS);
        assertEquals(7.7, SteamPressureLogic.computeBar(4000, 4000, false, 2, 0.0), EPS);
        // A third bellows adds nothing: the cap is 2 everywhere.
        assertEquals(7.7, SteamPressureLogic.computeBar(4000, 4000, false, 3, 0.0), EPS);
        assertEquals(7.7, SteamPressureLogic.computeBar(4000, 4000, false, 9, 0.0), EPS);
        // Superheated full tank plus two bellows: 10.0 + 2 * 0.85 = 11.7.
        assertEquals(11.7, SteamPressureLogic.computeBar(4000, 4000, true, 3, 0.0), EPS);
        assertEquals(11.7, SteamPressureLogic.computeBar(4000, 4000, true, 2, 0.0), EPS);
    }

    @Test
    void computeBarHonoursRegulatorCapAndOpenCap() {
        assertEquals(3.5, SteamPressureLogic.computeBar(4000, 4000, false, 0, 3.5), EPS);
        assertEquals(2.0, SteamPressureLogic.computeBar(4000, 4000, true, 0, 2.0), EPS);
        assertEquals(6.0, SteamPressureLogic.computeBar(4000, 4000, false, 0, 0.0), EPS);
    }

    @Test
    void classifyHeavyBands() {
        // Ordinary steam: optimal 2.0-5.0, HIGH ends at 8.5.
        assertEquals(Band.LOW, SteamPressureLogic.classify(1.5, Profile.HEAVY, false));
        assertEquals(Band.LOW, SteamPressureLogic.classify(1.9, Profile.HEAVY, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(2.0, Profile.HEAVY, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(5.0, Profile.HEAVY, false));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(5.1, Profile.HEAVY, false));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(8.5, Profile.HEAVY, false));
        assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(8.6, Profile.HEAVY, false));
        // Superheated steam: HIGH ends at 10.5.
        assertEquals(Band.HIGH, SteamPressureLogic.classify(8.6, Profile.HEAVY, true));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(10.5, Profile.HEAVY, true));
        assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(10.6, Profile.HEAVY, true));
    }

    @Test
    void classifyPrecisionBandsOrdinaryAndSuperheated() {
        // Ordinary: optimal 2.8-4.5, HIGH ends at 8.5.
        assertEquals(Band.LOW, SteamPressureLogic.classify(2.7, Profile.PRECISION, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(2.8, Profile.PRECISION, false));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(4.5, Profile.PRECISION, false));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(4.6, Profile.PRECISION, false));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(8.5, Profile.PRECISION, false));
        assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(8.6, Profile.PRECISION, false));
        // Superheated: optimal 5.5-7.5, HIGH ends at 10.5.
        assertEquals(Band.LOW, SteamPressureLogic.classify(5.4, Profile.PRECISION, true));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(5.5, Profile.PRECISION, true));
        assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(7.5, Profile.PRECISION, true));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(7.6, Profile.PRECISION, true));
        assertEquals(Band.HIGH, SteamPressureLogic.classify(10.5, Profile.PRECISION, true));
        assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(10.6, Profile.PRECISION, true));
    }

    @Test
    void speedMultipliersFollowBandAndProfile() {
        assertEquals(0.80, SteamPressureLogic.speedMultiplier(Band.LOW, Profile.HEAVY, 1.0), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(Band.OPTIMAL, Profile.HEAVY, 3.0), EPS);
        // HEAVY HIGH interpolates from 1.00 at the optimal edge to 1.60 at the overpressure line.
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.HEAVY, 5.0, false), EPS);
        assertEquals(1.30, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.HEAVY, 6.75, false), EPS);
        assertEquals(1.60, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.HEAVY, 8.5, false), EPS);
        assertEquals(1.60, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.HEAVY, 10.5, true), EPS);
        assertEquals(1.35, SteamPressureLogic.speedMultiplier(Band.OVERPRESSURE, Profile.HEAVY, 9.5, false), EPS);
        assertEquals(0.80, SteamPressureLogic.speedMultiplier(Band.LOW, Profile.PRECISION, 1.0, false), EPS);
        assertEquals(1.20, SteamPressureLogic.speedMultiplier(3.5, Profile.PRECISION, false), EPS);
        assertEquals(1.20, SteamPressureLogic.speedMultiplier(6.0, Profile.PRECISION, true), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(Band.HIGH, Profile.PRECISION, 6.0, false), EPS);
        assertEquals(0.90, SteamPressureLogic.speedMultiplier(Band.OVERPRESSURE, Profile.PRECISION, 9.0, false), EPS);
    }

    @Test
    void efficiencyAndPrecisionBonusOnlyInPrecisionSweetSpot() {
        assertEquals(0.80, SteamPressureLogic.steamEfficiencyMultiplier(Band.OPTIMAL, Profile.PRECISION), EPS);
        assertEquals(1.00, SteamPressureLogic.steamEfficiencyMultiplier(Band.HIGH, Profile.PRECISION), EPS);
        assertEquals(1.00, SteamPressureLogic.steamEfficiencyMultiplier(Band.OPTIMAL, Profile.HEAVY), EPS);
        assertTrue(SteamPressureLogic.hasPrecisionBonus(3.5, Profile.PRECISION, false));
        assertTrue(SteamPressureLogic.hasPrecisionBonus(6.0, Profile.PRECISION, true));
        assertFalse(SteamPressureLogic.hasPrecisionBonus(3.5, Profile.HEAVY, false));
        assertFalse(SteamPressureLogic.hasPrecisionBonus(6.0, Profile.PRECISION, false));
        // A full superheated tank (10.0 BAR) sits in HIGH for precision machines, no bonus.
        assertFalse(SteamPressureLogic.hasPrecisionBonus(10.0, Profile.PRECISION, true));
        assertEquals(1.00, SteamPressureLogic.steamEfficiencyMultiplier(10.0, Profile.PRECISION, true), EPS);
    }

    @Test
    void rangeLabelsMatchBandRanges() {
        assertEquals("2.8-4.5 BAR", SteamPressureLogic.rangeLabel(Profile.PRECISION, false));
        assertEquals("5.5-7.5 BAR", SteamPressureLogic.rangeLabel(Profile.PRECISION, true));
        assertEquals("5.0-8.5 BAR", SteamPressureLogic.rangeLabel(Profile.HEAVY, false));
        assertEquals("5.0-10.5 BAR", SteamPressureLogic.rangeLabel(Profile.HEAVY, true));
    }
}
