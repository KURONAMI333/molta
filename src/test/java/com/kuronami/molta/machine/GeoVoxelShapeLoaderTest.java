package com.kuronami.molta.machine;

import com.kuronami.molta.machine.GeoVoxelShapeLoader.BoxPx;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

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
            "steam_pump",
            "steam_roller",
            "steam_saw",
            "steam_scavenger_dock",
            "steam_vacuum",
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
}
