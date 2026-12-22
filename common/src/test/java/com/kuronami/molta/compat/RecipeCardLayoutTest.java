package com.kuronami.molta.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeCardLayoutTest {

    /** Conservative upper bounds for the vanilla font: "10.5s" and "1600 K". */
    private static final int MAX_SECONDS_WIDTH = 32;
    private static final int MAX_TEMP_WIDTH = 36;
    /** Conservative upper bound for "40 mB/t". */
    private static final int MAX_STEAM_WIDTH = 42;

    @Test
    void rightAlignedTextAlwaysStaysInsideTheCard() {
        int widestThatFits = RecipeCardLayout.WIDTH - RecipeCardLayout.RIGHT_MARGIN
                - RecipeCardLayout.EDGE_MARGIN;
        for (int width = 0; width <= widestThatFits; width++) {
            int x = RecipeCardLayout.rightAlignedX(width);
            assertEquals(RecipeCardLayout.WIDTH - RecipeCardLayout.RIGHT_MARGIN, x + width);
            assertTrue(RecipeCardLayout.fits(x, width), "width " + width + " at x " + x);
        }
    }

    @Test
    void footerZonesFitAndDoNotOverlap() {
        assertTrue(RecipeCardLayout.fits(RecipeCardLayout.STEAM_TEXT_X, MAX_STEAM_WIDTH));
        assertTrue(RecipeCardLayout.fits(RecipeCardLayout.SECONDS_X, MAX_SECONDS_WIDTH));
        assertTrue(RecipeCardLayout.fits(RecipeCardLayout.rightAlignedX(MAX_TEMP_WIDTH), MAX_TEMP_WIDTH));
        assertTrue(RecipeCardLayout.SECONDS_X + MAX_SECONDS_WIDTH
                <= RecipeCardLayout.rightAlignedX(MAX_TEMP_WIDTH));
    }

    @Test
    void negativeWidthIsTreatedAsEmptyText() {
        assertEquals(RecipeCardLayout.WIDTH - RecipeCardLayout.RIGHT_MARGIN,
                RecipeCardLayout.rightAlignedX(-5));
    }
}
