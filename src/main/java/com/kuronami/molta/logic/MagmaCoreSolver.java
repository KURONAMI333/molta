package com.kuronami.molta.logic;

import java.util.Set;

/**
 * Pure-Java thermal solver for the Magma Core multiblock (no Minecraft types).
 *
 * <p>The interior is a CSR grid ({@code dx x dy x dz}, interior sizes
 * {@code 3..7 x 3..5 x 3..7}) indexed by {@code idx = (y * dz + z) * dx + x}.
 * Each tick is double-buffered integer arithmetic:
 * <ul>
 *   <li>core rods generate {@link #generate(int)} heat from their resonance
 *       count {@code p} and burn blaze fuel at {@code p} mB per 30 ticks;</li>
 *   <li>heat pipes equalize 1/8 of the difference with rod/pipe neighbors;</li>
 *   <li>exchangers extract {@code min(80, H/80)} from hotter rod/pipe neighbors
 *       and make superheated steam at a water ratio of 1 -> 2.5;</li>
 *   <li>coolant ducts extract {@code min(48, max(0, H-1300)*3/200)};</li>
 *   <li>catalyst injectors boost forging speed and effective temperature.</li>
 * </ul>
 * Heat at {@link #MAX_HEAT} for {@link #SCRAM_TICKS} ticks triggers a scram
 * (stop + cooldown, never an explosion). Verified equilibria: an isolated
 * rod with one exchanger settles at 160, {@code p=5} at 1600 (forging band),
 * {@code p=6} without cooling scrams, {@code p=6} cooled through a heat pipe
 * settles just below the limit.
 */
public final class MagmaCoreSolver {

    /** Block id view: relative coordinates with the origin at the structure min corner. */
    @FunctionalInterface
    public interface BlockView {
        /** Block id at {@code (x,y,z)}, or {@code null} when that chunk is not loaded. */
        String blockId(int x, int y, int z);
    }

    public static final short AIR = 0;
    public static final short ROD = 1;
    public static final short REFLECTOR = 2;
    public static final short HEAT_PIPE = 3;
    public static final short EXCHANGER = 4;
    public static final short COOLANT_DUCT = 5;
    public static final short CATALYST_INJECTOR = 6;

    public static final String ID_AIR = "minecraft:air";
    public static final String ID_CASING = "molta:blacksteel_casing";
    public static final String ID_FORGED_PILLAR = "molta:forged_pillar";
    public static final String ID_GLASS = "molta:forged_glass";
    public static final String ID_CONTROLLER = "molta:magma_core_controller";
    public static final String ID_STEAM_PORT = "molta:magma_core_steam_port";
    public static final String ID_FLUID_PORT = "molta:magma_core_fluid_port";
    public static final String ID_FORGE_PORT = "molta:magma_core_forge_port";

    public static final Set<String> FACE_BLOCKS = Set.of(
            ID_CASING, ID_GLASS, ID_CONTROLLER, ID_STEAM_PORT, ID_FLUID_PORT, ID_FORGE_PORT);

    public static final int MIN_EXT_XZ = 5;
    public static final int MAX_EXT_XZ = 9;
    public static final int MIN_EXT_Y = 5;
    public static final int MAX_EXT_Y = 7;

    public static final int MAX_HEAT = 2000;
    public static final int WARN_HEAT = 1850;
    public static final int FORGE_MIN_ROD_HEAT = 1445;
    public static final int SCRAM_TICKS = 200;
    public static final int SCRAM_COOLDOWN_TICKS = 600;

    public static final int COOLANT_CONSUMPTION_MB = 2;
    public static final int CATALYST_CONSUMPTION_MB = 1;
    public static final int MAX_CATALYST_BONUS = 3;

    /** Open-tower cores above this temperature burn entities inside the shell. */
    public static final int OPEN_TOWER_HAZARD_MIN_TEMP_K = 800;
    public static final float OPEN_TOWER_HAZARD_DAMAGE = 2.0F;
    public static final int OPEN_TOWER_HAZARD_INTERVAL = 10;

    /** Shell validation failure kinds. */
    public enum ErrorKind {
        NONE,
        SIZE_OUT_OF_RANGE,
        FRAME_NOT_CASING,
        CONTROLLER_COUNT,
        STEAM_PORT_MISSING,
        FLUID_PORT_MISSING,
        FACE_BLOCK_NOT_ALLOWED,
        INTERIOR_BLOCK_NOT_ALLOWED,
        UNLOADED
    }

    /**
     * Validation outcome: valid flag, failure kind, the local error
     * coordinate, and whether the shell is an open tower (at least one
     * central side-wall window cell is air).
     */
    public record Result(boolean valid, ErrorKind error, int ex, int ey, int ez, boolean openTower) {
        public static Result ok() {
            return ok(false);
        }

        public static Result ok(boolean openTower) {
            return new Result(true, ErrorKind.NONE, -1, -1, -1, openTower);
        }

        public static Result fail(ErrorKind error, int ex, int ey, int ez) {
            return new Result(false, error, ex, ey, ez, false);
        }
    }

    /** Per-tick supply flags. {@code false} stops the matching consumption/extraction. */
    public record Inputs(boolean fuel, boolean water, boolean coolant, boolean catalyst) {
        public static final Inputs ALL = new Inputs(true, true, true, true);
        public static final Inputs NONE = new Inputs(false, false, false, false);
    }

    /** Amounts consumed/produced by one tick. */
    public record TickStats(
            int fuelMb,
            long steamMilli,
            long waterMilli,
            int coolantMb,
            int catalystMb,
            int catalystBonusCount,
            boolean scramTriggered) {
    }

    /** Mutable simulation state for one formed core. */
    public static final class State {
        public final int dx;
        public final int dy;
        public final int dz;
        public final short[] cells;
        public final int[] heat;
        public final int[] fuelAccum;
        public long milliSteam;
        public int overheatTicks;
        public int scramCooldownTicks;

        public State(int dx, int dy, int dz, short[] cells) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.cells = cells;
            this.heat = new int[cells.length];
            this.fuelAccum = new int[cells.length];
        }

        public int idx(int x, int y, int z) {
            return MagmaCoreSolver.idx(x, y, z, dx, dz);
        }

        public int size() {
            return cells.length;
        }

        public int maxHeat() {
            int max = 0;
            for (int h : heat) {
                max = Math.max(max, h);
            }
            return max;
        }

        public int maxRodHeat() {
            int max = 0;
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] == ROD) {
                    max = Math.max(max, heat[i]);
                }
            }
            return max;
        }

        public int rodCount() {
            int count = 0;
            for (short cell : cells) {
                if (cell == ROD) {
                    count++;
                }
            }
            return count;
        }

        public boolean scrammed() {
            return scramCooldownTicks > 0;
        }
    }

    private MagmaCoreSolver() {
    }

    /** CSR index: {@code (y * dz + z) * dx + x}. */
    public static int idx(int x, int y, int z, int dx, int dz) {
        return (y * dz + z) * dx + x;
    }

    /** Cell temperature in kelvin: {@code 300 + H * 9 / 10}. */
    public static int cellTempK(int heat) {
        return 300 + (heat * 9) / 10;
    }

    /** Rod heat generation for resonance count {@code p}: {@code (p*p + 3*p) / 2}. */
    public static int generate(int p) {
        return (p * p + 3 * p) / 2;
    }

    /** Exchanger extraction from a hotter neighbor cell: {@code min(80, H / 80)}. */
    public static int exchangerExtract(int heat) {
        return Math.min(80, Math.max(0, heat) / 80);
    }

    /** Coolant duct extraction from a neighbor cell (hot zone only). */
    public static int coolantExtract(int heat) {
        return Math.min(48, Math.max(0, heat - 1300) * 3 / 200);
    }

    /** Interior cell type for a block id, or {@code -1} when not an interior block. */
    public static short cellTypeOf(String blockId) {
        if (blockId == null) {
            return -1;
        }
        return switch (blockId) {
            case ID_AIR -> AIR;
            case "molta:core_rod" -> ROD;
            case "molta:core_reflector" -> REFLECTOR;
            case "molta:core_heat_pipe" -> HEAT_PIPE;
            case "molta:core_exchanger" -> EXCHANGER;
            case "molta:core_coolant_duct" -> COOLANT_DUCT;
            case "molta:core_catalyst_injector" -> CATALYST_INJECTOR;
            default -> -1;
        };
    }

    /** Port/controller tally shared across the shell regions. */
    private static final class ShellCounts {
        int controllers;
        int steamPorts;
        int fluidPorts;
        int firstControllerX = -1;
        int firstControllerY = -1;
        int firstControllerZ = -1;
    }

    /**
     * Validates one shell candidate of exterior size {@code (dx, dy, dz)} seen
     * through {@code view} (relative coordinates, origin at the min corner).
     *
     * <p>The shell is checked region by region, cheapest rejection first:
     * <ol>
     *   <li>12 frame edges: blacksteel casing or forged pillar;</li>
     *   <li>bottom and top faces: solid face blocks only (never air);</li>
     *   <li>side-wall perimeter band (one cell in from every edge): solid;</li>
     *   <li>side-wall central window: air allowed, everything else must be a
     *       face block (any air here makes the result an open tower);</li>
     *   <li>interior: air or puzzle cells.</li>
     * </ol>
     * Exactly one controller, at least one steam port and one fluid port are
     * required. The classic six-face closed shell stays fully valid.
     */
    public static Result validateShell(BlockView view, int dx, int dy, int dz) {
        if (view == null || dx < MIN_EXT_XZ || dx > MAX_EXT_XZ
                || dz < MIN_EXT_XZ || dz > MAX_EXT_XZ
                || dy < MIN_EXT_Y || dy > MAX_EXT_Y) {
            return Result.fail(ErrorKind.SIZE_OUT_OF_RANGE, -1, -1, -1);
        }

        // 1. Frame edges first: the most common cheat (skeletal frame) exits here.
        for (int y = 0; y < dy; y++) {
            for (int z = 0; z < dz; z++) {
                for (int x = 0; x < dx; x++) {
                    if (edgeCount(x, y, z, dx, dy, dz) < 2) {
                        continue;
                    }
                    String id = view.blockId(x, y, z);
                    if (id == null) {
                        return Result.fail(ErrorKind.UNLOADED, x, y, z);
                    }
                    if (!ID_CASING.equals(id) && !ID_FORGED_PILLAR.equals(id)) {
                        return Result.fail(ErrorKind.FRAME_NOT_CASING, x, y, z);
                    }
                }
            }
        }

        ShellCounts counts = new ShellCounts();

        // 2. Bottom and top faces: solid face blocks, air is never allowed.
        for (int y : new int[] {0, dy - 1}) {
            for (int z = 0; z < dz; z++) {
                for (int x = 0; x < dx; x++) {
                    if (edgeCount(x, y, z, dx, dy, dz) >= 2) {
                        continue;
                    }
                    Result error = checkFaceBlock(view.blockId(x, y, z), x, y, z, counts);
                    if (error != null) {
                        return error;
                    }
                }
            }
        }

        // 3. Side-wall perimeter band: the one-cell frame just inside every edge.
        for (int y = 1; y < dy - 1; y++) {
            for (int z = 0; z < dz; z++) {
                for (int x = 0; x < dx; x++) {
                    if (!isSideWall(x, y, z, dx, dy, dz)) {
                        continue;
                    }
                    boolean onXFace = x == 0 || x == dx - 1;
                    int u = onXFace ? z : x;
                    int ext = onXFace ? dz : dx;
                    if (y != 1 && y != dy - 2 && u != 1 && u != ext - 2) {
                        continue;
                    }
                    Result error = checkFaceBlock(view.blockId(x, y, z), x, y, z, counts);
                    if (error != null) {
                        return error;
                    }
                }
            }
        }

        // 4. Side-wall central window: air allowed only here.
        boolean openTower = false;
        for (int y = 2; y < dy - 2; y++) {
            for (int z = 0; z < dz; z++) {
                for (int x = 0; x < dx; x++) {
                    if (!isSideWall(x, y, z, dx, dy, dz)) {
                        continue;
                    }
                    boolean onXFace = x == 0 || x == dx - 1;
                    int u = onXFace ? z : x;
                    int ext = onXFace ? dz : dx;
                    if (u < 2 || u > ext - 3) {
                        continue;
                    }
                    String id = view.blockId(x, y, z);
                    if (ID_AIR.equals(id)) {
                        openTower = true;
                        continue;
                    }
                    Result error = checkFaceBlock(id, x, y, z, counts);
                    if (error != null) {
                        return error;
                    }
                }
            }
        }

        // 5. Interior: air or puzzle cells only.
        for (int y = 1; y < dy - 1; y++) {
            for (int z = 1; z < dz - 1; z++) {
                for (int x = 1; x < dx - 1; x++) {
                    String id = view.blockId(x, y, z);
                    if (id == null) {
                        return Result.fail(ErrorKind.UNLOADED, x, y, z);
                    }
                    if (cellTypeOf(id) < 0) {
                        return Result.fail(ErrorKind.INTERIOR_BLOCK_NOT_ALLOWED, x, y, z);
                    }
                }
            }
        }

        if (counts.controllers != 1) {
            return Result.fail(ErrorKind.CONTROLLER_COUNT,
                    counts.firstControllerX, counts.firstControllerY, counts.firstControllerZ);
        }
        if (counts.steamPorts < 1) {
            return Result.fail(ErrorKind.STEAM_PORT_MISSING, -1, -1, -1);
        }
        if (counts.fluidPorts < 1) {
            return Result.fail(ErrorKind.FLUID_PORT_MISSING, -1, -1, -1);
        }
        return Result.ok(openTower);
    }

    /** Number of shell faces a cell lies on (0 interior, 1 face, 2 edge, 3 corner). */
    private static int edgeCount(int x, int y, int z, int dx, int dy, int dz) {
        return (x == 0 || x == dx - 1 ? 1 : 0)
                + (y == 0 || y == dy - 1 ? 1 : 0)
                + (z == 0 || z == dz - 1 ? 1 : 0);
    }

    /** Side wall: exactly one horizontal face, between bottom and top. */
    private static boolean isSideWall(int x, int y, int z, int dx, int dy, int dz) {
        boolean onX = x == 0 || x == dx - 1;
        boolean onZ = z == 0 || z == dz - 1;
        return y > 0 && y < dy - 1 && onX != onZ;
    }

    private static Result checkFaceBlock(String id, int x, int y, int z, ShellCounts counts) {
        if (id == null) {
            return Result.fail(ErrorKind.UNLOADED, x, y, z);
        }
        if (!FACE_BLOCKS.contains(id)) {
            return Result.fail(ErrorKind.FACE_BLOCK_NOT_ALLOWED, x, y, z);
        }
        if (ID_CONTROLLER.equals(id)) {
            counts.controllers++;
            if (counts.firstControllerX < 0) {
                counts.firstControllerX = x;
                counts.firstControllerY = y;
                counts.firstControllerZ = z;
            }
        } else if (ID_STEAM_PORT.equals(id)) {
            counts.steamPorts++;
        } else if (ID_FLUID_PORT.equals(id)) {
            counts.fluidPorts++;
        }
        return null;
    }

    /**
     * Builds the interior cell array for exterior size {@code (dx, dy, dz)}
     * from a block view. Interior coordinates are relative to the shell
     * origin; index {@code (x, y, z)} in the result is relative to the
     * interior min corner.
     */
    public static short[] snapshotCells(BlockView view, int dx, int dy, int dz) {
        int ix = dx - 2;
        int iy = dy - 2;
        int iz = dz - 2;
        short[] cells = new short[ix * iy * iz];
        for (int y = 0; y < iy; y++) {
            for (int z = 0; z < iz; z++) {
                for (int x = 0; x < ix; x++) {
                    short type = cellTypeOf(view.blockId(x + 1, y + 1, z + 1));
                    cells[idx(x, y, z, ix, iz)] = type < 0 ? AIR : type;
                }
            }
        }
        return cells;
    }

    /**
     * Remaps heat/fuel accumulators onto a new interior layout: cells keeping
     * both relative position and type inherit their heat, changed cells reset
     * to zero. Steam buffer, overheat counter, and scram cooldown carry over.
     */
    public static State remapState(State old, int dx, int dy, int dz, short[] newCells) {
        State next = new State(dx, dy, dz, newCells);
        next.milliSteam = old.milliSteam;
        next.overheatTicks = old.overheatTicks;
        next.scramCooldownTicks = old.scramCooldownTicks;
        for (int y = 0; y < dy; y++) {
            for (int z = 0; z < dz; z++) {
                for (int x = 0; x < dx; x++) {
                    if (x >= old.dx || y >= old.dy || z >= old.dz) {
                        continue;
                    }
                    int newIndex = next.idx(x, y, z);
                    int oldIndex = old.idx(x, y, z);
                    if (old.cells[oldIndex] == newCells[newIndex]) {
                        next.heat[newIndex] = old.heat[oldIndex];
                        next.fuelAccum[newIndex] = old.fuelAccum[oldIndex];
                    }
                }
            }
        }
        return next;
    }

    /**
     * Advances the simulation one tick (double-buffered). Generation is
     * suspended during scram cooldown; conduction, extraction, and cooling
     * continue so the core can actually cool down.
     */
    public static TickStats tick(State state, Inputs inputs) {
        int dx = state.dx;
        int dy = state.dy;
        int dz = state.dz;
        short[] cells = state.cells;
        int[] heat = state.heat;
        int[] next = heat.clone();
        boolean scrammed = state.scramCooldownTicks > 0;

        int fuelMb = 0;
        long steamMilli = 0;

        // Rod resonance generation and fuel metering.
        for (int y = 0; y < dy; y++) {
            for (int z = 0; z < dz; z++) {
                for (int x = 0; x < dx; x++) {
                    int i = state.idx(x, y, z);
                    if (cells[i] != ROD) {
                        continue;
                    }
                    if (inputs.fuel() && !scrammed) {
                        int p = resonance(state, x, y, z);
                        state.fuelAccum[i] += p;
                        fuelMb += state.fuelAccum[i] / 30;
                        state.fuelAccum[i] %= 30;
                        next[i] += generate(p);
                    }
                }
            }
        }

        // Heat pipe conduction: 1/8 of the difference with rod/pipe neighbors.
        for (int y = 0; y < dy; y++) {
            for (int z = 0; z < dz; z++) {
                for (int x = 0; x < dx; x++) {
                    int i = state.idx(x, y, z);
                    if (cells[i] != HEAT_PIPE) {
                        continue;
                    }
                    forEachNeighbor(state, x, y, z, (nx, ny, nz) -> {
                        int j = state.idx(nx, ny, nz);
                        if (cells[j] == ROD || cells[j] == HEAT_PIPE) {
                            int delta = (heat[i] - heat[j]) / 8;
                            next[i] -= delta;
                            next[j] += delta;
                        }
                    });
                }
            }
        }

        // Exchanger extraction and steam generation.
        if (inputs.water()) {
            for (int y = 0; y < dy; y++) {
                for (int z = 0; z < dz; z++) {
                    for (int x = 0; x < dx; x++) {
                        int i = state.idx(x, y, z);
                        if (cells[i] != EXCHANGER) {
                            continue;
                        }
                        for (int[] n : neighbors(state, x, y, z)) {
                            int j = state.idx(n[0], n[1], n[2]);
                            if ((cells[j] == ROD || cells[j] == HEAT_PIPE) && heat[j] > 0) {
                                int extract = exchangerExtract(heat[j]);
                                next[j] -= extract;
                                steamMilli += (long) extract * (2000L + heat[j]) / 2L;
                            }
                        }
                    }
                }
            }
        }

        // Coolant duct extraction.
        int activeDucts = 0;
        if (inputs.coolant()) {
            for (int y = 0; y < dy; y++) {
                for (int z = 0; z < dz; z++) {
                    for (int x = 0; x < dx; x++) {
                        int i = state.idx(x, y, z);
                        if (cells[i] != COOLANT_DUCT) {
                            continue;
                        }
                        boolean active = false;
                        for (int[] n : neighbors(state, x, y, z)) {
                            int j = state.idx(n[0], n[1], n[2]);
                            if (cells[j] == ROD || cells[j] == HEAT_PIPE) {
                                int extract = coolantExtract(heat[j]);
                                if (extract > 0) {
                                    next[j] -= extract;
                                    active = true;
                                }
                            }
                        }
                        if (active) {
                            activeDucts++;
                        }
                    }
                }
            }
        }

        // Catalyst injectors adjacent to rods.
        int activeInjectors = 0;
        if (inputs.catalyst()) {
            for (int y = 0; y < dy; y++) {
                for (int z = 0; z < dz; z++) {
                    for (int x = 0; x < dx; x++) {
                        int i = state.idx(x, y, z);
                        if (cells[i] != CATALYST_INJECTOR) {
                            continue;
                        }
                        for (int[] n : neighbors(state, x, y, z)) {
                            if (cells[state.idx(n[0], n[1], n[2])] == ROD) {
                                activeInjectors++;
                                break;
                            }
                        }
                    }
                }
            }
        }

        // Clamp and commit.
        for (int i = 0; i < next.length; i++) {
            if (cells[i] != ROD && cells[i] != HEAT_PIPE) {
                next[i] = 0;
            } else {
                next[i] = Math.max(0, Math.min(MAX_HEAT, next[i]));
            }
        }
        System.arraycopy(next, 0, state.heat, 0, next.length);
        state.milliSteam += steamMilli;

        // Scram bookkeeping.
        boolean triggered = false;
        if (state.scramCooldownTicks > 0) {
            state.scramCooldownTicks--;
            state.overheatTicks = 0;
        } else if (state.maxHeat() >= MAX_HEAT) {
            state.overheatTicks++;
            if (state.overheatTicks >= SCRAM_TICKS) {
                state.scramCooldownTicks = SCRAM_COOLDOWN_TICKS;
                state.overheatTicks = 0;
                triggered = true;
            }
        } else {
            state.overheatTicks = Math.max(0, state.overheatTicks - 2);
        }

        long waterMilli = steamMilli * 2 / 5;
        return new TickStats(
                fuelMb,
                steamMilli,
                waterMilli,
                activeDucts * COOLANT_CONSUMPTION_MB,
                activeInjectors * CATALYST_CONSUMPTION_MB,
                Math.min(MAX_CATALYST_BONUS, activeInjectors),
                triggered);
    }

    /** Resonance count {@code p = 1 + adjacent rods + adjacent reflectors}. */
    public static int resonance(State state, int x, int y, int z) {
        int p = 1;
        for (int[] n : neighbors(state, x, y, z)) {
            short type = state.cells[state.idx(n[0], n[1], n[2])];
            if (type == ROD || type == REFLECTOR) {
                p++;
            }
        }
        return p;
    }

    private static java.util.List<int[]> neighbors(State state, int x, int y, int z) {
        java.util.List<int[]> result = new java.util.ArrayList<>(6);
        if (x > 0) {
            result.add(new int[] {x - 1, y, z});
        }
        if (x < state.dx - 1) {
            result.add(new int[] {x + 1, y, z});
        }
        if (y > 0) {
            result.add(new int[] {x, y - 1, z});
        }
        if (y < state.dy - 1) {
            result.add(new int[] {x, y + 1, z});
        }
        if (z > 0) {
            result.add(new int[] {x, y, z - 1});
        }
        if (z < state.dz - 1) {
            result.add(new int[] {x, y, z + 1});
        }
        return result;
    }

    @FunctionalInterface
    private interface NeighborVisitor {
        void visit(int x, int y, int z);
    }

    private static void forEachNeighbor(State state, int x, int y, int z, NeighborVisitor visitor) {
        if (x > 0) {
            visitor.visit(x - 1, y, z);
        }
        if (x < state.dx - 1) {
            visitor.visit(x + 1, y, z);
        }
        if (y > 0) {
            visitor.visit(x, y - 1, z);
        }
        if (y < state.dy - 1) {
            visitor.visit(x, y + 1, z);
        }
        if (z > 0) {
            visitor.visit(x, y, z - 1);
        }
        if (z < state.dz - 1) {
            visitor.visit(x, y, z + 1);
        }
    }
}
