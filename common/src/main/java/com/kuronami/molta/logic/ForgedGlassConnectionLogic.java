package com.kuronami.molta.logic;

/**
 * Pure connection logic for forged glass. No Minecraft imports: positions are
 * plain block coordinates and connectedness is answered by a {@link GlassQuery}.
 *
 * <p>Faces are indexed by the vanilla {@code Direction} ordinal:
 * {@code 0=DOWN, 1=UP, 2=NORTH, 3=SOUTH, 4=WEST, 5=EAST}. Each face carries a
 * 4-bit edge mask where a set bit means "draw the iron frame on that edge"
 * (the tangential neighbour is not glass):
 * {@code bit0=TOP, bit1=BOTTOM, bit2=LEFT, bit3=RIGHT}.</p>
 *
 * <p>The face-local axes keep {@code u x v = normal}, so a quad emitted as
 * {@code origin -> origin+u -> origin+u+v -> origin+v} is counter-clockwise
 * seen from outside the block. TOP is the {@code +v} edge, BOTTOM the
 * {@code -v} edge, RIGHT the {@code +u} edge and LEFT the {@code -u} edge.</p>
 */
public final class ForgedGlassConnectionLogic {
    public static final int FACE_DOWN = 0;
    public static final int FACE_UP = 1;
    public static final int FACE_NORTH = 2;
    public static final int FACE_SOUTH = 3;
    public static final int FACE_WEST = 4;
    public static final int FACE_EAST = 5;
    public static final int FACE_COUNT = 6;

    public static final int EDGE_TOP = 1;
    public static final int EDGE_BOTTOM = 1 << 1;
    public static final int EDGE_LEFT = 1 << 2;
    public static final int EDGE_RIGHT = 1 << 3;
    public static final int ALL_EDGES = EDGE_TOP | EDGE_BOTTOM | EDGE_LEFT | EDGE_RIGHT;

    /** Face-local right (u) axes, indexed by face. */
    private static final int[][] U_AXIS = {
            {1, 0, 0},  // DOWN
            {1, 0, 0},  // UP
            {-1, 0, 0}, // NORTH
            {1, 0, 0},  // SOUTH
            {0, 0, 1},  // WEST
            {0, 0, -1}, // EAST
    };

    /** Face-local up (v) axes, indexed by face. */
    private static final int[][] V_AXIS = {
            {0, 0, 1},  // DOWN
            {0, 0, -1}, // UP
            {0, 1, 0},  // NORTH
            {0, 1, 0},  // SOUTH
            {0, 1, 0},  // WEST
            {0, 1, 0},  // EAST
    };

    @FunctionalInterface
    public interface GlassQuery {
        boolean isGlass(int x, int y, int z);
    }

    private ForgedGlassConnectionLogic() {
    }

    public static int[] uAxis(int face) {
        return U_AXIS[face].clone();
    }

    public static int[] vAxis(int face) {
        return V_AXIS[face].clone();
    }

    /**
     * Edge mask for one face: an edge is drawn when its tangential neighbour
     * is not glass.
     */
    public static int edgeMask(boolean topGlass, boolean bottomGlass, boolean leftGlass,
            boolean rightGlass) {
        int mask = 0;
        if (!topGlass) {
            mask |= EDGE_TOP;
        }
        if (!bottomGlass) {
            mask |= EDGE_BOTTOM;
        }
        if (!leftGlass) {
            mask |= EDGE_LEFT;
        }
        if (!rightGlass) {
            mask |= EDGE_RIGHT;
        }
        return mask;
    }

    /** Edge masks for all six faces of the block at {@code (x, y, z)}. */
    public static int[] faceMasks(GlassQuery glass, int x, int y, int z) {
        int[] masks = new int[FACE_COUNT];
        for (int face = 0; face < FACE_COUNT; face++) {
            int[] u = U_AXIS[face];
            int[] v = V_AXIS[face];
            masks[face] = edgeMask(
                    glass.isGlass(x + v[0], y + v[1], z + v[2]),
                    glass.isGlass(x - v[0], y - v[1], z - v[2]),
                    glass.isGlass(x - u[0], y - u[1], z - u[2]),
                    glass.isGlass(x + u[0], y + u[1], z + u[2]));
        }
        return masks;
    }
}
