package com.kuronami.molta.compat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Guards JEI/EMI recipe card layout: every arrow must sit horizontally at the
 * centre of the gap between the left and right frame groups (within 1 px), and
 * the steam smelting plus sign must stay at (32, 19). Minecraft/JEI/EMI
 * classes are not on the unit-test classpath, so the category sources are
 * parsed directly.
 */
class RecipeArrowCenteringTest {

    private static final int ARROW_WIDTH = 24;
    private static final double GAP_CENTER_TOLERANCE = 1.0;
    private static final int FRAME_LEFT_OFFSET = 1;
    private static final int FRAME_RIGHT_OFFSET = 17;

    private static final Set<String> EXPECTED_LAYOUTS = Set.of(
            "Alloying", "Casting", "CoreForging", "Crushing", "Digesting", "Distilling", "Melting",
            "Quenching", "Rolling", "Sawing", "SteamSmelting", "Washing");

    private static Path resolveProjectPath(String relative) {
        Path path = Path.of(relative);
        if (!Files.exists(path)) {
            path = Path.of("mod-183-molta/" + relative);
        }
        assertTrue(Files.exists(path), path + " missing");
        return path;
    }

    private static List<String> parseArgs(String source, int start) {
        List<String> args = new ArrayList<>();
        int depth = 1;
        StringBuilder current = new StringBuilder();
        for (int i = start; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '(') {
                depth++;
                current.append(c);
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    args.add(current.toString().trim());
                    return args;
                }
                current.append(c);
            } else if (c == ',' && depth == 1) {
                args.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fail("unclosed call starting at offset " + start);
        return List.of();
    }

    private static List<Integer> resolveX(String expression, String source) {
        String expr = expression.trim();
        if (expr.matches("-?\\d+")) {
            return List.of(Integer.parseInt(expr));
        }
        Matcher indexed = Pattern.compile("([A-Za-z0-9_]+)\\s*\\[[^\\]]+\\]").matcher(expr);
        if (indexed.find()) {
            String name = indexed.group(1);
            Matcher array = Pattern.compile(
                    "int\\[\\]\\s+" + Pattern.quote(name) + "\\s*=\\s*\\{([^}]*)\\}").matcher(source);
            assertTrue(array.find(), "int array " + name + " declaration not found");
            List<Integer> values = new ArrayList<>();
            Matcher number = Pattern.compile("-?\\d+").matcher(array.group(1));
            while (number.find()) {
                values.add(Integer.parseInt(number.group()));
            }
            assertTrue(!values.isEmpty(), "int array " + name + " is empty");
            return values;
        }
        fail("cannot resolve slot x expression: " + expr);
        return List.of();
    }

    private static int parseCoordinate(String expression, String source) {
        List<Integer> values = resolveX(expression, source);
        assertEquals(1, values.size(), "expected a single coordinate for " + expression);
        return values.get(0);
    }

    private record Arrow(int x, int y, int leftFrameRight, int rightFrameLeft) {
        double arrowCenter() {
            return x + ARROW_WIDTH / 2.0;
        }

        double gapCenter() {
            return (leftFrameRight + rightFrameLeft) / 2.0;
        }
    }

    private static void assertCentered(String label, List<Integer> slotXs, List<int[]> arrows) {
        assertTrue(!arrows.isEmpty(), label + ": no arrow found");
        for (int[] arrow : arrows) {
            int arrowX = arrow[0];
            int leftFrameRight = slotXs.stream()
                    .filter(x -> x < arrowX)
                    .mapToInt(x -> x + FRAME_RIGHT_OFFSET)
                    .max()
                    .orElseThrow(() -> new AssertionError(label + ": no slot left of arrow at " + arrowX));
            int rightFrameLeft = slotXs.stream()
                    .filter(x -> x > arrowX)
                    .mapToInt(x -> x - FRAME_LEFT_OFFSET)
                    .min()
                    .orElseThrow(() -> new AssertionError(label + ": no slot right of arrow at " + arrowX));
            Arrow layout = new Arrow(arrowX, arrow[1], leftFrameRight, rightFrameLeft);
            double delta = Math.abs(layout.arrowCenter() - layout.gapCenter());
            assertTrue(delta <= GAP_CENTER_TOLERANCE,
                    label + ": arrow x=" + layout.x() + " center=" + layout.arrowCenter()
                            + " is off gap center=" + layout.gapCenter() + " by " + delta + " px");
        }
    }

    private static List<int[]> jeiSlots(String source) {
        List<int[]> slots = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\bbuilder\\.add(?:Input|Output)Slot\\s*\\(").matcher(source);
        while (matcher.find()) {
            List<String> args = parseArgs(source, matcher.end());
            assertEquals(2, args.size(), "unexpected slot args: " + args);
            int y = Integer.parseInt(args.get(1).trim());
            for (int x : resolveX(args.get(0), source)) {
                slots.add(new int[]{x, y});
            }
        }
        return slots;
    }

    private static List<int[]> jeiArrows(String source) {
        List<int[]> arrows = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\bcard\\.drawArrow\\s*\\(").matcher(source);
        while (matcher.find()) {
            List<String> args = parseArgs(source, matcher.end());
            assertEquals(3, args.size(), "unexpected arrow args: " + args);
            arrows.add(new int[]{Integer.parseInt(args.get(1).trim()), Integer.parseInt(args.get(2).trim())});
        }
        return arrows;
    }

    private static List<int[]> emiSlots(String source) {
        List<int[]> slots = new ArrayList<>();
        Matcher matcher = Pattern.compile("(?<![A-Za-z0-9_.])(?:slot|tank)\\s*\\(").matcher(source);
        while (matcher.find()) {
            List<String> args = parseArgs(source, matcher.end());
            if (!args.get(0).equals("widgets")) {
                continue;
            }
            assertTrue(args.size() == 4 || args.size() == 5, "unexpected EMI slot args: " + args);
            int y = parseCoordinate(args.get(3), source);
            for (int x : resolveX(args.get(2), source)) {
                slots.add(new int[]{x, y});
            }
        }
        return slots;
    }

    private static List<int[]> emiArrows(String source) {
        List<int[]> arrows = new ArrayList<>();
        Matcher matcher = Pattern.compile("(?<![A-Za-z0-9_.])arrow\\s*\\(").matcher(source);
        while (matcher.find()) {
            List<String> args = parseArgs(source, matcher.end());
            if (!args.get(0).equals("widgets")) {
                continue;
            }
            assertEquals(3, args.size(), "unexpected EMI arrow args: " + args);
            arrows.add(new int[]{Integer.parseInt(args.get(1).trim()), Integer.parseInt(args.get(2).trim())});
        }
        return arrows;
    }

    private static List<Integer> xs(List<int[]> slots) {
        List<Integer> result = new ArrayList<>();
        for (int[] slot : slots) {
            result.add(slot[0]);
        }
        return result;
    }

    @Test
    void everyJeiCategoryArrowIsCenteredBetweenFrames() throws IOException {
        Path dir = resolveProjectPath("src/main/java/com/kuronami/molta/compat/jei");
        Set<String> checked = new TreeSet<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith("Category.java"))
                    .sorted().toList()) {
                String name = file.getFileName().toString().replace("Category.java", "");
                String source = Files.readString(file);
                assertCentered("JEI " + name, xs(jeiSlots(source)), jeiArrows(source));
                checked.add(name);
            }
        }
        assertEquals(EXPECTED_LAYOUTS, checked, "JEI categories checked");
    }

    @Test
    void everyEmiRecipeArrowIsCenteredBetweenFrames() throws IOException {
        Path dir = resolveProjectPath("src/main/java/com/kuronami/molta/compat/emi/recipes");
        Set<String> checked = new TreeSet<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith("EmiRecipe.java"))
                    .filter(p -> !p.getFileName().toString().equals("MoltaEmiRecipe.java"))
                    .sorted().toList()) {
                String name = file.getFileName().toString().replace("EmiRecipe.java", "");
                String source = Files.readString(file);
                assertCentered("EMI " + name, xs(emiSlots(source)), emiArrows(source));
                checked.add(name);
            }
        }
        assertEquals(EXPECTED_LAYOUTS, checked, "EMI recipes checked");
    }

    @Test
    void steamSmeltingPlusStaysAtExpectedPositionInJeiAndEmi() throws IOException {
        String jei = Files.readString(resolveProjectPath(
                "src/main/java/com/kuronami/molta/compat/jei/SteamSmeltingCategory.java"));
        Matcher jeiPlus = Pattern.compile("\\bcard\\.drawPlus\\s*\\(").matcher(jei);
        assertTrue(jeiPlus.find(), "JEI steam smelting plus call missing");
        List<String> jeiArgs = parseArgs(jei, jeiPlus.end());
        assertEquals(3, jeiArgs.size());
        assertEquals(32, Integer.parseInt(jeiArgs.get(1).trim()), "JEI plus x");
        assertEquals(19, Integer.parseInt(jeiArgs.get(2).trim()), "JEI plus y");

        String emi = Files.readString(resolveProjectPath(
                "src/main/java/com/kuronami/molta/compat/emi/recipes/SteamSmeltingEmiRecipe.java"));
        Matcher emiPlus = Pattern.compile("\\bwidgets\\.addTexture\\s*\\(").matcher(emi);
        boolean found = false;
        while (emiPlus.find()) {
            List<String> args = parseArgs(emi, emiPlus.end());
            if (args.get(0).replaceAll("\\s+", "").equals("EmiTexture.PLUS")) {
                found = true;
                assertEquals(32, Integer.parseInt(args.get(1).trim()), "EMI plus x");
                assertEquals(19, Integer.parseInt(args.get(2).trim()), "EMI plus y");
            }
        }
        assertTrue(found, "EMI steam smelting plus texture missing");
    }
}
