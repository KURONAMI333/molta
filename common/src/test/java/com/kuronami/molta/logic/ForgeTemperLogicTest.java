package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForgeTemperLogicTest {
    private static final double EPS = 1e-9;

    @Test
    void temperCandidateRequiresEligibleGearAndUntempered() {
        assertTrue(ForgeTemperLogic.isTemperableGear(true, false, false));
        assertTrue(ForgeTemperLogic.isTemperableGear(false, true, false));
        assertTrue(ForgeTemperLogic.isTemperableGear(false, false, true));
        assertFalse(ForgeTemperLogic.isTemperableGear(false, false, false));

        assertTrue(ForgeTemperLogic.isTemperCandidate(true, false));
        assertFalse(ForgeTemperLogic.isTemperCandidate(false, false));
        assertFalse(ForgeTemperLogic.isTemperCandidate(true, true));
        assertFalse(ForgeTemperLogic.isTemperCandidate(false, true));
    }

    @Test
    void temperedDurabilityHealRestoresQuarterAtLeastOne() {
        assertEquals(0, ForgeTemperLogic.temperedDurabilityHeal(0));
        assertEquals(0, ForgeTemperLogic.temperedDurabilityHeal(-5));
        assertEquals(1, ForgeTemperLogic.temperedDurabilityHeal(1));
        assertEquals(1, ForgeTemperLogic.temperedDurabilityHeal(4));
        assertEquals(25, ForgeTemperLogic.temperedDurabilityHeal(100));
        assertEquals(63, ForgeTemperLogic.temperedDurabilityHeal(250));
    }

    @Test
    void combatAndMiningBonusesOnlyApplyWhenQualifiedAndTempered() {
        assertEquals(1.5D, ForgeTemperLogic.weaponDamageBonus(true, true), EPS);
        assertEquals(0.0D, ForgeTemperLogic.weaponDamageBonus(true, false), EPS);
        assertEquals(0.0D, ForgeTemperLogic.weaponDamageBonus(false, true), EPS);

        assertEquals(1.0D, ForgeTemperLogic.armorToughnessBonus(true, true), EPS);
        assertEquals(0.0D, ForgeTemperLogic.armorToughnessBonus(true, false), EPS);
        assertEquals(0.0D, ForgeTemperLogic.armorToughnessBonus(false, true), EPS);

        assertEquals(8.0F * 1.15F, ForgeTemperLogic.miningSpeed(true, true, 8.0F), 1e-6F);
        assertEquals(8.0F, ForgeTemperLogic.miningSpeed(true, false, 8.0F), 1e-6F);
        assertEquals(8.0F, ForgeTemperLogic.miningSpeed(false, true, 8.0F), 1e-6F);
        assertEquals(0.0F, ForgeTemperLogic.miningSpeed(true, true, 0.0F), 1e-6F);
        assertEquals(-1.0F, ForgeTemperLogic.miningSpeed(true, true, -1.0F), 1e-6F);
    }

    @Test
    void acceptsCoolantOrCatalystOilWithEnoughVolume() {
        assertTrue(ForgeTemperLogic.acceptsQuenchFluid(true, false, 250));
        assertTrue(ForgeTemperLogic.acceptsQuenchFluid(false, true, 500));
        assertFalse(ForgeTemperLogic.acceptsQuenchFluid(true, false, 249));
        assertFalse(ForgeTemperLogic.acceptsQuenchFluid(false, false, 1000));
    }
}
