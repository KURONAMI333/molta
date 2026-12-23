package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static com.kuronami.molta.logic.CropHarvestLogic.HarvestKind;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropHarvestLogicTest {

    @Test
    void matureCropReplants() {
        assertEquals(HarvestKind.CROP_REPLANT,
                CropHarvestLogic.classify(true, false, false, false, false, false,
                        false, false, false, true, 7, 7));
    }

    @Test
    void immatureCropIsLeftAlone() {
        assertEquals(HarvestKind.NONE,
                CropHarvestLogic.classify(true, false, false, false, false, false,
                        false, false, false, true, 6, 7));
    }

    @Test
    void vanillaSpecialCropsKeepTheirKinds() {
        assertEquals(HarvestKind.NETHER_WART,
                CropHarvestLogic.classify(false, true, false, false, false, false,
                        false, false, false, true, 3, 3));
        assertEquals(HarvestKind.SWEET_BERRY,
                CropHarvestLogic.classify(false, false, true, false, false, false,
                        false, false, false, true, 3, 3));
        assertEquals(HarvestKind.COCOA,
                CropHarvestLogic.classify(false, false, false, true, false, false,
                        false, false, false, true, 2, 2));
    }

    @Test
    void stalksHarvestOnlyAboveAnotherSegment() {
        assertEquals(HarvestKind.TOP_STALK,
                CropHarvestLogic.classify(false, false, false, false, true, true,
                        false, false, false, true, 0, 15));
        assertEquals(HarvestKind.NONE,
                CropHarvestLogic.classify(false, false, false, false, true, false,
                        false, false, false, true, 15, 15));
    }

    @Test
    void genericAgeCropNeedsMaxAgeOfAtLeastTwo() {
        assertEquals(HarvestKind.GENERIC_AGE_REPLANT,
                CropHarvestLogic.classify(false, false, false, false, false, false,
                        false, false, false, true, 4, 4));
        assertEquals(HarvestKind.NONE,
                CropHarvestLogic.classify(false, false, false, false, false, false,
                        false, false, false, true, 3, 4));
        assertEquals(HarvestKind.NONE,
                CropHarvestLogic.classify(false, false, false, false, false, false,
                        false, false, false, true, 1, 1));
    }

    @Test
    void blockEntitiesFluidsAndExcludedBlocksAreNeverHarvested() {
        assertEquals(HarvestKind.NONE,
                CropHarvestLogic.classify(true, false, false, false, false, false,
                        true, false, false, true, 7, 7));
        assertEquals(HarvestKind.NONE,
                CropHarvestLogic.classify(true, false, false, false, false, false,
                        false, true, false, true, 7, 7));
        assertEquals(HarvestKind.NONE,
                CropHarvestLogic.classify(true, false, false, false, false, false,
                        false, false, true, true, 7, 7));
    }

    @Test
    void replantAndSeedConsumptionFlags() {
        assertTrue(CropHarvestLogic.replants(HarvestKind.CROP_REPLANT));
        assertTrue(CropHarvestLogic.replants(HarvestKind.NETHER_WART));
        assertTrue(CropHarvestLogic.replants(HarvestKind.SWEET_BERRY));
        assertTrue(CropHarvestLogic.replants(HarvestKind.COCOA));
        assertFalse(CropHarvestLogic.replants(HarvestKind.TOP_STALK));
        assertTrue(CropHarvestLogic.consumesSeed(HarvestKind.CROP_REPLANT));
        assertTrue(CropHarvestLogic.consumesSeed(HarvestKind.NETHER_WART));
        assertTrue(CropHarvestLogic.consumesSeed(HarvestKind.COCOA));
        assertTrue(CropHarvestLogic.consumesSeed(HarvestKind.GENERIC_AGE_REPLANT));
        assertFalse(CropHarvestLogic.consumesSeed(HarvestKind.TOP_STALK));
    }
}
