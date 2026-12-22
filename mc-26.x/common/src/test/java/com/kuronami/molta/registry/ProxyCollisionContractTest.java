package com.kuronami.molta.registry;

import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.GeoVoxelShapeLoader.BoxPx;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Guards the multiblock proxy collision contract: every proxy block must
 * evaluate its shape dynamically (no cached full block from
 * {@code EmptyBlockGetter}), {@code MachinePartBlock.getCollisionShape} must
 * return the geo cell shape rather than a fixed full block, and every
 * footprint cell of every multiblock machine must have a non-empty collision
 * shape.
 */
class ProxyCollisionContractTest {

    private static final String LARGE_BRONZE_TANK_ID = "large_bronze_tank";

    private static String readProjectFile(String relative) throws IOException {
        Path path = Path.of(relative);
        if (!Files.exists(path)) {
            path = Path.of("mod-183-molta/" + relative);
        }
        assertTrue(Files.exists(path), path + " missing");
        return Files.readString(path);
    }

    private static String registrationBlock(String source, String blockId) {
        int start = source.indexOf("\"" + blockId + "\"");
        assertTrue(start >= 0, "registration for " + blockId + " not found");
        int open = source.indexOf("registerBlock(", Math.max(0, start - 80));
        assertTrue(open >= 0 && open < start, "registerBlock start for " + blockId + " not found");
        int end = source.indexOf(");", start);
        assertTrue(end > start, "registration end for " + blockId + " not found");
        return source.substring(open, end + 2);
    }

    private static String methodBody(String source, String methodName) {
        Pattern signature = Pattern.compile("\\b" + Pattern.quote(methodName) + "\\s*\\(");
        Matcher matcher = signature.matcher(source);
        while (matcher.find()) {
            int i = matcher.end();
            int depth = 1;
            while (i < source.length() && depth > 0) {
                char c = source.charAt(i++);
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                }
            }
            assertTrue(depth == 0, "unbalanced signature for " + methodName);
            int brace = source.indexOf('{', i);
            if (brace < 0) {
                continue;
            }
            String between = source.substring(i, brace).trim();
            if (!between.isEmpty() && !between.matches("throws\\s+[A-Za-z0-9_.,\\s]+")) {
                continue;
            }
            int bodyStart = brace + 1;
            int braceDepth = 1;
            int pos = bodyStart;
            while (pos < source.length() && braceDepth > 0) {
                char c = source.charAt(pos++);
                if (c == '{') {
                    braceDepth++;
                } else if (c == '}') {
                    braceDepth--;
                }
            }
            assertEquals(0, braceDepth, "unbalanced body for " + methodName);
            return source.substring(bodyStart, pos - 1);
        }
        fail("method body not found: " + methodName);
        return "";
    }

    @Test
    void allProxyPartRegistrationsUseDynamicShape() throws IOException {
        String modBlocks = readProjectFile("src/main/java/com/kuronami/molta/registry/ModBlocks.java");
        for (String blockId : List.of("blast_door_part", "machine_part", "hp_boiler_part")) {
            String registration = registrationBlock(modBlocks, blockId);
            assertTrue(registration.contains(".dynamicShape()"),
                    blockId + " must be registered with .dynamicShape(): " + registration);
        }
    }

    @Test
    void machinePartCollisionShapeUsesGeoCellShapeNotFixedBlock() throws IOException {
        String source = readProjectFile(
                "src/main/java/com/kuronami/molta/registry/block/MachinePartBlock.java");
        String collisionBody = methodBody(source, "getCollisionShape");
        String shapeBody = methodBody(source, "getShape");
        assertTrue(collisionBody.contains("proxyShape("),
                "MachinePartBlock.getCollisionShape must resolve the dynamic proxy shape");
        assertTrue(shapeBody.contains("proxyShape("),
                "MachinePartBlock.getShape must resolve the dynamic proxy shape");
        String helperBody = methodBody(source, "proxyShape");
        assertTrue(helperBody.contains("GeoVoxelShapeLoader.geoCellShape("),
                "proxyShape must use GeoVoxelShapeLoader.geoCellShape");
        assertTrue(Pattern.compile("shape\\.isEmpty\\(\\)\\s*\\?\\s*Shapes\\.block\\(\\)\\s*:\\s*shape")
                        .matcher(helperBody).find(),
                "proxyShape must fall back to a full block only when the geo cell is empty");
    }

    @Test
    void blastDoorPartCollisionShapeUsesGeoCellShape() throws IOException {
        String source = readProjectFile(
                "src/main/java/com/kuronami/molta/registry/block/BlastDoorPartBlock.java");
        assertTrue(methodBody(source, "getCollisionShape").contains("doorShape("),
                "BlastDoorPartBlock.getCollisionShape must delegate to doorShape");
        String doorShape = methodBody(source, "doorShape");
        assertTrue(doorShape.contains("GeoVoxelShapeLoader.geoCellShape("),
                "BlastDoorPartBlock.doorShape must use GeoVoxelShapeLoader.geoCellShape");
        assertFalse(Pattern.compile("return\\s+Shapes\\.block\\(\\);\\s*}").matcher(
                        methodBody(source, "getCollisionShape")).find(),
                "BlastDoorPartBlock.getCollisionShape must not be a fixed full block");
    }

    @Test
    void everyMultiblockFootprintCellHasNonEmptyEffectiveCollision() throws IOException {
        String blockDirRelative = "src/main/java/com/kuronami/molta/registry/block";
        Path blockDir = Path.of(blockDirRelative);
        if (!Files.exists(blockDir)) {
            blockDir = Path.of("mod-183-molta/" + blockDirRelative);
        }
        assertTrue(Files.isDirectory(blockDir), blockDir + " missing");

        String modBlocks = readProjectFile("src/main/java/com/kuronami/molta/registry/ModBlocks.java");
        Map<String, String> idByBlockClass = new HashMap<>();
        Matcher registration = Pattern.compile(
                "registerBlock\\(\\s*\"([^\"]+)\"\\s*,\\s*(?:[A-Za-z0-9_.]+\\.)?([A-Za-z0-9_]+)::new",
                Pattern.DOTALL).matcher(modBlocks);
        while (registration.find()) {
            idByBlockClass.put(registration.group(2), registration.group(1));
        }

        Pattern footprintPattern = Pattern.compile(
                "FOOTPRINT\\s*=\\s*MachineFootprint\\.box\\(\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*"
                        + "(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*\\)");
        List<String> checkedMachines = new ArrayList<>();
        try (Stream<Path> files = Files.list(blockDir)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                Matcher matcher = footprintPattern.matcher(source);
                if (!matcher.find()) {
                    continue;
                }
                String className = file.getFileName().toString().replace(".java", "");
                String machineId = idByBlockClass.get(className);
                if (machineId == null && className.endsWith("Base")) {
                    // Multi-version blocks keep the shared contract on an abstract base and
                    // register a thin per-version subclass under the plain name.
                    machineId = idByBlockClass.get(className.substring(0, className.length() - "Base".length()));
                }
                assertTrue(machineId != null, "cannot resolve block id for " + className);
                int minRight = Integer.parseInt(matcher.group(1));
                int maxRight = Integer.parseInt(matcher.group(2));
                int minUp = Integer.parseInt(matcher.group(3));
                int maxUp = Integer.parseInt(matcher.group(4));
                int minBack = Integer.parseInt(matcher.group(5));
                int maxBack = Integer.parseInt(matcher.group(6));
                List<BoxPx> northBoxes = GeoVoxelShapeLoader.loadGeoBoxesNorth(machineId);
                assertFalse(northBoxes.isEmpty(), machineId + ": geo model did not load");
                checkedMachines.add(machineId);
                for (int right = minRight; right <= maxRight; right++) {
                    for (int up = minUp; up <= maxUp; up++) {
                        for (int back = minBack; back <= maxBack; back++) {
                            List<BoxPx> cell = GeoVoxelShapeLoader.clipToCell(
                                    northBoxes, right, up, back);
                            if (cell.isEmpty()) {
                                boolean hollowTankInterior = LARGE_BRONZE_TANK_ID.equals(machineId)
                                        && right == 0 && up == 1 && back == 0;
                                assertTrue(hollowTankInterior,
                                        machineId + " footprint cell (" + right + "," + up + "," + back
                                                + ") has no collision boxes and no fallback");
                            }
                        }
                    }
                }
            }
        }
        assertTrue(checkedMachines.contains(LARGE_BRONZE_TANK_ID), "large bronze tank footprint not checked");
        assertTrue(checkedMachines.contains("subterranean_bore"), "subterranean bore footprint not checked");
        assertTrue(checkedMachines.contains("heavy_blast_door"), "heavy blast door footprint not checked");
        assertTrue(checkedMachines.size() >= 24,
                "expected at least 24 multiblock footprints, checked " + checkedMachines.size());
    }

    @Test
    void largeBronzeTankHollowCentreIsCoveredByFullBlockFallback() {
        List<BoxPx> boxes = GeoVoxelShapeLoader.loadGeoBoxesNorth(LARGE_BRONZE_TANK_ID);
        assertTrue(GeoVoxelShapeLoader.clipToCell(boxes, 0, 1, 0).isEmpty(),
                "large bronze tank middle cell is expected to be hollow in the geo model");
        List<BoxPx> floor = GeoVoxelShapeLoader.clipToCell(boxes, 0, 0, 0);
        assertFalse(floor.isEmpty(), "large bronze tank controller cell must stay solid");
    }
}
