package com.kuronami.molta.machine;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.GeoVoxelShapeLoader.BoxPx;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that every GeckoLib machine model and the two plain block
 * models produce sensible per-cell boxes through
 * {@link GeoVoxelShapeLoader}. Only the pure box math is exercised here,
 * so no Minecraft bootstrap is needed.
 */
class GeoVoxelShapeLoaderTest {

    private static final List<String> MACHINE_IDS = List.of(
            "alloy_mixer",
            "anchor_core",
            "casting_stamper",
            "cooling_jacket",
            "copper_bellows",
            "copper_pipe_nozzle",
            "crucible_melter",
            "distillation_alembic",
            "fluid_bottler",
            "great_forge_press",
            "magma_boiler",
            "ore_washer",
            "pressure_drum",
            "quenching_bath",
            "safety_relief_valve",
            "side_port",
            "steam_boiler",
            "steam_breaker",
            "steam_charging_stand",
            "steam_crafter",
            "steam_crusher",
            "steam_drone_port",
            "steam_furnace",
            "steam_harvester_dock",
            "steam_placer",
            "steam_pump",
            "steam_roller",
            "steam_saw",
            "steam_scavenger_dock",
            "steam_whistle",
            "subterranean_bore",
            "subterranean_relay",
            "waste_heat_boiler");

    private static final double EPS = 1e-9;

    private static void assertInCell(List<BoxPx> boxes, String what) {
        for (BoxPx box : boxes) {
            assertTrue(box.x0() >= -EPS && box.y0() >= -EPS && box.z0() >= -EPS,
                    what + ": negative coordinate in " + box);
            assertTrue(box.x1() <= 16.0 + EPS && box.y1() <= 16.0 + EPS && box.z1() <= 16.0 + EPS,
                    what + ": coordinate past 16 in " + box);
            assertTrue(box.x1() > box.x0() && box.y1() > box.y0() && box.z1() > box.z0(),
                    what + ": degenerate box " + box);
        }
    }

    private static boolean isFullBlock(BoxPx box) {
        return Math.abs(box.x0()) < EPS && Math.abs(box.y0()) < EPS && Math.abs(box.z0()) < EPS
                && Math.abs(box.x1() - 16.0) < EPS && Math.abs(box.y1() - 16.0) < EPS
                && Math.abs(box.z1() - 16.0) < EPS;
    }

    private static double volume(List<BoxPx> boxes) {
        double sum = 0.0;
        for (BoxPx box : boxes) {
            sum += (box.x1() - box.x0()) * (box.y1() - box.y0()) * (box.z1() - box.z0());
        }
        return sum;
    }

    private static boolean containsPoint(BoxPx box, double x, double y, double z) {
        double tol = 1e-4;
        return x >= box.x0() - tol && x <= box.x1() + tol
                && y >= box.y0() - tol && y <= box.y1() + tol
                && z >= box.z0() - tol && z <= box.z1() + tol;
    }

    @Test
    void everyMachineModelLoadsAndControllerCellIsNotFullBlock() {
        assertEquals(33, MACHINE_IDS.size());
        for (String machineId : MACHINE_IDS) {
            List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth(machineId);
            assertFalse(north.isEmpty(), machineId + ": geo model did not load");
            List<BoxPx> controller = GeoVoxelShapeLoader.clipToCell(north, 0, 0, 0);
            assertFalse(controller.isEmpty(), machineId + ": controller cell has no boxes");
            assertInCell(controller, machineId + " controller");
            boolean singleFullBlock = controller.size() == 1 && isFullBlock(controller.get(0));
            assertFalse(singleFullBlock, machineId + ": controller cell is a single full block");
        }
    }

    @Test
    void steamBoilerUpperCellClips() {
        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("steam_boiler");
        List<BoxPx> upper = GeoVoxelShapeLoader.clipToCell(north, 0, 1, 0);
        assertFalse(upper.isEmpty(), "steam_boiler upper cell has no boxes");
        assertInCell(upper, "steam_boiler upper");
    }

    @Test
    void greatForgePressCellsClip() {
        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("great_forge_press");
        int[][] cells = {
                {-1, 0, 0}, {0, 0, 0}, {1, 0, 0},
                {-1, 1, 0}, {0, 1, 0}, {1, 1, 0},
                {0, 0, -1}, {0, 0, 1}, {1, 1, 1}, {-1, 0, -1}};
        for (int[] cell : cells) {
            List<BoxPx> boxes = GeoVoxelShapeLoader.clipToCell(north, cell[0], cell[1], cell[2]);
            assertFalse(boxes.isEmpty(),
                    "great_forge_press cell (" + cell[0] + "," + cell[1] + "," + cell[2] + ") has no boxes");
            assertInCell(boxes, "great_forge_press (" + cell[0] + "," + cell[1] + "," + cell[2] + ")");
        }
    }


    @Test
    void pressureDrumAllTwelveCellsClip() {
        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("pressure_drum");
        for (int right = -1; right <= 1; right++) {
            for (int up = 0; up <= 1; up++) {
                for (int back = 0; back <= 1; back++) {
                    List<BoxPx> cell = GeoVoxelShapeLoader.clipToCell(north, right, up, back);
                    assertFalse(cell.isEmpty(),
                            "pressure_drum cell (" + right + "," + up + "," + back + ") has no boxes");
                    assertInCell(cell, "pressure_drum (" + right + "," + up + "," + back + ")");
                }
            }
        }
    }

    @Test
    void heavyBlastDoorClosedIsThinAndOpenCentreIsEmpty() {
        Map<String, double[]> openOffsets = Map.of(
                "door_left", new double[]{-18.0, 0.0, 0.0},
                "door_right", new double[]{18.0, 0.0, 0.0});
        List<BoxPx> closed = GeoVoxelShapeLoader.loadGeoBoxesNorth("heavy_blast_door");
        assertFalse(closed.isEmpty(), "heavy_blast_door: geo model did not load");
        List<BoxPx> closedCentre = GeoVoxelShapeLoader.clipToCell(closed, 0, 1, 0);
        assertFalse(closedCentre.isEmpty(), "closed door centre cell (0,1,0) has no boxes");
        assertInCell(closedCentre, "closed door centre");
        for (BoxPx box : closedCentre) {
            assertTrue(box.z1() - box.z0() <= 8.0 + EPS,
                    "closed door leaf is not thin in z: " + box);
        }

        List<BoxPx> open = GeoVoxelShapeLoader.loadGeoBoxesNorth("heavy_blast_door", openOffsets);
        assertFalse(open.isEmpty(), "heavy_blast_door open pose did not load");
        assertTrue(GeoVoxelShapeLoader.clipToCell(open, 0, 1, 0).isEmpty(),
                "open door centre cell (0,1,0) must be empty");
        List<BoxPx> threshold = GeoVoxelShapeLoader.clipToCell(open, 0, 0, 0);
        assertFalse(threshold.isEmpty(), "open door controller cell has no threshold box");
        assertInCell(threshold, "open door controller");
        for (BoxPx box : threshold) {
            assertTrue(box.y1() <= 2.0 + EPS, "open threshold is thicker than 2px: " + box);
        }
        assertFalse(GeoVoxelShapeLoader.clipToCell(open, 0, 2, 0).isEmpty(),
                "open door lintel cell (0,2,0) has no boxes");
        assertFalse(GeoVoxelShapeLoader.clipToCell(open, -1, 1, 0).isEmpty(),
                "open door left column (-1,1,0) has no boxes");
        assertFalse(GeoVoxelShapeLoader.clipToCell(open, 1, 1, 0).isEmpty(),
                "open door right column (1,1,0) has no boxes");
        assertFalse(GeoVoxelShapeLoader.clipToCell(open, -1, 0, 0).isEmpty(),
                "open door left bottom (-1,0,0) has no boxes");
        assertFalse(GeoVoxelShapeLoader.clipToCell(open, 1, 0, 0).isEmpty(),
                "open door right bottom (1,0,0) has no boxes");
    }

    @Test
    void clipToCellSplitsBoxesAcrossCells() {
        List<BoxPx> boxes = List.of(new BoxPx(8, 8, 8, 24, 24, 24));
        List<BoxPx> centre = GeoVoxelShapeLoader.clipToCell(boxes, 0, 0, 0);
        assertEquals(1, centre.size());
        assertEquals(new BoxPx(8, 8, 8, 16, 16, 16), centre.get(0));
        List<BoxPx> corner = GeoVoxelShapeLoader.clipToCell(boxes, 1, 1, 1);
        assertEquals(1, corner.size());
        assertEquals(new BoxPx(0, 0, 0, 8, 8, 8), corner.get(0));
        assertTrue(GeoVoxelShapeLoader.clipToCell(boxes, -1, 0, 0).isEmpty());
    }

    @Test
    void blockModelsLoadWithExpectedElementCounts() {
        assertEquals(3, GeoVoxelShapeLoader.loadBlockModelBoxes("pressure_gauge").size());
        assertEquals(14, GeoVoxelShapeLoader.loadBlockModelBoxes("copper_valve_open").size());
        assertEquals(14, GeoVoxelShapeLoader.loadBlockModelBoxes("copper_valve_closed").size());
        for (int level = 0; level <= 4; level++) {
            assertEquals(3, GeoVoxelShapeLoader.loadBlockModelBoxes("pressure_gauge_" + level).size());
        }
    }

    @Test
    void blockModelRotationsStayInCellAndPreserveVolume() {
        for (String modelName : List.of("pressure_gauge", "pressure_gauge_0", "pressure_gauge_4", "copper_valve_open", "copper_valve_closed")) {
            List<BoxPx> boxes = GeoVoxelShapeLoader.loadBlockModelBoxes(modelName);
            assertFalse(boxes.isEmpty(), modelName + ": model did not load");
            double expectedVolume = volume(boxes);
            for (int yRot : new int[]{0, 90, 180, 270, 360, -90}) {
                List<BoxPx> rotated = boxes.stream()
                        .map(box -> GeoVoxelShapeLoader.rotateCW(box, yRot))
                        .toList();
                assertInCell(rotated, modelName + " rotated " + yRot);
                assertEquals(expectedVolume, volume(rotated), 1e-6,
                        modelName + " rotated " + yRot + ": volume changed");
            }
        }
    }

    @Test
    void steamDronePortPadStaysAtExpectedNorthCoordinates() {
        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("steam_drone_port");
        assertFalse(north.isEmpty(), "steam_drone_port: geo model did not load");
        List<BoxPx> controller = GeoVoxelShapeLoader.clipToCell(north, 0, 0, 0);
        assertTrue(controller.stream().anyMatch(box ->
                        Math.abs(box.x0() - 14.0) < EPS && Math.abs(box.x1() - 16.0) < EPS
                                && Math.abs(box.y0() - 10.0) < EPS && Math.abs(box.y1() - 11.0) < EPS
                                && Math.abs(box.z0() - 14.0) < EPS && Math.abs(box.z1() - 16.0) < EPS),
                "steam_drone_port landing pad missing or shifted in controller cell: " + controller);
        List<BoxPx> corner = GeoVoxelShapeLoader.clipToCell(north, 1, 0, 1);
        assertTrue(corner.stream().anyMatch(box ->
                        Math.abs(box.x0() - 0.0) < EPS && Math.abs(box.x1() - 2.0) < EPS
                                && Math.abs(box.y0() - 10.0) < EPS && Math.abs(box.y1() - 11.0) < EPS
                                && Math.abs(box.z0() - 0.0) < EPS && Math.abs(box.z1() - 2.0) < EPS),
                "steam_drone_port landing pad missing or shifted in corner cell: " + corner);
    }

    @Test
    void steamCrafterAndDronePortOccupyAllFourFootprintCells() {
        for (String machineId : List.of("steam_crafter", "steam_drone_port")) {
            List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth(machineId);
            assertFalse(north.isEmpty(), machineId + ": geo model did not load");
            for (int right = 0; right <= 1; right++) {
                for (int back = 0; back <= 1; back++) {
                    List<BoxPx> cell = GeoVoxelShapeLoader.clipToCell(north, right, 0, back);
                    assertFalse(cell.isEmpty(),
                            machineId + " cell (" + right + ",0," + back + ") has no boxes");
                    assertInCell(cell, machineId + " (" + right + ",0," + back + ")");
                }
            }
            assertTrue(GeoVoxelShapeLoader.clipToCell(north, 0, 1, 0).isEmpty(),
                    machineId + " must not occupy the cell above the controller");
        }
        List<BoxPx> crafter = GeoVoxelShapeLoader.loadGeoBoxesNorth("steam_crafter");
        List<BoxPx> deck = GeoVoxelShapeLoader.clipToCell(crafter, 0, 0, 0);
        assertTrue(deck.stream().anyMatch(box ->
                        Math.abs(box.x0() - 2.0) < EPS && Math.abs(box.x1() - 16.0) < EPS
                                && Math.abs(box.y0() - 10.0) < EPS && Math.abs(box.y1() - 11.0) < EPS
                                && Math.abs(box.z0() - 2.0) < EPS && Math.abs(box.z1() - 16.0) < EPS),
                "steam_crafter table deck missing or unshifted in controller cell: " + deck);
    }

    @Test
    void onlyKnownTwoWideMachinesAreRightShifted() {
        assertTrue(GeoVoxelShapeLoader.TWO_WIDE_RIGHT_SHIFTED.contains("ore_washer"));
        assertTrue(GeoVoxelShapeLoader.TWO_WIDE_RIGHT_SHIFTED.contains("steam_crafter"));
        assertTrue(GeoVoxelShapeLoader.TWO_WIDE_RIGHT_SHIFTED.contains("steam_drone_port"));
        assertFalse(GeoVoxelShapeLoader.TWO_WIDE_RIGHT_SHIFTED.contains("crucible_melter"));

        List<BoxPx> crucible = GeoVoxelShapeLoader.clipToCell(
                GeoVoxelShapeLoader.loadGeoBoxesNorth("crucible_melter"), 0, 0, 0);
        assertTrue(crucible.stream().anyMatch(box ->
                        Math.abs(box.x0() - 0.0) < EPS && Math.abs(box.x1() - 16.0) < EPS
                                && Math.abs(box.y0() - 0.0) < EPS && Math.abs(box.y1() - 2.0) < EPS
                                && Math.abs(box.z0() - 0.0) < EPS && Math.abs(box.z1() - 16.0) < EPS),
                "crucible_melter hearth slab was right-shifted: " + crucible);

        List<BoxPx> washer = GeoVoxelShapeLoader.clipToCell(
                GeoVoxelShapeLoader.loadGeoBoxesNorth("ore_washer"), 0, 0, 0);
        assertTrue(washer.stream().anyMatch(box ->
                        Math.abs(box.x0() - 0.5) < EPS && Math.abs(box.x1() - 16.0) < EPS
                                && Math.abs(box.y0() - 0.0) < EPS && Math.abs(box.y1() - 3.0) < EPS
                                && Math.abs(box.z0() - 0.5) < EPS && Math.abs(box.z1() - 15.5) < EPS),
                "ore_washer trough was not right-shifted into the controller cell: " + washer);
    }

    @Test
    void rotatePitchHandlesUpAndDownAroundBlockCentre() {
        BoxPx original = new BoxPx(2.0, 3.0, 4.0, 6.0, 7.0, 10.0);
        assertEquals(new BoxPx(2.0, 6.0, 3.0, 6.0, 12.0, 7.0),
                GeoVoxelShapeLoader.rotatePitchDeg(original, 90));
        assertEquals(new BoxPx(2.0, 4.0, 9.0, 6.0, 10.0, 13.0),
                GeoVoxelShapeLoader.rotatePitchDeg(original, -90));
        assertEquals(original, GeoVoxelShapeLoader.rotatePitchDeg(original, 0));
        assertEquals(original, GeoVoxelShapeLoader.rotatePitchDeg(
                GeoVoxelShapeLoader.rotatePitchDeg(original, -90), 90));
        assertEquals(original, GeoVoxelShapeLoader.rotatePitchDeg(
                GeoVoxelShapeLoader.rotatePitchDeg(original, 90), -90));
    }

    @Test
    void rotatedCubeHelperMatchesGeckoLibSignConvention() {
        double[] noRotation = {0.0, 0.0, 0.0};
        List<BoxPx> upright = GeoVoxelShapeLoader.cubeBoxesNorth(
                -18.0, 3.0, -18.0, 4.0, 28.0, 4.0,
                noRotation, new double[]{-16.0, 3.0, -16.0}, 0.0);
        assertEquals(1, upright.size(), "zero rotation must stay one box");
        assertEquals(new BoxPx(22.0, 3.0, -10.0, 26.0, 31.0, -6.0), upright.get(0));

        List<BoxPx> slanted = GeoVoxelShapeLoader.cubeBoxesNorth(
                -18.0, 3.0, -18.0, 4.0, 28.0, 4.0,
                new double[]{-14.0, 0.0, 14.0}, new double[]{-16.0, 3.0, -16.0}, 0.0);
        assertEquals(7, slanted.size(), "28px rotated cube is sliced every 4px");
        BoxPx bottom = slanted.get(0);
        BoxPx top = slanted.get(slanted.size() - 1);
        assertTrue(containsPoint(bottom, 24.0, 4.0, -8.0),
                "bottom of the slanted pillar stays at the outer corner: " + bottom);
        // GeckoLib check value: upper centre (16,31,-16) becomes block-pixel (17.43,29.36,-1.23).
        assertTrue(containsPoint(top, 17.43, 29.36, -1.23),
                "top slice must lean inward to (17.43,29.36,-1.23): " + top);
        assertFalse(containsPoint(top, 24.0, 29.36, -8.0),
                "top slice must not stay at the upright outer corner: " + top);
        double bottomCenterX = (bottom.x0() + bottom.x1()) * 0.5;
        double bottomCenterZ = (bottom.z0() + bottom.z1()) * 0.5;
        double topCenterX = (top.x0() + top.x1()) * 0.5;
        double topCenterZ = (top.z0() + top.z1()) * 0.5;
        assertTrue(topCenterX < bottomCenterX - 3.0,
                "slanted pillar top should lean inward in x: " + slanted);
        assertTrue(topCenterZ > bottomCenterZ + 3.0,
                "slanted pillar top should lean inward in z: " + slanted);
    }

    @Test
    void subterraneanBoreCornerPillarsFollowSlantedGeometryNotVerticalBox() {
        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("subterranean_bore");
        assertFalse(north.isEmpty(), "subterranean_bore: geo model did not load");

        assertTrue(north.stream().anyMatch(box -> containsPoint(box, 24.0, 4.0, -8.0)),
                "subterranean_bore lower corner pillar missing at outer corner (y=4)");
        assertFalse(north.stream().anyMatch(box -> containsPoint(box, 24.0, 26.0, -8.0)),
                "subterranean_bore upper corner pillar still sticks out to the upright outer corner (y=26)");
        assertTrue(north.stream().anyMatch(box -> containsPoint(box, 18.5, 26.0, -2.5)),
                "subterranean_bore upper corner pillar missing at slanted inner position (y=26)");

        List<BoxPx> upperCorner = GeoVoxelShapeLoader.clipToCell(north, 1, 1, -1);
        assertFalse(upperCorner.isEmpty(), "subterranean_bore upper corner cell is empty");
        assertInCell(upperCorner, "subterranean_bore upper corner");
        // Local coordinates inside cell (1,1,-1): (8,10,8) is the upright outer corner,
        // (2.5,10,13.5) is the slanted inner position at y=26.
        assertFalse(upperCorner.stream().anyMatch(box -> containsPoint(box, 8.0, 10.0, 8.0)),
                "upper corner cell still covers the upright outer corner: " + upperCorner);
        assertTrue(upperCorner.stream().anyMatch(box -> containsPoint(box, 2.5, 10.0, 13.5)),
                "upper corner cell missing the slanted inner box: " + upperCorner);

        List<BoxPx> lowerCorner = GeoVoxelShapeLoader.clipToCell(north, 1, 0, -1);
        assertTrue(lowerCorner.stream().anyMatch(box -> containsPoint(box, 8.0, 4.0, 8.0)),
                "lower corner cell missing the outer corner pillar at y=4: " + lowerCorner);
    }

    @Test
    void pureY45DegreeOctagonalCubesDoNotBloatIntoAirCorners() {
        List<BoxPx> drum = GeoVoxelShapeLoader.cubeBoxesNorth(
                -14.0, 14.0, -14.0, 28.0, 24.0, 28.0,
                new double[]{0.0, 45.0, 0.0}, new double[]{0.0, 26.0, 0.0}, 0.0);
        assertEquals(12, drum.size(), "45-degree wide cube splits into 12 tight XZ strips without redundant Y slices");
        double totalVol = volume(drum);
        double trueVol = 28.0 * 24.0 * 28.0;
        assertTrue(totalVol <= trueVol * 1.10,
                "45-degree drum volume bloated: " + totalVol + " vs true " + trueVol);
        // Center is (8, y, 8), diamond cardinal tips reach 8 +/- 19.8, but diagonal corner (27, 26, 27) is air.
        assertTrue(drum.stream().anyMatch(box -> containsPoint(box, 27.5, 26.0, 8.0)),
                "45-degree drum missing cardinal tip");
        assertTrue(drum.stream().anyMatch(box -> containsPoint(box, 8.0 + 9.5, 26.0, 8.0 + 9.5)),
                "45-degree drum missing an interior point near its slanted edge: " + drum);
        assertFalse(drum.stream().anyMatch(box -> containsPoint(box, 27.0, 26.0, 27.0)),
                "45-degree drum bloated into empty diagonal air corner: " + drum);

        // Steam boiler's 13x1x13 45-degree collar must not seal the 1x1 cell's four air corners.
        List<BoxPx> boiler = GeoVoxelShapeLoader.loadGeoBoxesNorth("steam_boiler");
        assertFalse(boiler.stream().anyMatch(box -> containsPoint(box, 0.5, 14.5, 0.5)),
                "steam_boiler 45-degree collar bloated into empty block corner");

        // Large bronze tank's 28x2x28 45-degree crown lid must leave diagonal air corners open.
        List<BoxPx> tank = GeoVoxelShapeLoader.loadGeoBoxesNorth("large_bronze_tank");
        assertFalse(tank.stream().anyMatch(box -> containsPoint(box, 27.0, 42.0, 27.0)),
                "large_bronze_tank 45-degree crown bloated into diagonal air corner");

        // Magma core controller's 34x4x34 45-degree plinth must stay tight without air corners.
        List<BoxPx> magma = GeoVoxelShapeLoader.loadGeoBoxesNorth("magma_core_controller");
        assertFalse(magma.isEmpty(), "magma_core_controller: geo model did not load");
        assertTrue(magma.stream().anyMatch(box -> containsPoint(box, 31.5, 2.0, 8.0)),
                "magma_core_controller 45-degree plinth missing cardinal tip");
        assertFalse(magma.stream().anyMatch(box -> containsPoint(box, 31.5, 2.0, 31.5)),
                "magma_core_controller 45-degree plinth bloated into diagonal air corner");
    }

    @Test
    void siblingSlantedPillarModelsAlsoFollowSlantedGeometry() {
        // anchor_core is TWO_WIDE_RIGHT_SHIFTED (+8 in X).
        // Diagonal brace anchor_frame[16] leans inward from (27.5, 2, 5.5) toward (22.6, 18.6, 10.7).
        List<BoxPx> anchor = GeoVoxelShapeLoader.loadGeoBoxesNorth("anchor_core");
        assertTrue(anchor.stream().anyMatch(box -> containsPoint(box, 27.5, 3.0, 5.5)),
                "anchor_core lower slanted brace missing at base");
        assertTrue(anchor.stream().anyMatch(box -> containsPoint(box, 23.0, 17.0, 10.0)),
                "anchor_core upper slanted brace missing at inward-leaning position");

        // subterranean_relay is TWO_WIDE_RIGHT_SHIFTED (+8 in X).
        // Pillar relay_body[14] leans inward from (27.5, 1, 3.5); at y=10, z=2.5 is clear of relay_body[1] & [3].
        List<BoxPx> relay = GeoVoxelShapeLoader.loadGeoBoxesNorth("subterranean_relay");
        assertTrue(relay.stream().anyMatch(box -> containsPoint(box, 27.5, 2.0, 3.5)),
                "subterranean_relay lower slanted pillar missing at outer base");
        assertFalse(relay.stream().anyMatch(box -> containsPoint(box, 27.5, 10.0, 2.5)),
                "subterranean_relay upper slanted pillar still covers upright outer edge");
    }

    @Test
    void rotateCWFourTimesReturnsOriginalBox() {
        BoxPx original = new BoxPx(2.5, 3.0, 1.0, 11.0, 13.5, 9.0);
        BoxPx rotated = original;
        for (int i = 0; i < 4; i++) {
            rotated = GeoVoxelShapeLoader.rotateCW(rotated, 90);
        }
        assertEquals(original, rotated);
        assertEquals(original, GeoVoxelShapeLoader.rotateCW(original, 0));
        assertEquals(original, GeoVoxelShapeLoader.rotateCW(original, 360));
        // A 180 turn applied twice also returns the original box.
        assertEquals(original,
                GeoVoxelShapeLoader.rotateCW(GeoVoxelShapeLoader.rotateCW(original, 180), 180));
    }

    @Test
    void magmaCoreExcludesSpinningGyrosAndStaysBounded() {
        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("magma_core_controller");
        assertFalse(north.isEmpty(), "magma_core_controller: geo model did not load");

        // The spinning gyro rings sit at model y=25..27; the inner bar would cover
        // block-pixel point (8, 26, -1), which no static magma core bone covers.
        assertFalse(north.stream().anyMatch(box -> containsPoint(box, 8.0, 26.0, -1.0)),
                "gyro_inner bar leaked into the static magma core collision boxes");

        // The 45-degree plinth still keeps its tight footprint without air corners.
        assertTrue(north.stream().anyMatch(box -> containsPoint(box, 31.5, 2.0, 8.0)),
                "magma_core_controller 45-degree plinth missing cardinal tip");
        assertFalse(north.stream().anyMatch(box -> containsPoint(box, 31.5, 2.0, 31.5)),
                "magma_core_controller 45-degree plinth bloated into diagonal air corner");

        int cells = 0;
        for (int up = 0; up <= 2; up++) {
            for (int back = -1; back <= 1; back++) {
                for (int right = -1; right <= 1; right++) {
                    List<BoxPx> cell = GeoVoxelShapeLoader.clipToCell(north, right, up, back);
                    String what = "magma_core_controller cell (" + right + "," + up + "," + back + ")";
                    assertFalse(cell.isEmpty(), what + " has no boxes");
                    assertInCell(cell, what);
                    cells++;
                }
            }
        }
        assertEquals(27, cells, "magma_core_controller must occupy 27 cells");
        assertTrue(north.size() <= 320,
                "magma_core_controller static box count should stay bounded: " + north.size());
    }

    @Test
    void movableBonesExcludeLoopAnimatedPartsAndDescendantsButNotFoundationBones() {
        JsonObject geo = JsonParser.parseString("""
                {"minecraft:geometry":[{"bones":[
                  {"name":"root"},
                  {"name":"frame","parent":"root","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]},
                  {"name":"rotor","parent":"frame","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]},
                  {"name":"blade","parent":"rotor","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]},
                  {"name":"body","parent":"root","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]},
                  {"name":"arm","parent":"frame","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]},
                  {"name":"vault","parent":"root","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]},
                  {"name":"door_left","parent":"root","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]},
                  {"name":"gauge","parent":"frame","cubes":[{"origin":[0,0,0],"size":[1,1,1]}]}
                ]}]}
                """).getAsJsonObject();
        JsonObject anim = JsonParser.parseString("""
                {"animations":{
                  "animation.test.work":{"loop":true,"bones":{
                    "rotor":{"rotation":{"0.0":[0,0,0],"1.0":[0,360,0]}},
                    "blade":{"position":{"0.0":[0,0,0],"0.5":[0,-2,0]}},
                    "body":{"rotation":{"0.0":[0,0,0],"1.0":[0,10,0]}},
                    "frame":{"position":{"0.0":[0,0,0],"1.0":[0,1,0]}},
                    "arm":{"rotation":{"0.0":{"post":[0,0,0]},"1.0":{"post":[45,0,0]}}},
                    "gauge":{"rotation":{"0.0":[0,0,0],"1.0":[0,0,0]}}
                  }},
                  "animation.test.deploy":{"bones":{
                    "vault":{"position":{"0.0":[0,-6,0],"1.0":[0,0,0]}}
                  }},
                  "animation.test.opened":{"loop":true,"bones":{
                    "door_left":{"position":{"0.0":[0,0,0],"1.0":[9,0,0]}}
                  }}
                }}
                """).getAsJsonObject();

        Set<String> movable = GeoVoxelShapeLoader.movableBones(geo, anim);
        assertEquals(Set.of("rotor", "blade", "arm"), movable);

        Set<String> staticBones = GeoVoxelShapeLoader.resolveStaticBoneNames(geo, anim);
        assertEquals(Set.of("frame", "body", "vault", "door_left", "gauge"), staticBones);
        assertEquals(Set.of("frame", "rotor", "blade", "body", "arm", "vault", "door_left", "gauge"),
                GeoVoxelShapeLoader.resolveStaticBoneNames(geo, null));
    }

    @Test
    void resolveStaticBoneNamesFallsBackToAllBonesWhenEveryBoneMoves() {
        JsonObject geo = JsonParser.parseString("""
                {"minecraft:geometry":[{"bones":[
                  {"name":"root"},
                  {"name":"spinner","parent":"root","cubes":[{"origin":[0,0,0],"size":[2,2,2]}]}
                ]}]}
                """).getAsJsonObject();
        JsonObject anim = JsonParser.parseString("""
                {"animations":{"animation.test.spin":{"loop":true,"bones":{
                  "spinner":{"rotation":{"0.0":[0,0,0],"1.0":[0,0,360]}}
                }}}}
                """).getAsJsonObject();

        assertEquals(Set.of("spinner"), GeoVoxelShapeLoader.movableBones(geo, anim));
        assertEquals(Set.of("spinner"), GeoVoxelShapeLoader.resolveStaticBoneNames(geo, anim),
                "empty result must fall back to all bones instead of an empty shape");
    }

    @Test
    void realSteamFurnaceExcludesRunningPartsFromShape() {
        JsonObject geo = readResource("/assets/molta/geo/steam_furnace.geo.json");
        JsonObject anim = readResource("/assets/molta/animations/steam_furnace.animation.json");
        Set<String> movable = GeoVoxelShapeLoader.movableBones(geo, anim);
        assertTrue(movable.containsAll(Set.of(
                "draft_fan", "blower_piston", "damper_l", "damper_r",
                "flapper_l", "flapper_r", "gauge_needle")), "unexpected movable set: " + movable);
        assertFalse(movable.contains("hearth"));
        assertFalse(movable.contains("vault"));
        assertFalse(movable.contains("flue"));
        assertFalse(movable.contains("root"));

        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("steam_furnace");
        assertFalse(north.isEmpty());
        assertFalse(north.stream().anyMatch(box -> containsPoint(box, 1.5, 6.0, 8.0)),
                "draft_fan box must not remain in the static steam furnace shape");
    }

    @Test
    void realSteamWhistleKeepsStaticBaseAndDropsMovingBell() {
        JsonObject geo = readResource("/assets/molta/geo/steam_whistle.geo.json");
        JsonObject anim = readResource("/assets/molta/animations/steam_whistle.animation.json");
        Set<String> movable = GeoVoxelShapeLoader.movableBones(geo, anim);
        assertTrue(movable.contains("bell"));
        assertFalse(movable.contains("base"));
        List<BoxPx> north = GeoVoxelShapeLoader.loadGeoBoxesNorth("steam_whistle");
        assertFalse(north.isEmpty());
        assertFalse(north.stream().anyMatch(box -> containsPoint(box, 8.0, 10.0, 10.0)),
                "bell box must not remain in the static steam whistle shape");
        assertTrue(north.stream().anyMatch(box -> containsPoint(box, 8.0, 1.0, 8.0)),
                "static base must remain in the steam whistle shape");
    }

    private static JsonObject readResource(String path) {
        try (InputStream in = GeoVoxelShapeLoader.class.getResourceAsStream(path)) {
            assertTrue(in != null, "missing resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (Exception e) {
            throw new AssertionError("failed to read " + path, e);
        }
    }
}
