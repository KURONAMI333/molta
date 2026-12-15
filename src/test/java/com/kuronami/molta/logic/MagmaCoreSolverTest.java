package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-logic checks for the Magma Core solver: CSR index injectivity,
 * verified thermal equilibria (p=1 -> 160, p=3 -> 720, p=5 -> 1600 forging
 * band, p=6 scrams uncooled and settles cooled through a heat pipe), shell
 * validation, and heat-preserving remaps.
 */
class MagmaCoreSolverTest {

    private static MagmaCoreSolver.State grid(int dx, int dy, int dz) {
        return new MagmaCoreSolver.State(dx, dy, dz, new short[dx * dy * dz]);
    }

    private static void set(MagmaCoreSolver.State state, int x, int y, int z, short type) {
        state.cells[state.idx(x, y, z)] = type;
    }

    /** Rod at the center with {@code reflectors} reflector neighbors and one exchanger at +x. */
    private static MagmaCoreSolver.State benchmarkGrid(int reflectors) {
        var state = grid(3, 3, 3);
        set(state, 1, 1, 1, MagmaCoreSolver.ROD);
        set(state, 2, 1, 1, MagmaCoreSolver.EXCHANGER);
        int[][] spots = {{1, 0, 1}, {1, 2, 1}, {1, 1, 0}, {1, 1, 2}, {0, 1, 1}};
        for (int i = 0; i < reflectors; i++) {
            set(state, spots[i][0], spots[i][1], spots[i][2], MagmaCoreSolver.REFLECTOR);
        }
        return state;
    }

    private static MagmaCoreSolver.TickStats settle(MagmaCoreSolver.State state, int ticks) {
        MagmaCoreSolver.TickStats stats = null;
        for (int t = 0; t < ticks; t++) {
            stats = MagmaCoreSolver.tick(state, MagmaCoreSolver.Inputs.ALL);
        }
        return stats;
    }

    @Test
    void csrIndexIsInjectiveForAllInteriorSizes() {
        for (int dx = 3; dx <= 7; dx++) {
            for (int dy = 3; dy <= 5; dy++) {
                for (int dz = 3; dz <= 7; dz++) {
                    Set<Integer> seen = new HashSet<>();
                    for (int y = 0; y < dy; y++) {
                        for (int z = 0; z < dz; z++) {
                            for (int x = 0; x < dx; x++) {
                                int idx = MagmaCoreSolver.idx(x, y, z, dx, dz);
                                assertTrue(idx >= 0 && idx < dx * dy * dz,
                                        "dx=" + dx + " dy=" + dy + " dz=" + dz);
                                assertTrue(seen.add(idx), "colliding idx " + idx);
                            }
                        }
                    }
                    assertEquals(dx * dy * dz, seen.size());
                }
            }
        }
    }

    @Test
    void generationTable() {
        int[] expected = {2, 5, 9, 14, 20, 27, 35};
        for (int p = 1; p <= 7; p++) {
            assertEquals(expected[p - 1], MagmaCoreSolver.generate(p), "p=" + p);
        }
    }

    @Test
    void isolatedRodSettlesAt160() {
        var state = benchmarkGrid(0);
        settle(state, 3000);
        int heat = state.heat[state.idx(1, 1, 1)];
        assertEquals(160, heat, 20);
    }

    @Test
    void resonantP3SettlesAt720() {
        var state = benchmarkGrid(2);
        settle(state, 3000);
        int heat = state.heat[state.idx(1, 1, 1)];
        assertEquals(720, heat, 20);
    }

    @Test
    void resonantP5SettlesInForgingBandAt1600() {
        var state = benchmarkGrid(4);
        var stats = settle(state, 4000);
        int heat = state.heat[state.idx(1, 1, 1)];
        assertEquals(1600, heat, 20);
        assertEquals(1740, MagmaCoreSolver.cellTempK(heat), 20);
        assertTrue(heat >= MagmaCoreSolver.FORGE_MIN_ROD_HEAT);
        // 36 mB/t superheated steam at equilibrium.
        assertTrue(stats.steamMilli() >= 35_000 && stats.steamMilli() <= 37_000,
                "steamMilli=" + stats.steamMilli());
    }

    @Test
    void denseP6WithoutCoolingScrams() {
        var state = benchmarkGrid(5);
        boolean scrammed = false;
        for (int t = 0; t < 8000 && !scrammed; t++) {
            var stats = MagmaCoreSolver.tick(state, MagmaCoreSolver.Inputs.ALL);
            scrammed = stats.scramTriggered() || state.scrammed();
        }
        assertTrue(scrammed, "p=6 uncooled must scram");
        assertEquals(MagmaCoreSolver.SCRAM_COOLDOWN_TICKS, state.scramCooldownTicks);
    }

    @Test
    void denseP6CooledThroughHeatPipeSettlesBelowLimit() {
        // Rod (p=6: five reflectors + heat pipe) -> pipe -> exchanger + coolant duct.
        var state = grid(5, 3, 3);
        set(state, 1, 1, 1, MagmaCoreSolver.ROD);
        set(state, 0, 1, 1, MagmaCoreSolver.REFLECTOR);
        set(state, 1, 0, 1, MagmaCoreSolver.REFLECTOR);
        set(state, 1, 2, 1, MagmaCoreSolver.REFLECTOR);
        set(state, 1, 1, 0, MagmaCoreSolver.REFLECTOR);
        set(state, 1, 1, 2, MagmaCoreSolver.REFLECTOR);
        set(state, 2, 1, 1, MagmaCoreSolver.HEAT_PIPE);
        set(state, 3, 1, 1, MagmaCoreSolver.EXCHANGER);
        set(state, 2, 2, 1, MagmaCoreSolver.COOLANT_DUCT);
        var stats = settle(state, 8000);
        int rodHeat = state.heat[state.idx(1, 1, 1)];
        assertFalse(state.scrammed(), "cooled p=6 must not scram");
        assertTrue(rodHeat >= 1880 && rodHeat <= 1960, "rodHeat=" + rodHeat);
        assertTrue(stats.steamMilli() >= 38_000 && stats.steamMilli() <= 40_000,
                "steamMilli=" + stats.steamMilli());
        assertTrue(stats.coolantMb() > 0);
    }

    @Test
    void fuelConsumptionIsPMbPer30Ticks() {
        var state = benchmarkGrid(4); // p = 5
        int fuel = 0;
        for (int t = 0; t < 30; t++) {
            fuel += MagmaCoreSolver.tick(state, MagmaCoreSolver.Inputs.ALL).fuelMb();
        }
        assertEquals(5, fuel);
    }

    @Test
    void noFuelNoGeneration() {
        var state = benchmarkGrid(4);
        var cold = new MagmaCoreSolver.Inputs(false, true, true, true);
        for (int t = 0; t < 100; t++) {
            MagmaCoreSolver.tick(state, cold);
        }
        assertEquals(0, state.maxHeat());
    }

    @Test
    void remapPreservesHeatOnlyOnUnchangedCells() {
        var state = benchmarkGrid(4);
        settle(state, 500);
        int idx = state.idx(1, 1, 1);
        int heatBefore = state.heat[idx];
        assertTrue(heatBefore > 0);
        short[] cells = state.cells.clone();
        var same = MagmaCoreSolver.remapState(state, 3, 3, 3, cells);
        assertEquals(heatBefore, same.heat[idx]);
        cells[idx] = MagmaCoreSolver.AIR;
        var changed = MagmaCoreSolver.remapState(state, 3, 3, 3, cells);
        assertEquals(0, changed.heat[idx]);
    }

    private static java.util.Map<String, String> shellMap() {
        java.util.Map<String, String> blocks = new java.util.HashMap<>();
        int ext = 5;
        for (int y = 0; y < ext; y++) {
            for (int z = 0; z < ext; z++) {
                for (int x = 0; x < ext; x++) {
                    boolean interior = x > 0 && x < ext - 1 && y > 0 && y < ext - 1 && z > 0 && z < ext - 1;
                    blocks.put(x + "," + y + "," + z,
                            interior ? MagmaCoreSolver.ID_AIR : MagmaCoreSolver.ID_CASING);
                }
            }
        }
        blocks.put("2,0,2", MagmaCoreSolver.ID_CONTROLLER);
        blocks.put("2,4,2", MagmaCoreSolver.ID_STEAM_PORT);
        blocks.put("0,2,2", MagmaCoreSolver.ID_FLUID_PORT);
        blocks.put("4,2,2", MagmaCoreSolver.ID_FORGE_PORT);
        blocks.put("2,2,0", MagmaCoreSolver.ID_GLASS);
        blocks.put("1,1,1", "molta:core_rod");
        return blocks;
    }

    private static MagmaCoreSolver.BlockView view(java.util.Map<String, String> blocks) {
        return (x, y, z) -> blocks.getOrDefault(x + "," + y + "," + z, MagmaCoreSolver.ID_AIR);
    }

    @Test
    void validShellPasses() {
        assertTrue(MagmaCoreSolver.validateShell(view(shellMap()), 5, 5, 5).valid());
    }

    /**
     * Shell of {@code extX x extY x extZ} whose side-wall central windows are
     * air and whose 12 frame edges use forged pillars when requested.
     */
    private static java.util.Map<String, String> openTowerMap(int extX, int extY, int extZ,
            boolean forgedFrame) {
        java.util.Map<String, String> blocks = new java.util.HashMap<>();
        for (int y = 0; y < extY; y++) {
            for (int z = 0; z < extZ; z++) {
                for (int x = 0; x < extX; x++) {
                    String key = x + "," + y + "," + z;
                    boolean interior = x > 0 && x < extX - 1 && y > 0 && y < extY - 1
                            && z > 0 && z < extZ - 1;
                    if (interior) {
                        blocks.put(key, MagmaCoreSolver.ID_AIR);
                        continue;
                    }
                    int edges = (x == 0 || x == extX - 1 ? 1 : 0)
                            + (y == 0 || y == extY - 1 ? 1 : 0)
                            + (z == 0 || z == extZ - 1 ? 1 : 0);
                    if (edges >= 2) {
                        blocks.put(key, forgedFrame
                                ? MagmaCoreSolver.ID_FORGED_PILLAR : MagmaCoreSolver.ID_CASING);
                        continue;
                    }
                    boolean onX = x == 0 || x == extX - 1;
                    boolean onZ = z == 0 || z == extZ - 1;
                    boolean sideWall = y > 0 && y < extY - 1 && onX != onZ;
                    if (sideWall) {
                        int u = onX ? z : x;
                        int ext = onX ? extZ : extX;
                        boolean window = y >= 2 && y <= extY - 3 && u >= 2 && u <= ext - 3;
                        blocks.put(key, window ? MagmaCoreSolver.ID_AIR : MagmaCoreSolver.ID_CASING);
                    } else {
                        blocks.put(key, MagmaCoreSolver.ID_CASING);
                    }
                }
            }
        }
        blocks.put("2,0,2", MagmaCoreSolver.ID_CONTROLLER);
        blocks.put("2," + (extY - 1) + ",2", MagmaCoreSolver.ID_STEAM_PORT);
        blocks.put("0,2,1", MagmaCoreSolver.ID_FLUID_PORT);
        blocks.put("1,2,0", MagmaCoreSolver.ID_FORGE_PORT);
        return blocks;
    }

    private static void assertOpenTowerForms(int extX, int extY, int extZ) {
        var result = MagmaCoreSolver.validateShell(
                view(openTowerMap(extX, extY, extZ, true)), extX, extY, extZ);
        assertTrue(result.valid(), "open tower " + extX + "x" + extY + "x" + extZ
                + " should form but failed with " + result.error());
        assertTrue(result.openTower(), "open tower not detected for "
                + extX + "x" + extY + "x" + extZ);
    }

    @Test
    void openTowerFormsWithCenterWindowsAndForgedPillars() {
        assertOpenTowerForms(5, 5, 5);
        assertOpenTowerForms(7, 5, 7);
        assertOpenTowerForms(9, 7, 9);
    }

    @Test
    void closedShellStaysCompatibleAndIsNotAnOpenTower() {
        var result = MagmaCoreSolver.validateShell(view(shellMap()), 5, 5, 5);
        assertTrue(result.valid());
        assertFalse(result.openTower(), "fully closed shell must not be an open tower");
    }

    @Test
    void openTowerRejectsAirInSideWallPerimeterBand() {
        // (0,1,2) sits directly under the 5x5x5 window: skeletal frame cheat.
        var under = openTowerMap(5, 5, 5, true);
        under.put("0,1,2", MagmaCoreSolver.ID_AIR);
        var underResult = MagmaCoreSolver.validateShell(view(under), 5, 5, 5);
        assertFalse(underResult.valid(), "air in the band under the window must be rejected");
        assertEquals(MagmaCoreSolver.ErrorKind.FACE_BLOCK_NOT_ALLOWED, underResult.error());

        // (0,2,1) is the horizontal band beside the window.
        var side = openTowerMap(5, 5, 5, true);
        side.put("0,2,1", MagmaCoreSolver.ID_AIR);
        var sideResult = MagmaCoreSolver.validateShell(view(side), 5, 5, 5);
        assertFalse(sideResult.valid(), "air beside the window must be rejected");
        assertEquals(MagmaCoreSolver.ErrorKind.FACE_BLOCK_NOT_ALLOWED, sideResult.error());
    }

    @Test
    void openTowerRejectsAirInBottomAndTopFaces() {
        var bottom = openTowerMap(5, 5, 5, true);
        bottom.put("1,0,2", MagmaCoreSolver.ID_AIR);
        var bottomResult = MagmaCoreSolver.validateShell(view(bottom), 5, 5, 5);
        assertFalse(bottomResult.valid(), "air in the bottom face must be rejected");
        assertEquals(MagmaCoreSolver.ErrorKind.FACE_BLOCK_NOT_ALLOWED, bottomResult.error());

        var top = openTowerMap(5, 5, 5, true);
        top.put("1,4,2", MagmaCoreSolver.ID_AIR);
        var topResult = MagmaCoreSolver.validateShell(view(top), 5, 5, 5);
        assertFalse(topResult.valid(), "air in the top face must be rejected");
        assertEquals(MagmaCoreSolver.ErrorKind.FACE_BLOCK_NOT_ALLOWED, topResult.error());
    }

    @Test
    void forgedPillarIsRejectedOutsideTheFrame() {
        var map = openTowerMap(5, 5, 5, true);
        map.put("0,2,2", MagmaCoreSolver.ID_FORGED_PILLAR);
        var result = MagmaCoreSolver.validateShell(view(map), 5, 5, 5);
        assertFalse(result.valid(), "forged pillar is a frame block, not a face block");
        assertEquals(MagmaCoreSolver.ErrorKind.FACE_BLOCK_NOT_ALLOWED, result.error());
    }

    @Test
    void shellRejectsBadFrameAndMissingPortsWithCoordinates() {
        var frame = shellMap();
        frame.put("0,0,0", MagmaCoreSolver.ID_GLASS);
        var frameResult = MagmaCoreSolver.validateShell(view(frame), 5, 5, 5);
        assertFalse(frameResult.valid());
        assertEquals(MagmaCoreSolver.ErrorKind.FRAME_NOT_CASING, frameResult.error());

        var noSteam = shellMap();
        noSteam.put("2,4,2", MagmaCoreSolver.ID_CASING);
        assertEquals(MagmaCoreSolver.ErrorKind.STEAM_PORT_MISSING,
                MagmaCoreSolver.validateShell(view(noSteam), 5, 5, 5).error());

        var noFluid = shellMap();
        noFluid.put("0,2,2", MagmaCoreSolver.ID_CASING);
        assertEquals(MagmaCoreSolver.ErrorKind.FLUID_PORT_MISSING,
                MagmaCoreSolver.validateShell(view(noFluid), 5, 5, 5).error());

        var twoControllers = shellMap();
        twoControllers.put("2,2,4", MagmaCoreSolver.ID_CONTROLLER);
        assertEquals(MagmaCoreSolver.ErrorKind.CONTROLLER_COUNT,
                MagmaCoreSolver.validateShell(view(twoControllers), 5, 5, 5).error());

        var badInterior = shellMap();
        badInterior.put("2,2,2", "minecraft:stone");
        var interiorResult = MagmaCoreSolver.validateShell(view(badInterior), 5, 5, 5);
        assertEquals(MagmaCoreSolver.ErrorKind.INTERIOR_BLOCK_NOT_ALLOWED, interiorResult.error());
        assertEquals(2, interiorResult.ex());
        assertEquals(2, interiorResult.ey());
        assertEquals(2, interiorResult.ez());
    }
}
