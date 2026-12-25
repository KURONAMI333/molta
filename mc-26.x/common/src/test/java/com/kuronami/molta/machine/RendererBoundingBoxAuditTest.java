package com.kuronami.molta.machine;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract audit for every block-entity machine renderer in
 * {@code machine/client/render}. Every renderer must opt out of the vanilla
 * one-block cull ({@code shouldRenderOffScreen == true}, either directly or by
 * extending {@code AbstractMoltaBlockRenderer}) and expose a render bounding
 * box that is inflated by at least 1.0 block beyond the machine cells,
 * covering all four horizontal footprint rotations and model extents so large
 * machines do not flicker or vanish at the edge of the screen.
 *
 * <p>Pure source inspection, so no Minecraft bootstrap is required.</p>
 */
class RendererBoundingBoxAuditTest {

    private static final Set<String> NON_BLOCK_ENTITY_RENDERERS = Set.of(
            "AbstractMoltaBlockRenderer.java",
            "GeoMachineItemRenderer.java",
            "MoltaGeoArmorRenderer.java",
            "MachinePlacementPreviewRenderer.java",
            "MachineSocketRenderer.java");

    private static final Pattern INFLATE = Pattern.compile("\\.inflate\\(([0-9]+(?:\\.[0-9]+)?)\\)");
    private static final Pattern SHOULD_RENDER_OFF_SCREEN_RETURNS_TRUE = Pattern.compile(
            "shouldRenderOffScreen\\([^)]*\\)\\s*\\{[^}]*return\\s+true\\s*;", Pattern.DOTALL);

    private static Path renderDir() {
        List<Path> candidates = List.of(
                Path.of("src/main/java/com/kuronami/molta/machine/client/render"),
                Path.of("common/src/main/java/com/kuronami/molta/machine/client/render"),
                Path.of("mc-26.x/common/src/main/java/com/kuronami/molta/machine/client/render"),
                Path.of("mod-183-molta/mc-26.x/common/src/main/java/com/kuronami/molta/machine/client/render"));
        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        throw new AssertionError("machine render directory not found; cwd=" + Path.of(".").toAbsolutePath());
    }

    private static List<Path> blockEntityRenderers() throws IOException {
        try (Stream<Path> stream = Files.list(renderDir())) {
            List<Path> result = new ArrayList<>();
            for (Path path : stream.filter(p -> p.getFileName().toString().endsWith("Renderer.java")).toList()) {
                String fileName = path.getFileName().toString();
                if (NON_BLOCK_ENTITY_RENDERERS.contains(fileName)) {
                    continue;
                }
                String source = Files.readString(path, StandardCharsets.UTF_8);
                if (source.contains("extends AbstractMoltaBlockRenderer")
                        || source.contains("extends GeoBlockRenderer")
                        || source.contains("BlockEntityRenderer")) {
                    result.add(path);
                }
            }
            result.sort(Path::compareTo);
            return result;
        }
    }

    /** Returns the method body (inside outer braces) starting at the given signature index. */
    private static String methodBody(String source, String signatureMarker) {
        int start = source.indexOf(signatureMarker);
        assertTrue(start >= 0, "missing method: " + signatureMarker);
        int open = source.indexOf('{', start);
        assertTrue(open >= 0, "missing body for: " + signatureMarker);
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return source.substring(open + 1, i);
                }
            }
        }
        throw new AssertionError("unbalanced braces for: " + signatureMarker);
    }

    @Test
    void everyMachineRendererHasOffScreenAndGenerousBoundingBox() throws IOException {
        String baseSource = Files.readString(renderDir().resolve("AbstractMoltaBlockRenderer.java"),
                StandardCharsets.UTF_8);
        assertTrue(SHOULD_RENDER_OFF_SCREEN_RETURNS_TRUE.matcher(baseSource).find(),
                "AbstractMoltaBlockRenderer must override shouldRenderOffScreen() and return true");

        List<Path> renderers = blockEntityRenderers();
        assertFalse(renderers.isEmpty(), "no machine block-entity renderers discovered");

        List<String> names = renderers.stream().map(p -> p.getFileName().toString()).toList();
        assertTrue(names.containsAll(Set.of(
                        "SteamPlacerRenderer.java",
                        "SteamBreakerRenderer.java",
                        "SteamDigesterRenderer.java",
                        "MoltenTroughRenderer.java",
                        "CopperBellowsRenderer.java",
                        "CoolingJacketRenderer.java",
                        "SafetyReliefValveRenderer.java",
                        "GreatForgePressRenderer.java",
                        "HeavyBlastDoorRenderer.java",
                        "LargeBronzeTankRenderer.java",
                        "LargeBronzeVaultRenderer.java",
                        "HighPressureBoilerMonumentRenderer.java",
                        "SubterraneanBoreRenderer.java")),
                "renderer audit missed expected machines: " + names);

        for (Path path : renderers) {
            String fileName = path.getFileName().toString();
            String source = Files.readString(path, StandardCharsets.UTF_8);

            assertNotNull(source, fileName);
            boolean inheritsOffScreen = source.contains("extends AbstractMoltaBlockRenderer");
            assertTrue(inheritsOffScreen || SHOULD_RENDER_OFF_SCREEN_RETURNS_TRUE.matcher(source).find(),
                    fileName + " must override shouldRenderOffScreen() and return true");

            String body = methodBody(source, "getRenderBoundingBox(");

            Matcher inflate = INFLATE.matcher(body);
            double maxInflate = -1.0;
            while (inflate.find()) {
                maxInflate = Math.max(maxInflate, Double.parseDouble(inflate.group(1)));
            }
            assertTrue(maxInflate >= 1.0,
                    fileName + " getRenderBoundingBox must inflate by >= 1.0 block (found " + maxInflate + ")");

            if (body.contains("FOOTPRINT")) {
                assertTrue(body.contains("Direction.Plane.HORIZONTAL"),
                        fileName + " footprint bounding box must cover all four horizontal rotations");
                assertFalse(body.contains("worldOffsets(facing)"),
                        fileName + " footprint bounding box must not depend on a single facing");
            }
        }
    }
}
