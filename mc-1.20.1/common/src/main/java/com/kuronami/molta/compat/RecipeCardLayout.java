package com.kuronami.molta.compat;

/**
 * Pure pixel layout shared by the JEI and EMI Molta recipe cards (152x68).
 * The footer keeps three zones left to right: steam draw, clock and seconds,
 * and the right-aligned value (temperature on core forging). The right value
 * is placed from its measured text width, so it can never pass the card edge.
 */
public final class RecipeCardLayout {
    public static final int WIDTH = 152;
    public static final int HEIGHT = 68;
    /** Right margin of right-aligned text: its right edge sits at WIDTH - RIGHT_MARGIN. */
    public static final int RIGHT_MARGIN = 6;
    /** Nothing may be drawn closer than this to the left or right edge. */
    public static final int EDGE_MARGIN = 4;
    public static final int STEAM_ICON_X = 6;
    public static final int STEAM_TEXT_X = 18;
    public static final int CLOCK_X = 64;
    public static final int SECONDS_X = 76;
    /** Y of the 10x10 footer badges. */
    public static final int FOOTER_ICON_Y = 54;
    /** Y of the footer text baseline row. */
    public static final int FOOTER_TEXT_Y = 55;
    /** Y of the optional recipe pressure-window row, right-aligned just above the footer. */
    public static final int PRESSURE_TEXT_Y = 45;

    private RecipeCardLayout() {
    }

    /** Left x of right-aligned text {@code textWidth} px wide. */
    public static int rightAlignedX(int textWidth) {
        return WIDTH - RIGHT_MARGIN - Math.max(0, textWidth);
    }

    /** True when text {@code textWidth} px wide at {@code x} stays inside the edge margins. */
    public static boolean fits(int x, int textWidth) {
        return x >= EDGE_MARGIN && x + textWidth <= WIDTH - EDGE_MARGIN;
    }
}
