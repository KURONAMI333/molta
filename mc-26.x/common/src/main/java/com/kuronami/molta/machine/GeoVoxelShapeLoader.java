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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
            "steam_digester",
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

    private record GeoCube(double ox, double oy, double oz, double sx, double sy, double sz,
            double[] rotation, double[] pivot, List<AxisRotation> boneTransforms) {
    }

    /** Rotations at or below this many degrees are treated as zero. */
    private static final double ROT_EPS = 1e-4;
    /** Bone name tokens that identify the static body of a machine and are never excluded. */
    private static final Set<String> FOUNDATION_BONE_TOKENS = Set.of(
            "root", "body", "base", "frame", "housing", "chassis");
    /** Animation name suffixes that represent a running/looping machine state. */
    private static final Set<String> LOOP_ANIMATION_SUFFIXES = Set.of(
            "idle", "idle_empty", "active", "work", "working", "run", "spin", "overclock");
    /** Rotated cubes longer than this many pixels are sliced along their long axis. */
    private static final double SLICE_THRESHOLD_PX = 6.0;
    /** Target thickness of one slice along a rotated cube's long axis. */
    private static final double SLICE_LENGTH_PX = 4.0;
    private static final int MAX_SLICES = 8;

    /**
     * One GeckoLib-style axis rotation around a pivot in X-mirrored model
     * space: {@code Rz * Ry * Rx * (p - piv) + piv} with angles already
     * converted from Bedrock degrees to radians.
     */
    public record AxisRotation(double rx, double ry, double rz,
            double pivotX, double pivotY, double pivotZ) {

        /**
         * Builds a transform from Bedrock cube or bone {@code rotation}
         * (degrees) and {@code pivot} (Bedrock coordinates, null for origin),
         * matching GeckoLib's {@code BakedModelFactory} /
         * {@code RenderUtil.rotateMatrixAroundCube} sign convention.
         */
        public static AxisRotation fromBedrockDegrees(double[] rotationDeg, double[] pivot) {
            double px = pivot != null ? -pivot[0] : 0.0;
            double py = pivot != null ? pivot[1] : 0.0;
            double pz = pivot != null ? pivot[2] : 0.0;
            return new AxisRotation(
                    Math.toRadians(-rotationDeg[0]),
                    Math.toRadians(-rotationDeg[1]),
                    Math.toRadians(rotationDeg[2]),
                    px, py, pz);
        }

        public double[] apply(double x, double y, double z) {
            double vx = x - pivotX;
            double vy = y - pivotY;
            double vz = z - pivotZ;
            if (rx != 0.0) {
                double c = Math.cos(rx);
                double s = Math.sin(rx);
                double ny = vy * c - vz * s;
                double nz = vy * s + vz * c;
                vy = ny;
                vz = nz;
            }
            if (ry != 0.0) {
                double c = Math.cos(ry);
                double s = Math.sin(ry);
                double nx = vx * c + vz * s;
                double nz = -vx * s + vz * c;
                vx = nx;
                vz = nz;
            }
            if (rz != 0.0) {
                double c = Math.cos(rz);
                double s = Math.sin(rz);
                double nx = vx * c - vy * s;
                double ny = vx * s + vy * c;
                vx = nx;
                vy = ny;
            }
            return new double[]{vx + pivotX, vy + pivotY, vz + pivotZ};
        }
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
     * Loads every cube of {@code /assets/molta/geckolib/models/<machineId>.geo.json} as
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
        JsonObject root = readJson("/assets/molta/geckolib/models/" + machineId + ".geo.json");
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

        Map<String, JsonObject> bonesByName = new HashMap<>();
        for (JsonElement boneElement : first.getAsJsonArray("bones")) {
            if (boneElement.isJsonObject()) {
                JsonObject bone = boneElement.getAsJsonObject();
                if (bone.has("name") && bone.get("name").isJsonPrimitive()) {
                    bonesByName.put(bone.get("name").getAsString(), bone);
                }
            }
        }
        JsonObject animationRoot = readAnimation(machineId);
        Set<String> staticBones = animationRoot == null
                ? null : resolveStaticBoneNames(root, animationRoot);
        List<GeoCube> cubes = collectGeoCubes(first, bonesByName, boneOffsets, staticBones);
        if (cubes.isEmpty() && staticBones != null) {
            // Safety valve: never produce an empty shape because every cube sat on a
            // movable bone; fall back to every bone's cubes instead.
            cubes = collectGeoCubes(first, bonesByName, boneOffsets, null);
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
        for (GeoCube cube : cubes) {
            boxes.addAll(cubeBoxesNorth(cube.ox(), cube.oy(), cube.oz(),
                    cube.sx(), cube.sy(), cube.sz(),
                    cube.rotation(), cube.pivot(), cube.boneTransforms(), shiftRight));
        }
        return Optional.of(List.copyOf(boxes));
    }

    private static List<GeoCube> collectGeoCubes(JsonObject geometry, Map<String, JsonObject> bonesByName,
            Map<String, double[]> boneOffsets, Set<String> includedBones) {
        Map<String, List<AxisRotation>> boneTransformCache = new HashMap<>();
        List<GeoCube> cubes = new ArrayList<>();
        for (JsonElement boneElement : geometry.getAsJsonArray("bones")) {
            if (!boneElement.isJsonObject()) {
                continue;
            }
            JsonObject bone = boneElement.getAsJsonObject();
            String boneName = bone.has("name") && bone.get("name").isJsonPrimitive()
                    ? bone.get("name").getAsString() : "";
            // Dynamic visual-only aircraft/docked-robot/gyroscope bones must not become static block collision.
            if (boneName.startsWith("drone_") || boneName.startsWith("docked_bot")
                    || boneName.startsWith("gyro_")) {
                continue;
            }
            if (includedBones != null && !boneName.isEmpty()
                    && !includedBones.contains(boneName)) {
                continue;
            }
            double[] offset = boneOffsets == null ? null : boneOffsets.get(boneName);
            double dx = offset != null && offset.length >= 3 ? offset[0] : 0.0;
            double dy = offset != null && offset.length >= 3 ? offset[1] : 0.0;
            double dz = offset != null && offset.length >= 3 ? offset[2] : 0.0;
            if (!bone.has("cubes") || !bone.get("cubes").isJsonArray()) {
                continue;
            }
            List<AxisRotation> boneTransforms = resolveBoneTransforms(
                    boneName, bonesByName, boneTransformCache, new HashSet<>());
            double[] bonePivot = readVec3(bone, "pivot");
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
                double[] rotation = readVec3(cube, "rotation");
                double[] pivot = readVec3(cube, "pivot");
                if (pivot == null) {
                    pivot = bonePivot;
                }
                // GeckoLib applies the bone offset to both cube positions and their rotation
                // pivot; keep the pivot in the same shifted frame so rotated cubes stay aligned.
                if (pivot != null && (dx != 0.0 || dy != 0.0 || dz != 0.0)) {
                    pivot = new double[]{pivot[0] + dx, pivot[1] + dy, pivot[2] + dz};
                }
                cubes.add(new GeoCube(origin[0] + dx, origin[1] + dy, origin[2] + dz,
                        size[0], size[1], size[2], rotation, pivot, boneTransforms));
            }
        }
        return cubes;
    }

    private static JsonObject readAnimation(String machineId) {
        JsonObject animation = readJson("/assets/molta/geckolib/animations/" + machineId + ".animation.json");
        if (animation != null) {
            return animation;
        }
        // Multi-cell monument variants share one animation file named after the base id.
        int marker = machineId.lastIndexOf("_h");
        if (marker > 0 && marker + 2 < machineId.length()) {
            boolean digitsOnly = true;
            for (int i = marker + 2; i < machineId.length(); i++) {
                if (!Character.isDigit(machineId.charAt(i))) {
                    digitsOnly = false;
                    break;
                }
            }
            if (digitsOnly) {
                return readJson("/assets/molta/geckolib/animations/"
                        + machineId.substring(0, marker) + ".animation.json");
            }
        }
        return null;
    }

    /**
     * Pure helper: returns bone names that move (non-zero rotation or position
     * keyframe) in a running/looping animation of {@code animationRoot}. A bone
     * is excluded together with all of its descendant bones, unless the bone is
     * a foundation bone (see {@link #FOUNDATION_BONE_TOKENS}). One-shot pose or
     * deploy animations are ignored.
     */
    public static Set<String> movableBones(JsonObject geoRoot, JsonObject animationRoot) {
        if (geoRoot == null || animationRoot == null) {
            return Set.of();
        }
        JsonArray bonesArray = firstGeometryBones(geoRoot);
        if (bonesArray == null) {
            return Set.of();
        }
        Map<String, String> parentByBone = new LinkedHashMap<>();
        for (JsonElement boneElement : bonesArray) {
            if (!boneElement.isJsonObject()) {
                continue;
            }
            JsonObject bone = boneElement.getAsJsonObject();
            String name = boneName(bone);
            if (!name.isEmpty()) {
                parentByBone.put(name, boneParent(bone));
            }
        }
        Map<String, List<String>> children = new HashMap<>();
        for (Map.Entry<String, String> entry : parentByBone.entrySet()) {
            String parent = entry.getValue();
            if (parent != null && parentByBone.containsKey(parent)) {
                children.computeIfAbsent(parent, ignored -> new ArrayList<>()).add(entry.getKey());
            }
        }
        JsonElement animationsElement = animationRoot.get("animations");
        if (animationsElement == null || !animationsElement.isJsonObject()) {
            return Set.of();
        }
        Set<String> animated = new LinkedHashSet<>();
        for (Map.Entry<String, JsonElement> animationEntry
                : animationsElement.getAsJsonObject().entrySet()) {
            if (!isLoopAnimationName(animationEntry.getKey())
                    || !animationEntry.getValue().isJsonObject()) {
                continue;
            }
            JsonElement animationBones = animationEntry.getValue().getAsJsonObject().get("bones");
            if (animationBones == null || !animationBones.isJsonObject()) {
                continue;
            }
            for (Map.Entry<String, JsonElement> boneEntry
                    : animationBones.getAsJsonObject().entrySet()) {
                if (!boneEntry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject channels = boneEntry.getValue().getAsJsonObject();
                if (hasNonZeroKeyframes(channels.get("rotation"))
                        || hasNonZeroKeyframes(channels.get("position"))) {
                    animated.add(boneEntry.getKey());
                }
            }
        }
        Set<String> excluded = new LinkedHashSet<>();
        for (String name : animated) {
            if (!parentByBone.containsKey(name) || isFoundationBone(name)) {
                continue;
            }
            addBoneSubtree(name, children, excluded);
        }
        return Set.copyOf(excluded);
    }

    /**
     * Pure helper: returns the bones with cubes that make up the static shape.
     * Movable bones are removed; if that would remove every bone with cubes,
     * all original bones are returned instead (never an empty selection).
     */
    public static Set<String> resolveStaticBoneNames(JsonObject geoRoot, JsonObject animationRoot) {
        if (geoRoot == null) {
            return Set.of();
        }
        JsonArray bonesArray = firstGeometryBones(geoRoot);
        if (bonesArray == null) {
            return Set.of();
        }
        Set<String> bonesWithCubes = new LinkedHashSet<>();
        for (JsonElement boneElement : bonesArray) {
            if (!boneElement.isJsonObject()) {
                continue;
            }
            JsonObject bone = boneElement.getAsJsonObject();
            if (!bone.has("cubes") || !bone.get("cubes").isJsonArray()
                    || bone.getAsJsonArray("cubes").isEmpty()) {
                continue;
            }
            String name = boneName(bone);
            if (!name.isEmpty()) {
                bonesWithCubes.add(name);
            }
        }
        if (bonesWithCubes.isEmpty()) {
            return Set.of();
        }
        Set<String> kept = new LinkedHashSet<>(bonesWithCubes);
        kept.removeAll(movableBones(geoRoot, animationRoot));
        if (kept.isEmpty()) {
            return Set.copyOf(bonesWithCubes);
        }
        return Set.copyOf(kept);
    }

    private static JsonArray firstGeometryBones(JsonObject geoRoot) {
        if (!geoRoot.has("minecraft:geometry") || !geoRoot.get("minecraft:geometry").isJsonArray()) {
            return null;
        }
        JsonArray geometry = geoRoot.getAsJsonArray("minecraft:geometry");
        if (geometry.isEmpty() || !geometry.get(0).isJsonObject()) {
            return null;
        }
        JsonObject first = geometry.get(0).getAsJsonObject();
        if (!first.has("bones") || !first.get("bones").isJsonArray()) {
            return null;
        }
        return first.getAsJsonArray("bones");
    }

    private static String boneName(JsonObject bone) {
        return bone.has("name") && bone.get("name").isJsonPrimitive()
                ? bone.get("name").getAsString() : "";
    }

    private static String boneParent(JsonObject bone) {
        return bone.has("parent") && bone.get("parent").isJsonPrimitive()
                ? bone.get("parent").getAsString() : null;
    }

    private static boolean isLoopAnimationName(String animationName) {
        if (animationName == null) {
            return false;
        }
        int dot = animationName.lastIndexOf('.');
        String suffix = (dot >= 0 ? animationName.substring(dot + 1) : animationName)
                .toLowerCase(Locale.ROOT);
        return LOOP_ANIMATION_SUFFIXES.contains(suffix);
    }

    private static boolean isFoundationBone(String boneName) {
        for (String token : boneName.toLowerCase(Locale.ROOT).split("_")) {
            if (FOUNDATION_BONE_TOKENS.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static void addBoneSubtree(String boneName, Map<String, List<String>> children,
            Set<String> out) {
        if (!out.add(boneName)) {
            return;
        }
        List<String> childList = children.get(boneName);
        if (childList == null) {
            return;
        }
        for (String child : childList) {
            addBoneSubtree(child, children, out);
        }
    }

    private static boolean hasNonZeroKeyframes(JsonElement channel) {
        if (channel == null || channel.isJsonNull()) {
            return false;
        }
        if (channel.isJsonArray()) {
            for (JsonElement component : channel.getAsJsonArray()) {
                if (component.isJsonPrimitive() && component.getAsJsonPrimitive().isNumber()
                        && Math.abs(component.getAsDouble()) > ROT_EPS) {
                    return true;
                }
            }
            return false;
        }
        if (!channel.isJsonObject()) {
            return false;
        }
        JsonObject object = channel.getAsJsonObject();
        for (String key : List.of("pre", "post", "vector", "value")) {
            if (object.has(key) && hasNonZeroKeyframes(object.get(key))) {
                return true;
            }
        }
        for (String axis : List.of("x", "y", "z")) {
            JsonElement component = object.get(axis);
            if (component != null && component.isJsonPrimitive()
                    && component.getAsJsonPrimitive().isNumber()
                    && Math.abs(component.getAsDouble()) > ROT_EPS) {
                return true;
            }
        }
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            String key = entry.getKey();
            if (key.equals("pre") || key.equals("post") || key.equals("vector")
                    || key.equals("value") || key.equals("x") || key.equals("y")
                    || key.equals("z") || key.equals("lerp_mode")) {
                continue;
            }
            if (hasNonZeroKeyframes(entry.getValue())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves the static rotation transforms of {@code boneName} and all of
     * its ancestor bones (own bone first, outermost parent last), matching
     * GeckoLib's nested bone pose stacks. Bones without a static rotation
     * contribute nothing.
     */
    private static List<AxisRotation> resolveBoneTransforms(String boneName,
            Map<String, JsonObject> bonesByName,
            Map<String, List<AxisRotation>> cache, Set<String> visiting) {
        if (boneName == null || boneName.isEmpty()) {
            return List.of();
        }
        List<AxisRotation> cached = cache.get(boneName);
        if (cached != null) {
            return cached;
        }
        JsonObject bone = bonesByName.get(boneName);
        if (bone == null || !visiting.add(boneName)) {
            return List.of();
        }
        List<AxisRotation> transforms = new ArrayList<>();
        AxisRotation own = readBoneRotation(bone);
        if (own != null) {
            transforms.add(own);
        }
        String parentName = bone.has("parent") && bone.get("parent").isJsonPrimitive()
                ? bone.get("parent").getAsString() : null;
        if (parentName != null && !parentName.isEmpty()) {
            transforms.addAll(resolveBoneTransforms(parentName, bonesByName, cache, visiting));
        }
        visiting.remove(boneName);
        List<AxisRotation> result = List.copyOf(transforms);
        cache.put(boneName, result);
        return result;
    }

    /** Static rotation of one bone, or {@code null} when it has none. */
    private static AxisRotation readBoneRotation(JsonObject bone) {
        double[] rotation = readVec3(bone, "rotation");
        if (isZeroRotation(rotation)) {
            return null;
        }
        return AxisRotation.fromBedrockDegrees(rotation, readVec3(bone, "pivot"));
    }

    private static boolean isZeroRotation(double[] rotationDeg) {
        return rotationDeg == null
                || (Math.abs(rotationDeg[0]) < ROT_EPS && Math.abs(rotationDeg[1]) < ROT_EPS
                        && Math.abs(rotationDeg[2]) < ROT_EPS);
    }

    /**
     * Converts one geo cube (origin already moved by any bone offset, in
     * Bedrock coordinates) into north-facing block-pixel boxes, applying the
     * cube's own {@code rotation}/{@code pivot} and any accumulated ancestor
     * bone rotations with GeckoLib's sign convention. Unrotated cubes stay a
     * single box; rotated cubes longer than {@link #SLICE_THRESHOLD_PX} on
     * their longest axis are approximated by tight per-slice AABBs.
     */
    public static List<BoxPx> cubeBoxesNorth(double ox, double oy, double oz,
            double sx, double sy, double sz, double[] rotationDeg, double[] pivot,
            double shiftRight) {
        return cubeBoxesNorth(ox, oy, oz, sx, sy, sz, rotationDeg, pivot,
                List.of(), shiftRight);
    }

    private static List<BoxPx> cubeBoxesNorth(double ox, double oy, double oz,
            double sx, double sy, double sz, double[] rotationDeg, double[] pivot,
            List<AxisRotation> boneTransforms, double shiftRight) {
        List<AxisRotation> transforms = new ArrayList<>();
        if (!isZeroRotation(rotationDeg)) {
            transforms.add(AxisRotation.fromBedrockDegrees(rotationDeg, pivot));
        }
        if (boneTransforms != null) {
            transforms.addAll(boneTransforms);
        }
        if (transforms.isEmpty()) {
            return List.of(new BoxPx(
                    8.0 - (ox + sx) + shiftRight,
                    oy,
                    8.0 + oz,
                    8.0 - ox + shiftRight,
                    oy + sy,
                    8.0 + oz + sz));
        }
        // GeckoLib model space: x mirrored, 16 model units per block.
        double[] lo = {-(ox + sx), oy, oz};
        double[] hi = {-ox, oy + sy, oz + sz};
        if (isPureYRotation(transforms)) {
            return pureYRotatedBoxesNorth(lo, hi, transforms, shiftRight);
        }
        double[] size = {sx, sy, sz};
        int longestAxis = 0;
        for (int axis = 1; axis < 3; axis++) {
            if (size[axis] > size[longestAxis]) {
                longestAxis = axis;
            }
        }
        double longest = size[longestAxis];
        int slices = longest > SLICE_THRESHOLD_PX
                ? Math.max(1, Math.min(MAX_SLICES, (int) Math.ceil(longest / SLICE_LENGTH_PX)))
                : 1;
        double span = hi[longestAxis] - lo[longestAxis];
        List<BoxPx> boxes = new ArrayList<>(slices);
        for (int slice = 0; slice < slices; slice++) {
            double axisLo = lo[longestAxis] + span * slice / slices;
            double axisHi = lo[longestAxis] + span * (slice + 1) / slices;
            double minX = Double.POSITIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double minZ = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;
            double maxZ = Double.NEGATIVE_INFINITY;
            for (int corner = 0; corner < 8; corner++) {
                double mx = (corner & 1) == 0 ? lo[0] : hi[0];
                double my = (corner & 2) == 0 ? lo[1] : hi[1];
                double mz = (corner & 4) == 0 ? lo[2] : hi[2];
                if (longestAxis == 0) {
                    mx = (corner & 1) == 0 ? axisLo : axisHi;
                } else if (longestAxis == 1) {
                    my = (corner & 2) == 0 ? axisLo : axisHi;
                } else {
                    mz = (corner & 4) == 0 ? axisLo : axisHi;
                }
                double[] p = {mx, my, mz};
                for (AxisRotation transform : transforms) {
                    p = transform.apply(p[0], p[1], p[2]);
                }
                double bx = 8.0 + p[0] + shiftRight;
                double by = p[1];
                double bz = 8.0 + p[2];
                minX = Math.min(minX, bx);
                minY = Math.min(minY, by);
                minZ = Math.min(minZ, bz);
                maxX = Math.max(maxX, bx);
                maxY = Math.max(maxY, by);
                maxZ = Math.max(maxZ, bz);
            }
            boxes.add(new BoxPx(minX, minY, minZ, maxX, maxY, maxZ));
        }
        return List.copyOf(boxes);
    }

    private static boolean isPureYRotation(List<AxisRotation> transforms) {
        for (AxisRotation t : transforms) {
            if (Math.abs(t.rx()) > ROT_EPS || Math.abs(t.rz()) > ROT_EPS) {
                return false;
            }
        }
        return true;
    }

    /**
     * Approximates a cube rotated purely around Y (such as 45-degree octagonal
     * drums, plinths, and cores) by slicing its rotated 2D XZ footprint into
     * tight world-axis strips instead of wrapping the diamond in one bloated
     * axis-aligned square. Preserves the exact Y span without redundant Y
     * slices, and collapses 90-degree multiples back to a single exact box.
     */
    private static List<BoxPx> pureYRotatedBoxesNorth(double[] lo, double[] hi,
            List<AxisRotation> transforms, double shiftRight) {
        double y0 = lo[1];
        double y1 = hi[1];
        double[][] rawCorners = {
                {lo[0], y0, lo[2]},
                {hi[0], y0, lo[2]},
                {hi[0], y0, hi[2]},
                {lo[0], y0, hi[2]}
        };
        double[][] corners = new double[4][2];
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 4; i++) {
            double[] p = rawCorners[i];
            for (AxisRotation transform : transforms) {
                p = transform.apply(p[0], p[1], p[2]);
            }
            double bx = 8.0 + p[0] + shiftRight;
            double bz = 8.0 + p[2];
            corners[i][0] = bx;
            corners[i][1] = bz;
            minX = Math.min(minX, bx);
            maxX = Math.max(maxX, bx);
            minZ = Math.min(minZ, bz);
            maxZ = Math.max(maxZ, bz);
        }
        double totalRy = 0.0;
        for (AxisRotation transform : transforms) {
            totalRy += transform.ry();
        }
        if (Math.abs(Math.sin(2.0 * totalRy)) < ROT_EPS) {
            return List.of(new BoxPx(minX, y0, minZ, maxX, y1, maxZ));
        }
        double spanX = maxX - minX;
        double spanZ = maxZ - minZ;
        boolean sliceX = spanX >= spanZ;
        double primaryLo = sliceX ? minX : minZ;
        double primaryHi = sliceX ? maxX : maxZ;
        double span = primaryHi - primaryLo;
        int strips = span > 3.0 ? Math.max(3, Math.min(12, (int) Math.ceil(span / 2.5))) : 1;
        if (strips == 1) {
            return List.of(new BoxPx(minX, y0, minZ, maxX, y1, maxZ));
        }
        List<BoxPx> boxes = new ArrayList<>(strips);
        for (int i = 0; i < strips; i++) {
            double a0 = primaryLo + span * i / strips;
            double a1 = primaryLo + span * (i + 1) / strips;
            double am = 0.5 * (a0 + a1);
            double secMin = Double.POSITIVE_INFINITY;
            double secMax = Double.NEGATIVE_INFINITY;
            for (int edge = 0; edge < 4; edge++) {
                double[] p0 = corners[edge];
                double[] p1 = corners[(edge + 1) % 4];
                double c0 = sliceX ? p0[0] : p0[1];
                double d0 = sliceX ? p0[1] : p0[0];
                double c1 = sliceX ? p1[0] : p1[1];
                double d1 = sliceX ? p1[1] : p1[0];
                if ((c0 <= am && am <= c1) || (c1 <= am && am <= c0)) {
                    if (Math.abs(c1 - c0) < 1e-9) {
                        secMin = Math.min(secMin, Math.min(d0, d1));
                        secMax = Math.max(secMax, Math.max(d0, d1));
                    } else {
                        double t = (am - c0) / (c1 - c0);
                        double d = d0 + t * (d1 - d0);
                        secMin = Math.min(secMin, d);
                        secMax = Math.max(secMax, d);
                    }
                }
            }
            if (secMax - secMin > 1e-4) {
                if (sliceX) {
                    boxes.add(new BoxPx(a0, y0, secMin, a1, y1, secMax));
                } else {
                    boxes.add(new BoxPx(secMin, y0, a0, secMax, y1, a1));
                }
            }
        }
        return boxes.isEmpty()
                ? List.of(new BoxPx(minX, y0, minZ, maxX, y1, maxZ))
                : List.copyOf(boxes);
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
     * Quantises and unions pixel boxes into one shape. Every coordinate is
     * snapped to a {@code snapPx} grid (keeping at least one grid step on
     * collapsed axes, and optionally clamping into {@code [0..16]}); exact
     * duplicates and boxes fully contained in another box are dropped so the
     * grid union stays small. The remaining boxes are combined through a
     * balanced binary tree of {@link Shapes#joinUnoptimized} with a single
     * {@link VoxelShape#optimize()} at the root, avoiding the direct-product
     * {@code BitSet} blowup of linear unions of hundreds of rotated slices.
     */
    public static VoxelShape unionBoxes(List<BoxPx> boxes, double snapPx, boolean clampToCell) {
        if (boxes == null || boxes.isEmpty()) {
            return Shapes.empty();
        }
        List<BoxPx> snapped = new ArrayList<>(boxes.size());
        Set<BoxPx> seen = new LinkedHashSet<>();
        for (BoxPx box : boxes) {
            if (box == null) {
                continue;
            }
            double[] xs = quantizeAxis(box.x0(), box.x1(), snapPx, clampToCell);
            double[] ys = quantizeAxis(box.y0(), box.y1(), snapPx, clampToCell);
            double[] zs = quantizeAxis(box.z0(), box.z1(), snapPx, clampToCell);
            BoxPx quantised = new BoxPx(xs[0], ys[0], zs[0], xs[1], ys[1], zs[1]);
            if (seen.add(quantised)) {
                snapped.add(quantised);
            }
        }
        if (snapped.isEmpty()) {
            return Shapes.empty();
        }
        List<BoxPx> minimal = new ArrayList<>(snapped.size());
        for (int i = 0; i < snapped.size(); i++) {
            BoxPx b = snapped.get(i);
            boolean contained = false;
            for (int j = 0; j < snapped.size(); j++) {
                if (i == j) {
                    continue;
                }
                BoxPx a = snapped.get(j);
                if (a.x0() <= b.x0() && a.y0() <= b.y0() && a.z0() <= b.z0()
                        && a.x1() >= b.x1() && a.y1() >= b.y1() && a.z1() >= b.z1()) {
                    contained = true;
                    break;
                }
            }
            if (!contained) {
                minimal.add(b);
            }
        }
        if (minimal.isEmpty()) {
            return Shapes.empty();
        }
        List<VoxelShape> level = new ArrayList<>(minimal.size());
        for (BoxPx b : minimal) {
            level.add(Block.box(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1()));
        }
        while (level.size() > 1) {
            List<VoxelShape> next = new ArrayList<>((level.size() + 1) / 2);
            for (int i = 0; i < level.size(); i += 2) {
                if (i + 1 < level.size()) {
                    next.add(Shapes.joinUnoptimized(level.get(i), level.get(i + 1), BooleanOp.OR));
                } else {
                    next.add(level.get(i));
                }
            }
            level = next;
        }
        return level.get(0).optimize();
    }

    private static double[] quantizeAxis(double lo, double hi, double snapPx, boolean clampToCell) {
        double a = Math.min(lo, hi);
        double b = Math.max(lo, hi);
        double q0 = Math.round(a / snapPx) * snapPx;
        double q1 = Math.round(b / snapPx) * snapPx;
        if (q1 <= q0) {
            q0 = Math.floor(a / snapPx) * snapPx;
            q1 = Math.ceil(b / snapPx) * snapPx;
            if (q1 <= q0) {
                q1 = q0 + snapPx;
            }
        }
        if (clampToCell) {
            q0 = Math.max(0.0, Math.min(16.0, q0));
            q1 = Math.max(0.0, Math.min(16.0, q1));
            if (q1 <= q0) {
                if (q1 >= 16.0) {
                    q0 = 16.0 - snapPx;
                    q1 = 16.0;
                } else if (q0 <= 0.0) {
                    q0 = 0.0;
                    q1 = snapPx;
                }
            }
        }
        return new double[]{q0, q1};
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
            List<BoxPx> rotated = new ArrayList<>(clipped.size());
            for (BoxPx box : clipped) {
                rotated.add(rotatePitch(box, facing));
            }
            return unionBoxes(rotated, clipped.size() > 24 ? 1.0 : 0.5, true);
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
            List<BoxPx> rotated = new ArrayList<>(clipped.size());
            for (BoxPx box : clipped) {
                rotated.add(rotateCW(box, rot));
            }
            return unionBoxes(rotated, clipped.size() > 24 ? 1.0 : 0.5, true);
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
            List<BoxPx> rotated = new ArrayList<>(clipped.size());
            for (BoxPx box : clipped) {
                rotated.add(rotateCW(box, rot));
            }
            return unionBoxes(rotated, clipped.size() > 24 ? 1.0 : 0.5, true);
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
            List<BoxPx> rotated = new ArrayList<>(boxes.size());
            for (BoxPx box : boxes) {
                rotated.add(rotateFullCW(box, rot));
            }
            return unionBoxes(rotated, boxes.size() > 120 ? 2.0 : 1.0, false);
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
