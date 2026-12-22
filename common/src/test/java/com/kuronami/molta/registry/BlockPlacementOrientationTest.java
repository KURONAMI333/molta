package com.kuronami.molta.registry;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Source contract for drill-style block placement facings. Minecraft classes
 * are not on the unit-test classpath, so the block sources are checked here
 * and runtime behaviour is covered by the GameTest suite.
 */
class BlockPlacementOrientationTest {

    private static String readProjectFile(String relative) throws IOException {
        Path path = Path.of(relative);
        if (!Files.exists(path)) {
            path = Path.of("mod-183-molta/" + relative);
        }
        assertTrue(Files.exists(path), path + " missing");
        return Files.readString(path);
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
    void steamBreakerFollowsCreateStyleConnectionPriority() throws IOException {
        String source = readProjectFile(
                "src/main/java/com/kuronami/molta/registry/block/SteamBreakerBlock.java");
        String placement = methodBody(source, "getStateForPlacement");
        assertTrue(placement.contains("ctx.isSecondaryUseActive()"),
                "SteamBreaker placement must treat sneak as priority off");
        assertTrue(placement.contains("preferredSteamConnection(ctx)"),
                "SteamBreaker placement must resolve a preferred steam connection");
        assertTrue(placement.contains("preferred.getOpposite()"),
                "SteamBreaker must face the opposite side of a single connection axis");
        assertTrue(placement.contains("ctx.getNearestLookingDirection()"),
                "SteamBreaker fallback must use the nearest looking direction");
        assertTrue(Pattern.compile("sneaking\\s*\\?\\s*nearest\\s*:\\s*nearest\\.getOpposite\\(\\)")
                        .matcher(placement).find(),
                "SteamBreaker fallback must keep nearest when sneaking and reverse it otherwise");

        String preferred = methodBody(source, "preferredSteamConnection");
        assertTrue(preferred.contains("ctx.getNearestLookingDirections()"),
                "preferredSteamConnection must scan all six neighbour directions");
        assertTrue(preferred.contains("isSteamConnection("),
                "preferredSteamConnection must test connectable neighbours");
        assertTrue(Pattern.compile("dir\\.getAxis\\(\\)\\s*!=\\s*preferred\\.getAxis\\(\\)")
                        .matcher(preferred).find(),
                "preferredSteamConnection must reject connections on multiple axes");
        assertTrue(preferred.contains("return null"), "multi-axis connections must fall back");
        assertTrue(preferred.contains("return preferred"), "single-axis connection must be returned");

        String connection = methodBody(source, "isSteamConnection");
        assertTrue(connection.contains("CastIronFluidPipeBlock"),
                "steam pipes must count as connectable neighbours");
        assertTrue(connection.contains("PressureRegulatorBlock"),
                "pressure regulators must count as connectable neighbours");
        assertTrue(connection.contains("ISteamPoolMember"),
                "steam pool members must count as connectable neighbours");
        assertFalse(connection.contains("Capabilities.FluidHandler.BLOCK"),
                "generic fluid handlers (cauldrons, water tanks) must not hijack drill facing");
    }

    @Test
    void subterraneanBoreSneakKeepsHorizontalDirection() throws IOException {
        String source = readProjectFile(
                "src/main/java/com/kuronami/molta/registry/block/SubterraneanBoreBlock.java");
        String placement = methodBody(source, "getStateForPlacement");
        assertTrue(placement.contains("Direction horizontal = ctx.getHorizontalDirection();"),
                "SubterraneanBore must derive facing from the horizontal direction");
        assertTrue(Pattern.compile(
                        "ctx\\.isSecondaryUseActive\\(\\)\\s*\\?\\s*horizontal\\s*:\\s*horizontal\\.getOpposite\\(\\)")
                        .matcher(placement).find(),
                "SubterraneanBore must keep the horizontal direction when sneaking and reverse it otherwise");
        assertTrue(placement.contains("FOOTPRINT.canPlace("),
                "SubterraneanBore must keep its footprint placement check");
        assertTrue(placement.contains("return null"),
                "SubterraneanBore must reject a blocked footprint");
        assertFalse(placement.isBlank(), "placement body must not be empty");
    }
}
