package com.kuronami.molta.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuronami.molta.machine.client.render.GeoMachineItemRenderer.GuiFit;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards that Geo machine items and the cast-iron tank item model fit inside
 * the 16x16 inventory slot in the GUI display context. The assertions mirror
 * the runtime transform pipeline: Geo machines are centered, scaled by the
 * renderer's GUI normalization and then by the item model's GUI display
 * transform; the tank model's elements are projected through its
 * {@code display.gui} transform. All math is pure Java so no Minecraft
 * bootstrap is needed.
 */
class ItemGuiBoundsTest {

    private static final float[] GUI_ROTATION =
            {(float) Math.toRadians(30.0), (float) Math.toRadians(140.0), 0.0F};
    private static final float MAX_HALF_WIDTH = 0.48F;
    private static final float MIN_HALF_WIDTH = 0.22F;
    private static final float TANK_MAX_HALF_WIDTH_PX = 7.6F;

    @Test
    void allGeoMachineItemsFitInsideGuiSlot() throws IOException {
        Path itemsDir = repoPath("src/generated/resources/assets/molta/models/item");
        Path itemDefsDir = repoPath("src/generated/resources/assets/molta/items");
        Path geoDir = repoPath("src/generated/resources/assets/molta/geckolib/models");

        List<String> ids = new ArrayList<>();
        try (Stream<Path> stream = Files.list(itemDefsDir)) {
            for (Path file : stream.sorted().toList()) {
                String fileName = file.getFileName().toString();
                if (!fileName.endsWith(".json")) {
                    continue;
                }
                JsonObject json = readJson(file);
                JsonObject model = json.getAsJsonObject("model");
                if (model != null && model.has("type")
                        && "minecraft:special".equals(model.get("type").getAsString())) {
                    ids.add(fileName.substring(0, fileName.length() - ".json".length()));
                }
            }
        }
        // Guard the scan so an empty or wrong directory cannot pass silently.
        assertFalse(ids.isEmpty(), "no geckolib special item definitions found in " + itemDefsDir);
        assertTrue(ids.contains("steam_boiler"),
                "geckolib special item scan missed steam_boiler: " + ids);

        for (String id : ids) {
            JsonObject model = readJson(itemsDir.resolve(id + ".json"));
            JsonObject gui = model.getAsJsonObject("display").getAsJsonObject("gui");
            assertNotNull(gui, id + ": missing display.gui");
            float[] rotation = vec3(gui, "rotation", id);
            assertEquals(30.0F, rotation[0], 1.0E-4F, id + ": gui rotation x");
            assertEquals(140.0F, rotation[1], 1.0E-4F, id + ": gui rotation y");
            assertEquals(0.0F, rotation[2], 1.0E-4F, id + ": gui rotation z");
            float guiScale = vec3(gui, "scale", id)[0];

            Path geoFile = geoDir.resolve(id + ".geo.json");
            assertTrue(Files.exists(geoFile), id + ": missing geo model " + geoFile);
            List<float[]> vertices = collectGeoVertices(readJson(geoFile));
            assertFalse(vertices.isEmpty(), id + ": geo model has no cube vertices");

            float minX = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            float minZ = Float.POSITIVE_INFINITY;
            float maxZ = Float.NEGATIVE_INFINITY;
            for (float[] v : vertices) {
                minX = Math.min(minX, v[0]);
                maxX = Math.max(maxX, v[0]);
                minY = Math.min(minY, v[1]);
                maxY = Math.max(maxY, v[1]);
                minZ = Math.min(minZ, v[2]);
                maxZ = Math.max(maxZ, v[2]);
            }
            float cx = (minX + maxX) * 0.5F;
            float cy = (minY + maxY) * 0.5F;
            float cz = (minZ + maxZ) * 0.5F;
            float maxDim = Math.max(Math.max(maxX - minX, maxY - minY),
                    Math.max(maxZ - minZ, 1.0F));

            float maxProjectedHalfExtent = 0.0F;
            float[] rotated = new float[3];
            for (float[] v : vertices) {
                rotateXYZ(GUI_ROTATION[0], GUI_ROTATION[1], GUI_ROTATION[2],
                        v[0] - cx, v[1] - cy, v[2] - cz, rotated);
                maxProjectedHalfExtent = Math.max(maxProjectedHalfExtent,
                        Math.max(Math.abs(rotated[0]), Math.abs(rotated[1])));
            }

            float normScale = GuiFit.computeGuiNormScale(maxDim, maxProjectedHalfExtent);
            float finalHalfWidth = maxProjectedHalfExtent * normScale * guiScale;
            assertTrue(finalHalfWidth <= MAX_HALF_WIDTH,
                    id + ": GUI half width " + finalHalfWidth + " exceeds " + MAX_HALF_WIDTH
                            + " (maxDim=" + maxDim + ", projected=" + maxProjectedHalfExtent
                            + ", normScale=" + normScale + ", guiScale=" + guiScale + ")");
            assertTrue(finalHalfWidth >= MIN_HALF_WIDTH,
                    id + ": GUI half width " + finalHalfWidth + " is below " + MIN_HALF_WIDTH
                            + " (maxDim=" + maxDim + ", projected=" + maxProjectedHalfExtent
                            + ", normScale=" + normScale + ", guiScale=" + guiScale + ")");
        }
    }

    @Test
    void castIronTankItemFitsInsideGuiSlot() throws IOException {
        Path tankFile = repoPath(
                "src/generated/resources/assets/molta/models/block/cast_iron_tank_item.json");
        JsonObject model = readJson(tankFile);
        JsonArray elements = model.getAsJsonArray("elements");
        assertNotNull(elements, "cast_iron_tank_item: missing elements");
        assertFalse(elements.isEmpty(), "cast_iron_tank_item: no elements");

        JsonObject gui = model.getAsJsonObject("display").getAsJsonObject("gui");
        assertNotNull(gui, "cast_iron_tank_item: missing display.gui");
        float[] rotation = vec3(gui, "rotation", "cast_iron_tank_item");
        float[] scale = vec3(gui, "scale", "cast_iron_tank_item");
        float[] translation = vec3(gui, "translation", "cast_iron_tank_item");

        float[] rotated = new float[3];
        for (JsonElement element : elements) {
            JsonObject obj = element.getAsJsonObject();
            float[] from = vec3(obj, "from", "cast_iron_tank_item element");
            float[] to = vec3(obj, "to", "cast_iron_tank_item element");
            for (int ix = 0; ix < 2; ix++) {
                for (int iy = 0; iy < 2; iy++) {
                    for (int iz = 0; iz < 2; iz++) {
                        // Item model elements are 0..16 px; the baked model is centered on 8.
                        float px = (ix == 0 ? from[0] : to[0]) - 8.0F;
                        float py = (iy == 0 ? from[1] : to[1]) - 8.0F;
                        float pz = (iz == 0 ? from[2] : to[2]) - 8.0F;
                        rotateXYZ(rotation[0], rotation[1], rotation[2],
                                px * scale[0], py * scale[1], pz * scale[2], rotated);
                        float x = rotated[0] + translation[0];
                        float y = rotated[1] + translation[1];
                        assertTrue(x >= -TANK_MAX_HALF_WIDTH_PX && x <= TANK_MAX_HALF_WIDTH_PX,
                                "cast_iron_tank_item: projected x " + x + " outside ["
                                        + -TANK_MAX_HALF_WIDTH_PX + ", " + TANK_MAX_HALF_WIDTH_PX + "]");
                        assertTrue(y >= -TANK_MAX_HALF_WIDTH_PX && y <= TANK_MAX_HALF_WIDTH_PX,
                                "cast_iron_tank_item: projected y " + y + " outside ["
                                        + -TANK_MAX_HALF_WIDTH_PX + ", " + TANK_MAX_HALF_WIDTH_PX + "]");
                    }
                }
            }
        }
    }

    private static Path repoPath(String relative) {
        Path path = Path.of(relative);
        if (Files.exists(path)) {
            return path;
        }
        return Path.of("mod-183-molta").resolve(relative);
    }

    private static JsonObject readJson(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8))
                .getAsJsonObject();
    }

    private static float[] vec3(JsonObject obj, String key, String what) {
        JsonArray array = obj.getAsJsonArray(key);
        assertNotNull(array, what + ": missing " + key);
        assertEquals(3, array.size(), what + ": " + key + " must have 3 components");
        return new float[] {
                array.get(0).getAsFloat(),
                array.get(1).getAsFloat(),
                array.get(2).getAsFloat()
        };
    }

    /**
     * Collects every cube's 8 corners in GeckoLib model units, matching the
     * Bedrock-to-GeckoLib conversion: {@code [-x/16, y/16, z/16]}.
     */
    private static List<float[]> collectGeoVertices(JsonObject geo) {
        List<float[]> vertices = new ArrayList<>();
        JsonArray geometry = geo.getAsJsonArray("minecraft:geometry");
        assertNotNull(geometry, "geo model: missing minecraft:geometry");
        assertFalse(geometry.isEmpty(), "geo model: empty minecraft:geometry");
        JsonArray bones = geometry.get(0).getAsJsonObject().getAsJsonArray("bones");
        assertNotNull(bones, "geo model: missing bones");
        for (JsonElement boneElement : bones) {
            JsonObject bone = boneElement.getAsJsonObject();
            if (!bone.has("cubes")) {
                continue;
            }
            for (JsonElement cubeElement : bone.getAsJsonArray("cubes")) {
                JsonObject cube = cubeElement.getAsJsonObject();
                float[] origin = vec3(cube, "origin", "geo cube");
                float[] size = vec3(cube, "size", "geo cube");
                for (int ix = 0; ix < 2; ix++) {
                    for (int iy = 0; iy < 2; iy++) {
                        for (int iz = 0; iz < 2; iz++) {
                            float bx = ix == 0 ? origin[0] : origin[0] + size[0];
                            float by = iy == 0 ? origin[1] : origin[1] + size[1];
                            float bz = iz == 0 ? origin[2] : origin[2] + size[2];
                            vertices.add(new float[] {-bx / 16.0F, by / 16.0F, bz / 16.0F});
                        }
                    }
                }
            }
        }
        return vertices;
    }

    /**
     * Rotates a vector by Euler angles in degrees using the same quaternion
     * construction as JOML's {@code Quaternionf.rotationXYZ(ax, ay, az)} used
     * by {@code ItemTransform.apply}. Kept pure Java so the unit-test classpath
     * does not need JOML.
     */
    private static void rotateXYZ(float angleX, float angleY, float angleZ,
            float x, float y, float z, float[] out) {
        float hx = angleX * 0.5F;
        float hy = angleY * 0.5F;
        float hz = angleZ * 0.5F;
        float sx = (float) Math.sin(hx);
        float cx = (float) Math.cos(hx);
        float sy = (float) Math.sin(hy);
        float cy = (float) Math.cos(hy);
        float sz = (float) Math.sin(hz);
        float cz = (float) Math.cos(hz);
        float qw = cx * cy * cz - sx * sy * sz;
        float qx = sx * cy * cz + cx * sy * sz;
        float qy = cx * sy * cz - sx * cy * sz;
        float qz = cx * cy * sz + sx * sy * cz;
        out[0] = (1.0F - 2.0F * (qy * qy + qz * qz)) * x
                + 2.0F * (qx * qy - qw * qz) * y
                + 2.0F * (qx * qz + qw * qy) * z;
        out[1] = 2.0F * (qx * qy + qw * qz) * x
                + (1.0F - 2.0F * (qx * qx + qz * qz)) * y
                + 2.0F * (qy * qz - qw * qx) * z;
        out[2] = 2.0F * (qx * qz - qw * qy) * x
                + 2.0F * (qy * qz + qw * qx) * y
                + (1.0F - 2.0F * (qx * qx + qy * qy)) * z;
    }
}
