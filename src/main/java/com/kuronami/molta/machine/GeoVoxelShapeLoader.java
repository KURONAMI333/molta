package com.kuronami.molta.machine;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds block collision and outline shapes directly from the cubes of a
 * machine's GeckoLib {@code .geo.json} model, so the collision box matches
 * what is on screen instead of a full cube. Plain block models
 * ({@code models/block/*.json}) are handled the same way through
 * {@link #blockModelShape(String, int)}.
 *
 * <p>Resources are read from the classpath with
 * {@link Class#getResourceAsStream(String)} instead of a resource manager,
 * so the loader works on both the client and the server and the pure box
 * math below can be unit tested without bootstrapping Minecraft.
 *
 * <p>Geo cubes use the model convention where the controller cell sits at
 * the origin facing north: {@code x} grows to the model's left, {@code z}
 * grows towards the back. Boxes are converted to north-facing block pixels
 * with {@code x0 = 8 - (ox + sx)}, {@code x1 = 8 - ox},
 * {@code z0 = 8 + oz}, {@code z1 = 8 + oz + sz} (plus {@code shiftRight}
 * for two cells wide models, see {@link #loadGeoBoxesNorth(String)}), then
 * clipped to a single cell and rotated to the block's facing.
 */
public final class GeoVoxelShapeLoader {

    /**
     * Machine ids authored spanning two cells with the controller on the right
     * cell. Their north-facing boxes are shifted 8 model units so the
     * controller cell lines up.
     */
    public static final Set<String> TWO_WIDE_RIGHT_SHIFTED = Set.of(
            "alloy_mixer",
            "anchor_core",
            "distillation_alembic",
            "magma_boiler",
            "ore_washer",
            "quenching_bath",
            "steam_crafter",
            "steam_crusher",
            "steam_drone_port",
            "steam_furnace",
            "steam_roller",
            "steam_saw",
            "subterranean_relay");

    /** Axis-aligned box in block pixels (16 pixels per block). */
    public record BoxPx(double x0, double y0, double z0, double x1, double y1, double z1) {
    }

    private static final ConcurrentHashMap<String, Optional<List<BoxPx>>> GEO_BOXES =
            new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, List<BoxPx>> BLOCK_MODEL_BOXES =
            new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, VoxelShape> GEO_SHAPES =
            new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, VoxelShape> BLOCK_MODEL_SHAPES =
            new ConcurrentHashMap<>();

    private GeoVoxelShapeLoader() {
    }

    // ------------------------------------------------------------------
    // Pure box math (no Minecraft bootstrap required)
    // ------------------------------------------------------------------

    /**
     * Loads every cube of {@code /assets/molta/geo/<machineId>.geo.json} as
     * north-facing block-pixel boxes. Returns an empty list when the file
     * cannot be read or contains no usable cubes.
     */
    public static List<BoxPx> loadGeoBoxesNorth(String machineId) {
        return geoBoxesCached(machineId).orElse(List.of());
    }

    /**
     * Loads geo boxes with per-bone origin offsets applied in Bedrock
     * coordinates before conversion to block pixels. {@code shiftRight} is
     * decided by {@link #TWO_WIDE_RIGHT_SHIFTED} from the machine id, so
     * {@code heavy_blast_door} (not in the set) keeps
     * {@code shiftRight == 0.0}. Returns an empty list when the model cannot
     * be read.
     */
    public static List<BoxPx> loadGeoBoxesNorth(String machineId, Map<String, double[]> boneOffsets) {
        if (boneOffsets == null || boneOffsets.isEmpty()) {
            return loadGeoBoxesNorth(machineId);
        }
        StringBuilder key = new StringBuilder(machineId).append("#offsets:");
        for (Map.Entry<String, double[]> entry : new TreeMap<>(boneOffsets).entrySet()) {
            key.append(entry.getKey()).append('=').append(Arrays.toString(entry.getValue())).append(';');
        }
        return GEO_BOXES.computeIfAbsent(key.toString(),
                ignored -> loadGeoBoxesNorthUncached(machineId, boneOffsets)).orElse(List.of());
    }

    private static Optional<List<BoxPx>> geoBoxesCached(String machineId) {
        return GEO_BOXES.computeIfAbsent(machineId,
                id -> loadGeoBoxesNorthUncached(id, Map.of()));
    }

    private static Optional<List<BoxPx>> loadGeoBoxesNorthUncached(String machineId,
            Map<String, double[]> boneOffsets) {
        JsonObject root = readJson("/assets/molta/geo/" + machineId + ".geo.json");
        if (root == null || !root.has("minecraft:geometry")) {
            return Optional.empty();
        }
        JsonArray geometry = root.getAsJsonArray("minecraft:geometry");
        if (geometry == null || geometry.isEmpty() || !geometry.get(0).isJsonObject()) {
            return Optional.empty();
        }
        JsonObject first = geometry.get(0).getAsJsonObject();
        if (!first.has("bones") || !first.get("bones").isJsonArray()) {
            return Optional.empty();
        }

        record Cube(double ox, double oy, double oz, double sx, double sy, double sz) {
        }
        List<Cube> cubes = new ArrayList<>();
        double minOx = Double.POSITIVE_INFINITY;
        for (JsonElement boneElement : first.getAsJsonArray("bones")) {
            if (!boneElement.isJsonObject()) {
                continue;
            }
            JsonObject bone = boneElement.getAsJsonObject();
            String boneName = bone.has("name") && bone.get("name").isJsonPrimitive()
                    ? bone.get("name").getAsString() : "";
            // Dynamic visual-only aircraft/docked-robot bones must not become static block collision.
            if (boneName.startsWith("drone_") || boneName.startsWith("docked_bot")) {
                continue;
            }
            double[] offset = boneOffsets == null ? null : boneOffsets.get(boneName);
            double dx = offset != null && offset.length >= 3 ? offset[0] : 0.0;
            double dy = offset != null && offset.length >= 3 ? offset[1] : 0.0;
            double dz = offset != null && offset.length >= 3 ? offset[2] : 0.0;
            if (!bone.has("cubes") || !bone.get("cubes").isJsonArray()) {
                continue;
            }
            for (JsonElement cubeElement : bone.getAsJsonArray("cubes")) {
                if (!cubeElement.isJsonObject()) {
                    continue;
                }
                JsonObject cube = cubeElement.getAsJsonObject();
                double[] origin = readVec3(cube, "origin");
                double[] size = readVec3(cube, "size");
                if (origin == null || size == null) {
                    continue;
                }
                if (size[0] <= 0.0 || size[1] <= 0.0 || size[2] <= 0.0) {
                    continue;
                }
                cubes.add(new Cube(origin[0] + dx, origin[1] + dy, origin[2] + dz,
                        size[0], size[1], size[2]));
                minOx = Math.min(minOx, origin[0]);
            }
        }
        if (cubes.isEmpty()) {
            return Optional.empty();
        }

        // Two cells wide models are authored spanning two cells with the
        // controller on the right cell; shift them back by half a model
        // block (8 model units) so the controller cell lines up. Only the
        // known two-wide machines are shifted, so 1x1 and 1x2 models that
        // happen to use negative origins are left untouched.
        double shiftRight = TWO_WIDE_RIGHT_SHIFTED.contains(machineId) ? 8.0 : 0.0;

        List<BoxPx> boxes = new ArrayList<>(cubes.size());
        for (Cube cube : cubes) {
            boxes.add(new BoxPx(
                    8.0 - (cube.ox() + cube.sx()) + shiftRight,
                    cube.oy(),
                    8.0 + cube.oz(),
                    8.0 - cube.ox() + shiftRight,
                    cube.oy() + cube.sy(),
                    8.0 + cube.oz() + cube.sz()));
        }
        return Optional.of(List.copyOf(boxes));
    }

    /**
     * Clips north-facing boxes to the cell at local offset
     * {@code (right, up, back)} and translates the survivors into that
     * cell's local {@code [0..16]} range. Boxes thinner than {@code 0.01}
     * on any axis are dropped.
     */
    public static List<BoxPx> clipToCell(List<BoxPx> northBoxes, int right, int up, int back) {
        double minX = right * 16.0;
        double minY = up * 16.0;
        double minZ = back * 16.0;
        double maxX = minX + 16.0;
        double maxY = minY + 16.0;
        double maxZ = minZ + 16.0;
        List<BoxPx> result = new ArrayList<>();
        for (BoxPx box : northBoxes) {
            double x0 = Math.max(box.x0(), minX);
            double y0 = Math.max(box.y0(), minY);
            double z0 = Math.max(box.z0(), minZ);
            double x1 = Math.min(box.x1(), maxX);
            double y1 = Math.min(box.y1(), maxY);
            double z1 = Math.min(box.z1(), maxZ);
            if (x1 - x0 > 0.01 && y1 - y0 > 0.01 && z1 - z0 > 0.01) {
                result.add(new BoxPx(x0 - minX, y0 - minY, z0 - minZ,
                        x1 - minX, y1 - minY, z1 - minZ));
            }
        }
        return List.copyOf(result);
    }

    /**
     * Loads the {@code elements} of
     * {@code /assets/molta/models/block/<modelName>.json} as block-pixel
     * boxes. Returns an empty list when the file cannot be read.
     */
    public static List<BoxPx> loadBlockModelBoxes(String modelName) {
        return BLOCK_MODEL_BOXES.computeIfAbsent(modelName, GeoVoxelShapeLoader::loadBlockModelBoxesUncached);
    }

    private static List<BoxPx> loadBlockModelBoxesUncached(String modelName) {
        JsonObject root = readJson("/assets/molta/models/block/" + modelName + ".json");
        if (root == null || !root.has("elements") || !root.get("elements").isJsonArray()) {
            return List.of();
        }
        List<BoxPx> boxes = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray("elements")) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();
            double[] from = readVec3(obj, "from");
            double[] to = readVec3(obj, "to");
            if (from == null || to == null) {
                continue;
            }
            boxes.add(new BoxPx(from[0], from[1], from[2], to[0], to[1], to[2]));
        }
        return List.copyOf(boxes);
    }

    /**
     * Rotates a box around the block centre by {@code yRotDeg} degrees
     * (normalised to {@code 0/90/180/270}). Positive angles turn clockwise
     * seen from above, matching {@code Direction} yaw steps eastward.
     */
    public static BoxPx rotateCW(BoxPx b, int yRotDeg) {
        int rot = ((yRotDeg % 360) + 360) % 360;
        return switch (rot) {
            case 90 -> new BoxPx(16.0 - b.z1(), b.y0(), b.x0(), 16.0 - b.z0(), b.y1(), b.x1());
            case 180 -> new BoxPx(16.0 - b.x1(), b.y0(), 16.0 - b.z1(),
                    16.0 - b.x0(), b.y1(), 16.0 - b.z0());
            case 270 -> new BoxPx(b.z0(), b.y0(), 16.0 - b.x1(), b.z1(), b.y1(), 16.0 - b.x0());
            default -> new BoxPx(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1());
        };
    }

    /**
     * Pure-Java pitch rotation around the block centre {@code (8, 8, 8)}:
     * {@code +90} matches {@link Direction#UP} ({@code Axis.XP +90}),
     * {@code -90} matches {@link Direction#DOWN} ({@code Axis.XP -90}),
     * and any other angle returns {@code b}.
     */
    public static BoxPx rotatePitchDeg(BoxPx b, int xRotDeg) {
        if (xRotDeg == 90) {
            return new BoxPx(b.x0(), 16.0 - b.z1(), b.y0(), b.x1(), 16.0 - b.z0(), b.y1());
        }
        if (xRotDeg == -90) {
            return new BoxPx(b.x0(), b.z0(), 16.0 - b.y1(), b.x1(), b.z1(), 16.0 - b.y0());
        }
        return b;
    }

    /**
     * Pitches a box around the block centre {@code (8, 8, 8)} for vertical
     * facings, matching {@code SteamBreakerRenderer}. {@link Direction#UP}
     * applies {@code Axis.XP +90} degrees, {@link Direction#DOWN} applies
     * {@code Axis.XP -90} degrees, and horizontal facings return {@code b}.
     */
    public static BoxPx rotatePitch(BoxPx b, Direction facing) {
        if (facing == Direction.UP) {
            return rotatePitchDeg(b, 90);
        }
        if (facing == Direction.DOWN) {
            return rotatePitchDeg(b, -90);
        }
        return b;
    }

    /** Y rotation matching the geo model convention for a horizontal facing. */
    public static int facingToGeoYRot(Direction facing) {
        if (facing == null) {
            return 0;
        }
        return switch (facing) {
            case NORTH -> 0;
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------
    // VoxelShape cache API
    // ------------------------------------------------------------------

    /** Shape of a machine's controller cell {@code (0, 0, 0)}. */
    public static VoxelShape geoControllerShape(String machineId, Direction facing) {
        return geoCellShape(machineId, facing, 0, 0, 0);
    }

    /**
     * Six-way controller shape: horizontal facings use
     * {@link #geoControllerShape(String, Direction)} and {@code UP}/{@code DOWN}
     * pitch the north-facing controller boxes with
     * {@link #rotatePitch(BoxPx, Direction)}.
     */
    public static VoxelShape geoControllerShape6Way(String machineId, Direction facing) {
        if (facing != Direction.UP && facing != Direction.DOWN) {
            return geoControllerShape(machineId, facing);
        }
        String key = machineId + "|6way|" + facing.getName();
        return GEO_SHAPES.computeIfAbsent(key, ignored -> {
            Optional<List<BoxPx>> loaded = geoBoxesCached(machineId);
            if (loaded.isEmpty()) {
                return Shapes.block();
            }
            List<BoxPx> clipped = clipToCell(loaded.get(), 0, 0, 0);
            if (clipped.isEmpty()) {
                return Shapes.empty();
            }
            VoxelShape shape = Shapes.empty();
            for (BoxPx box : clipped) {
                BoxPx rotated = rotatePitch(box, facing);
                shape = Shapes.joinUnoptimized(shape,
                        Block.box(rotated.x0(), rotated.y0(), rotated.z0(),
                                rotated.x1(), rotated.y1(), rotated.z1()),
                        BooleanOp.OR);
            }
            return shape.optimize();
        });
    }

    /**
     * Shape of one cell of a geo machine. The cell's boxes are clipped in
     * north orientation, rotated to {@code facing} and unioned. A cell the
     * model does not occupy is {@link Shapes#empty()}; only a controller
     * cell whose model file failed to load falls back to a full block.
     */
    public static VoxelShape geoCellShape(String machineId, Direction facing, int right, int up, int back) {
        String facingName = facing == null ? "north" : facing.getName();
        String key = machineId + "|" + facingName + "|" + right + "," + up + "," + back;
        return GEO_SHAPES.computeIfAbsent(key, ignored -> {
            Optional<List<BoxPx>> loaded = geoBoxesCached(machineId);
            boolean controller = right == 0 && up == 0 && back == 0;
            if (loaded.isEmpty()) {
                return controller ? Shapes.block() : Shapes.empty();
            }
            List<BoxPx> clipped = clipToCell(loaded.get(), right, up, back);
            if (clipped.isEmpty()) {
                return Shapes.empty();
            }
            int rot = facingToGeoYRot(facing);
            VoxelShape shape = Shapes.empty();
            for (BoxPx box : clipped) {
                BoxPx rotated = rotateCW(box, rot);
                shape = Shapes.joinUnoptimized(shape,
                        Block.box(rotated.x0(), rotated.y0(), rotated.z0(),
                                rotated.x1(), rotated.y1(), rotated.z1()),
                        BooleanOp.OR);
            }
            return shape.optimize();
        });
    }

    /**
     * Shape of one cell of a geo machine variant (for example the open pose
     * of a sliding door, where bones are displaced by {@code boneOffsets}).
     * Cached under {@code machineId + "#" + variantKey + "|" + facing + "|" + cell}.
     * An empty clip result is {@link Shapes#empty()} even on the controller
     * cell; {@link Shapes#block()} is only the fallback when the geo JSON
     * failed to load on the controller cell.
     */
    public static VoxelShape geoCellShape(String machineId, String variantKey,
            Map<String, double[]> boneOffsets, Direction facing, int right, int up, int back) {
        String facingName = facing == null ? "north" : facing.getName();
        String key = machineId + "#" + variantKey + "|" + facingName + "|" + right + "," + up + "," + back;
        return GEO_SHAPES.computeIfAbsent(key, ignored -> {
            Optional<List<BoxPx>> loaded;
            if (boneOffsets == null || boneOffsets.isEmpty()) {
                loaded = geoBoxesCached(machineId);
            } else {
                List<BoxPx> boxes = loadGeoBoxesNorth(machineId, boneOffsets);
                loaded = boxes.isEmpty() ? Optional.empty() : Optional.of(boxes);
            }
            boolean controller = right == 0 && up == 0 && back == 0;
            if (loaded.isEmpty()) {
                return controller ? Shapes.block() : Shapes.empty();
            }
            List<BoxPx> clipped = clipToCell(loaded.get(), right, up, back);
            if (clipped.isEmpty()) {
                return Shapes.empty();
            }
            int rot = facingToGeoYRot(facing);
            VoxelShape shape = Shapes.empty();
            for (BoxPx box : clipped) {
                BoxPx rotated = rotateCW(box, rot);
                shape = Shapes.joinUnoptimized(shape,
                        Block.box(rotated.x0(), rotated.y0(), rotated.z0(),
                                rotated.x1(), rotated.y1(), rotated.z1()),
                        BooleanOp.OR);
            }
            return shape.optimize();
        });
    }

    /**
     * Rotates a box around the controller-cell centre {@code (8, *, 8)} by
     * {@code yRotDeg} degrees without clipping, so a whole machine spanning
     * several cells rotates as one piece. The {@code 16 -} terms are the
     * same centre-relative mirror {@link #rotateCW(BoxPx, int)} applies
     * inside one cell; applied to unclipped coordinates it rotates the
     * full model around that centre. Boxes are assumed normalised
     * ({@code x0 <= x1}, {@code z0 <= z1}).
     */
    public static BoxPx rotateFullCW(BoxPx b, int yRotDeg) {
        int rot = ((yRotDeg % 360) + 360) % 360;
        BoxPx singleCell = rotateCW(b, rot);
        assert singleCell.x0() <= singleCell.x1() && singleCell.z0() <= singleCell.z1()
                : "rotateFullCW must keep boxes normalised";
        return singleCell;
    }

    /**
     * Whole-machine shape from every cube of the geo model, rotated to
     * {@code facing} around the controller cell and anchored at the
     * controller position. Unlike {@link #geoCellShape} nothing is clipped
     * to one cell, so the result may extend beyond {@code [0..16]}.
     * Empty when the model file failed to load.
     */
    public static VoxelShape geoFullMachineShape(String machineId, Direction facing) {
        return geoFullMachineShape(machineId, null, null, facing);
    }

    /** Whole-machine shape with per-bone origin offsets (variant pose of a full machine). */
    public static VoxelShape geoFullMachineShape(String machineId, String variantKey,
            Map<String, double[]> boneOffsets, Direction facing) {
        String facingName = facing == null ? "north" : facing.getName();
        String offsetKey = "";
        if (boneOffsets != null && !boneOffsets.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, double[]> entry : new TreeMap<>(boneOffsets).entrySet()) {
                sb.append(entry.getKey()).append('=').append(Arrays.toString(entry.getValue())).append(';');
            }
            offsetKey = sb.toString();
        }
        String key = machineId + "#full" + (variantKey == null ? "" : "#" + variantKey)
                + "|" + offsetKey + "|" + facingName;
        return GEO_SHAPES.computeIfAbsent(key, ignored -> {
            List<BoxPx> boxes = boneOffsets == null || boneOffsets.isEmpty()
                    ? loadGeoBoxesNorth(machineId)
                    : loadGeoBoxesNorth(machineId, boneOffsets);
            if (boxes.isEmpty()) {
                return Shapes.empty();
            }
            int rot = facingToGeoYRot(facing);
            VoxelShape shape = Shapes.empty();
            for (BoxPx box : boxes) {
                BoxPx rotated = rotateFullCW(box, rot);
                shape = Shapes.joinUnoptimized(shape,
                        Block.box(rotated.x0(), rotated.y0(), rotated.z0(),
                                rotated.x1(), rotated.y1(), rotated.z1()),
                        BooleanOp.OR);
            }
            return shape.optimize();
        });
    }

    /**
     * Shape of a plain block model rotated by {@code yRotDeg} degrees.
     * Falls back to a full block when the model has no elements.
     */
    public static VoxelShape blockModelShape(String modelName, int yRotDeg) {
        int rot = ((yRotDeg % 360) + 360) % 360;
        String key = modelName + "|" + rot;
        return BLOCK_MODEL_SHAPES.computeIfAbsent(key, ignored -> {
            List<BoxPx> boxes = loadBlockModelBoxes(modelName);
            if (boxes.isEmpty()) {
                return Shapes.block();
            }
            VoxelShape shape = Shapes.empty();
            for (BoxPx box : boxes) {
                BoxPx rotated = rotateCW(box, rot);
                shape = Shapes.joinUnoptimized(shape,
                        Block.box(rotated.x0(), rotated.y0(), rotated.z0(),
                                rotated.x1(), rotated.y1(), rotated.z1()),
                        BooleanOp.OR);
            }
            return shape.optimize();
        });
    }

    // ------------------------------------------------------------------
    // JSON helpers
    // ------------------------------------------------------------------

    private static JsonObject readJson(String classpathPath) {
        try (InputStream in = GeoVoxelShapeLoader.class.getResourceAsStream(classpathPath)) {
            if (in == null) {
                return null;
            }
            JsonElement parsed = JsonParser.parseReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static double[] readVec3(JsonObject obj, String member) {
        if (!obj.has(member) || !obj.get(member).isJsonArray()) {
            return null;
        }
        JsonArray array = obj.getAsJsonArray(member);
        if (array.size() < 3) {
            return null;
        }
        try {
            return new double[]{
                    array.get(0).getAsDouble(),
                    array.get(1).getAsDouble(),
                    array.get(2).getAsDouble()};
        } catch (Exception e) {
            return null;
        }
    }
}
