package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ForgedGlassConnectionLogicTest {

    private static final int[][] NORMALS = {
            {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0},
    };

    /** 3x3 glass wall in the x/y plane at z=0 (true = glass). */
    private static ForgedGlassConnectionLogic.GlassQuery wall() {
        return (x, y, z) -> z == 0 && x >= 0 && x <= 2 && y >= 0 && y <= 2;
    }

    private static ForgedGlassConnectionLogic.GlassQuery single() {
        return (x, y, z) -> x == 0 && y == 0 && z == 0;
    }

    @Test
    void faceAxesAreRightHanded() {
        for (int face = 0; face < ForgedGlassConnectionLogic.FACE_COUNT; face++) {
            int[] u = ForgedGlassConnectionLogic.uAxis(face);
            int[] v = ForgedGlassConnectionLogic.vAxis(face);
            int[] cross = {
                    u[1] * v[2] - u[2] * v[1],
                    u[2] * v[0] - u[0] * v[2],
                    u[0] * v[1] - u[1] * v[0],
            };
            assertArrayEquals(NORMALS[face], cross, "u x v must equal the face normal for face " + face);
        }
    }

    @Test
    void singleBlockDrawsEveryEdgeOnEveryFace() {
        int[] masks = ForgedGlassConnectionLogic.faceMasks(single(), 0, 0, 0);
        assertEquals(ForgedGlassConnectionLogic.FACE_COUNT, masks.length);
        for (int face = 0; face < ForgedGlassConnectionLogic.FACE_COUNT; face++) {
            assertEquals(ForgedGlassConnectionLogic.ALL_EDGES, masks[face],
                    "single block face " + face + " must draw all four edges");
        }
    }

    @Test
    void wallCenterHasNoInnerFrameFrontOrBack() {
        int[] masks = ForgedGlassConnectionLogic.faceMasks(wall(), 1, 1, 0);
        assertEquals(0, masks[ForgedGlassConnectionLogic.FACE_NORTH]);
        assertEquals(0, masks[ForgedGlassConnectionLogic.FACE_SOUTH]);
        // The up face still has no glass above/below the wall plane.
        assertEquals(ForgedGlassConnectionLogic.EDGE_TOP | ForgedGlassConnectionLogic.EDGE_BOTTOM,
                masks[ForgedGlassConnectionLogic.FACE_UP]);
    }

    @Test
    void wallEdgeBlockKeepsOnlyTheOutsideEdge() {
        int[] masks = ForgedGlassConnectionLogic.faceMasks(wall(), 0, 1, 0);
        // NORTH face: u=-X, so the outside (x-1) edge is the RIGHT edge.
        assertEquals(ForgedGlassConnectionLogic.EDGE_RIGHT,
                masks[ForgedGlassConnectionLogic.FACE_NORTH]);
        // SOUTH face: u=+X, so the outside edge is the LEFT edge.
        assertEquals(ForgedGlassConnectionLogic.EDGE_LEFT,
                masks[ForgedGlassConnectionLogic.FACE_SOUTH]);
    }

    @Test
    void wallCornerBlockDrawsTwoOuterEdges() {
        int[] masks = ForgedGlassConnectionLogic.faceMasks(wall(), 0, 0, 0);
        assertEquals(ForgedGlassConnectionLogic.EDGE_BOTTOM | ForgedGlassConnectionLogic.EDGE_RIGHT,
                masks[ForgedGlassConnectionLogic.FACE_NORTH]);
    }

    @Test
    void edgeMaskFlipsWithNeighbourPresence() {
        assertEquals(ForgedGlassConnectionLogic.ALL_EDGES,
                ForgedGlassConnectionLogic.edgeMask(false, false, false, false));
        assertEquals(0, ForgedGlassConnectionLogic.edgeMask(true, true, true, true));
        assertEquals(ForgedGlassConnectionLogic.EDGE_TOP | ForgedGlassConnectionLogic.EDGE_LEFT,
                ForgedGlassConnectionLogic.edgeMask(false, true, false, true));
    }
}
