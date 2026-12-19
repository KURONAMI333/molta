package com.kuronami.molta.logic;

import com.kuronami.molta.logic.SteamPressureLogic.Band;
import com.kuronami.molta.logic.SteamPressureLogic.Profile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
    void threeBandsAreTheSameForEveryProfileAndSteamKind() {
        for (Profile profile : Profile.values()) {
            for (boolean superheated : new boolean[] {false, true}) {
                assertEquals(Band.LOW, SteamPressureLogic.classify(0.99, profile, superheated));
                assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(1.0, profile, superheated));
                assertEquals(Band.OPTIMAL, SteamPressureLogic.classify(5.9, profile, superheated));
                assertEquals(Band.HIGH, SteamPressureLogic.classify(6.0, profile, superheated));
                assertEquals(Band.HIGH, SteamPressureLogic.classify(8.9, profile, superheated));
                assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(9.0, profile, superheated));
                assertEquals(Band.OVERPRESSURE, SteamPressureLogic.classify(11.0, profile, superheated));
            }
        }
    }

    @Test
    void speedRisesFromOneToCappedBoost() {
        assertEquals(SteamPressureLogic.STARVED_MULTIPLIER,
                SteamPressureLogic.speedMultiplier(0.5, Profile.HEAVY, false), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(1.0, Profile.HEAVY, false), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(3.0, Profile.PRECISION, false), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(5.9, Profile.HEAVY, true), EPS);
        assertEquals(1.00, SteamPressureLogic.speedMultiplier(6.0, Profile.HEAVY, false), EPS);
        assertEquals(1.25, SteamPressureLogic.speedMultiplier(7.5, Profile.HEAVY, false), EPS);
        assertEquals(1.50, SteamPressureLogic.speedMultiplier(9.0, Profile.HEAVY, false), EPS);
        // Above the red line the boost stays capped, the valve is the answer.
        assertEquals(1.50, SteamPressureLogic.speedMultiplier(11.0, Profile.PRECISION, true), EPS);
    }

    @Test
    void boostMultiplierIsLinearBetweenSixAndNine() {
        assertEquals(1.0, SteamPressureLogic.boostMultiplier(0.0), EPS);
        assertEquals(1.0, SteamPressureLogic.boostMultiplier(6.0), EPS);
        assertEquals(1.25, SteamPressureLogic.boostMultiplier(7.5), EPS);
        assertEquals(1.5, SteamPressureLogic.boostMultiplier(9.0), EPS);
        assertEquals(1.5, SteamPressureLogic.boostMultiplier(12.0), EPS);
    }

    @Test
    void efficiencyAndPrecisionBonusAreGone() {
        assertEquals(1.00, SteamPressureLogic.steamEfficiencyMultiplier(Band.OPTIMAL, Profile.PRECISION), EPS);
        assertEquals(1.00, SteamPressureLogic.steamEfficiencyMultiplier(Band.HIGH, Profile.HEAVY), EPS);
        assertFalse(SteamPressureLogic.hasPrecisionBonus(3.5, Profile.PRECISION, false));
        assertFalse(SteamPressureLogic.hasPrecisionBonus(6.0, Profile.HEAVY, true));
    }

    @Test
    void rangeLabelDescribesTheWholeUsefulSpan() {
        assertEquals("1.0-8.9 BAR", SteamPressureLogic.rangeLabel(Profile.PRECISION, false));
        assertEquals("1.0-8.9 BAR", SteamPressureLogic.rangeLabel(Profile.HEAVY, true));
    }

    @Test
    void overdriveByproductBonusAppliesFromBoostBandUpwards() {
        assertEquals(0.0F, SteamPressureLogic.overdriveByproductBonus(0.0), 1e-6F);
        assertEquals(0.0F, SteamPressureLogic.overdriveByproductBonus(1.0), 1e-6F);
        assertEquals(0.0F, SteamPressureLogic.overdriveByproductBonus(5.99), 1e-6F);
        assertEquals(SteamPressureLogic.OVERDRIVE_BYPRODUCT_BONUS,
                SteamPressureLogic.overdriveByproductBonus(6.0), 1e-6F);
        assertEquals(SteamPressureLogic.OVERDRIVE_BYPRODUCT_BONUS,
                SteamPressureLogic.overdriveByproductBonus(8.9), 1e-6F);
        assertEquals(SteamPressureLogic.OVERDRIVE_BYPRODUCT_BONUS,
                SteamPressureLogic.overdriveByproductBonus(11.5), 1e-6F);
    }
}
