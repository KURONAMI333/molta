package com.kuronami.molta.recipe;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Source-level contract test for the recipe {@code STREAM_CODEC}s.
 *
 * <p>Recipes are synced to clients with {@code StreamCodec.of} / {@code StreamCodec.composite}.
 * A field-order mismatch between encode and decode only surfaces at runtime as a network
 * decoder exception (e.g. {@code fabric:recipe_sync} / {@code neoforge:recipe_sync}), so this
 * test inspects the codec sources without booting Minecraft.</p>
 */
class RecipeStreamCodecContractTest {

    private static final List<String> RECIPE_SOURCES = List.of(
            "AlloyingRecipe.java",
            "CastingRecipe.java",
            "CoreForgingRecipe.java",
            "CrushingRecipe.java",
            "DigestingRecipe.java",
            "DistillingRecipe.java",
            "MeltingRecipe.java",
            "QuenchingRecipe.java",
            "RollingRecipe.java",
            "SawingRecipe.java",
            "SteamSmeltingRecipe.java",
            "WashingRecipe.java");

    private static final List<String> CRUSHING_SAWING_FIELD_ORDER = List.of(
            "Ingredient.CONTENTS_STREAM_CODEC",
            "OPTIONAL_STACK_STREAM",
            "OPTIONAL_STACK_STREAM",
            "ByteBufCodecs.FLOAT",
            "ByteBufCodecs.VAR_INT",
            "ByteBufCodecs.optional(itemTagStream())",
            "ByteBufCodecs.VAR_INT",
            "ByteBufCodecs.optional(itemTagStream())",
            "ByteBufCodecs.VAR_INT",
            "stringListStream()");

    /** Constructor argument order maps to decoded field positions (see SawingRecipe constructor). */
    private static final List<Integer> CRUSHING_SAWING_CONSTRUCTOR_MAPPING = List.of(0, 1, 2, 5, 6, 7, 8, 3, 4, 9);

    private static final List<String> CRUSHING_FIELD_ORDER = List.of(
            "Ingredient.CONTENTS_STREAM_CODEC",
            "OPTIONAL_STACK_STREAM",
            "OPTIONAL_STACK_STREAM",
            "ByteBufCodecs.FLOAT",
            "ByteBufCodecs.VAR_INT",
            "ByteBufCodecs.optional(itemTagStream())",
            "ByteBufCodecs.VAR_INT",
            "ByteBufCodecs.optional(itemTagStream())",
            "ByteBufCodecs.VAR_INT",
            "stringListStream()",
            "ByteBufCodecs.FLOAT",
            "ByteBufCodecs.FLOAT");

    /** Constructor argument order maps to decoded field positions (see CrushingRecipe constructor). */
    private static final List<Integer> CRUSHING_CONSTRUCTOR_MAPPING = List.of(0, 1, 2, 5, 6, 7, 8, 3, 4, 9, 10, 11);

    @Test
    void allRecipeStreamCodecsHaveSymmetricFieldOrder() throws IOException {
        Path dir = recipeSourceDir();
        int checked = 0;
        for (String fileName : RECIPE_SOURCES) {
            Path file = dir.resolve(fileName);
            assertTrue(Files.isRegularFile(file), "Missing recipe source: " + file);
            String source = Files.readString(file);
            String codecSection = extractCodecSection(source, fileName);

            if (codecSection.startsWith("StreamCodec.of(")) {
                List<String> args = extractArgs(codecSection, "StreamCodec.of(");
                assertEquals(2, args.size(), fileName + ": StreamCodec.of must take encode and decode lambdas");
                List<String> encodeTokens = codecTokens(args.get(0), "encode");
                List<String> decodeTokens = codecTokens(args.get(1), "decode");
                assertFalse(encodeTokens.isEmpty(), fileName + ": no encode calls found");
                assertFalse(decodeTokens.isEmpty(), fileName + ": no decode calls found");
                assertEquals(encodeTokens, decodeTokens,
                        fileName + ": encode/decode STREAM_CODEC field order mismatch");
            } else if (codecSection.startsWith("StreamCodec.composite(")) {
                List<String> args = extractArgs(codecSection, "StreamCodec.composite(");
                assertTrue(args.size() >= 3 && args.size() % 2 == 1,
                        fileName + ": StreamCodec.composite must be codec/getter pairs plus a constructor");
                int fieldCount = (args.size() - 1) / 2;
                for (int i = 0; i < fieldCount; i++) {
                    String getter = args.get(i * 2 + 1);
                    assertTrue(getter.contains("->") || getter.contains("::"),
                            fileName + ": composite argument " + (i * 2 + 1) + " is not a getter: " + getter);
                }
            } else {
                throw new AssertionError(fileName + ": unrecognized STREAM_CODEC shape");
            }
            checked++;
        }
        assertEquals(12, checked, "Expected all 12 mc-26.x recipe STREAM_CODECs to be covered");
    }

    @Test
    void crushingAndSawingDecodeOrderMatchesContract() throws IOException {
        Path dir = recipeSourceDir();
        for (String fileName : List.of("CrushingRecipe.java", "SawingRecipe.java")) {
            String source = Files.readString(dir.resolve(fileName));
            String codecSection = extractCodecSection(source, fileName);
            assertTrue(codecSection.startsWith("StreamCodec.of("),
                    fileName + ": expected manual StreamCodec.of codec");
            List<String> args = extractArgs(codecSection, "StreamCodec.of(");
            assertEquals(2, args.size(), fileName + ": StreamCodec.of must take encode and decode lambdas");

            List<String> encodeTokens = codecTokens(args.get(0), "encode");
            List<String> decodeTokens = codecTokens(args.get(1), "decode");

            boolean isCrushing = "CrushingRecipe.java".equals(fileName);
            List<String> expectedOrder = isCrushing ? CRUSHING_FIELD_ORDER : CRUSHING_SAWING_FIELD_ORDER;
            List<Integer> expectedMapping = isCrushing ? CRUSHING_CONSTRUCTOR_MAPPING : CRUSHING_SAWING_CONSTRUCTOR_MAPPING;

            assertEquals(expectedOrder, encodeTokens, fileName + ": encode field order drifted");
            assertEquals(expectedOrder, decodeTokens, fileName + ": decode field order drifted");
            assertEquals(
                    List.of("ByteBufCodecs.FLOAT", "ByteBufCodecs.VAR_INT",
                            "ByteBufCodecs.optional(itemTagStream())", "ByteBufCodecs.VAR_INT",
                            "ByteBufCodecs.optional(itemTagStream())", "ByteBufCodecs.VAR_INT",
                            "stringListStream()"),
                    decodeTokens.subList(3, 10),
                    fileName + ": decode must read FLOAT -> VAR_INT -> resultTag -> VAR_INT ->"
                            + " secondary/byproductTag -> VAR_INT -> preferredNamespaces");
            assertEquals(expectedMapping, constructorArgumentFieldPositions(args.get(1), fileName),
                    fileName + ": decoded values must be passed to the constructor in the declared order");
        }
    }

    private static String extractCodecSection(String source, String fileName) {
        int marker = source.indexOf("STREAM_CODEC =");
        assertTrue(marker >= 0, fileName + ": STREAM_CODEC declaration not found");
        int of = source.indexOf("StreamCodec.of(", marker);
        int composite = source.indexOf("StreamCodec.composite(", marker);
        if (of >= 0 && (composite < 0 || of < composite)) {
            return source.substring(of);
        }
        if (composite >= 0) {
            return source.substring(composite);
        }
        throw new AssertionError(fileName + ": STREAM_CODEC is not built with StreamCodec.of/composite");
    }

    private static List<String> extractArgs(String section, String call) {
        int open = section.indexOf('(');
        assertTrue(open >= 0, "No opening parenthesis for " + call);
        int close = matchingParen(section, open);
        assertTrue(close > open, "Unbalanced parentheses in " + call);
        return splitTopLevel(section.substring(open + 1, close));
    }

    private static int matchingParen(String s, int open) {
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static List<String> splitTopLevel(String text) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(' || c == '{' || c == '[') {
                depth++;
            } else if (c == ')' || c == '}' || c == ']') {
                depth--;
            } else if (c == ',' && depth == 0) {
                parts.add(text.substring(start, i).trim());
                start = i + 1;
            }
        }
        String last = text.substring(start).trim();
        if (!last.isEmpty()) {
            parts.add(last);
        }
        return parts;
    }

    private static List<String> codecTokens(String lambdaSource, String direction) {
        List<String> tokens = new ArrayList<>();
        String needle = "." + direction + "(buf";
        int from = 0;
        while (true) {
            int dot = lambdaSource.indexOf(needle, from);
            if (dot < 0) {
                break;
            }
            int start = expressionStart(lambdaSource, dot);
            String expression = lambdaSource.substring(start, dot).replaceAll("\\s+", "");
            tokens.add(expression);
            from = dot + needle.length();
        }
        return tokens;
    }

    private static int expressionStart(String s, int endExclusive) {
        int i = endExclusive - 1;
        while (i >= 0) {
            while (i >= 0 && Character.isWhitespace(s.charAt(i))) {
                i--;
            }
            if (i < 0) {
                break;
            }
            char c = s.charAt(i);
            if (c == ')') {
                int open = matchingOpenParenBackwards(s, i);
                i = open - 1;
                while (i >= 0 && Character.isWhitespace(s.charAt(i))) {
                    i--;
                }
                if (i >= 0 && isIdentifierOrDot(s.charAt(i))) {
                    i = consumeIdentifierChainBackwards(s, i);
                }
            } else if (isIdentifierOrDot(c)) {
                i = consumeIdentifierChainBackwards(s, i);
            } else {
                break;
            }
            int j = i;
            while (j >= 0 && Character.isWhitespace(s.charAt(j))) {
                j--;
            }
            if (j >= 0 && s.charAt(j) == '.') {
                i = j - 1;
            } else {
                break;
            }
        }
        return i + 1;
    }

    private static int matchingOpenParenBackwards(String s, int close) {
        int depth = 0;
        for (int i = close; i >= 0; i--) {
            char c = s.charAt(i);
            if (c == ')') {
                depth++;
            } else if (c == '(') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static boolean isIdentifierOrDot(char c) {
        return Character.isJavaIdentifierPart(c) || c == '.';
    }

    private static int consumeIdentifierChainBackwards(String s, int i) {
        while (i >= 0 && isIdentifierOrDot(s.charAt(i))) {
            i--;
        }
        return i;
    }

    private static List<Integer> constructorArgumentFieldPositions(String decodeLambda, String fileName) {
        int arrow = decodeLambda.indexOf("->");
        assertTrue(arrow >= 0, fileName + ": decode lambda not found");
        String body = decodeLambda.substring(arrow + 2);

        Map<String, Integer> variableFieldPositions = new LinkedHashMap<>();
        Pattern assignment = Pattern.compile("\\b(\\w+)\\s*=\\s*([^;]+);");
        Matcher matcher = assignment.matcher(body);
        int nextFieldPosition = 0;
        while (matcher.find()) {
            List<String> rhsTokens = codecTokens(matcher.group(2), "decode");
            if (rhsTokens.size() == 1) {
                variableFieldPositions.put(matcher.group(1), nextFieldPosition);
                nextFieldPosition++;
            }
        }
        assertFalse(variableFieldPositions.isEmpty(), fileName + ": no decoded local variables found");

        Pattern constructor = Pattern.compile("new\\s+\\w+Recipe\\s*\\(([^;]*)\\)\\s*;?\\s*}\\s*$", Pattern.DOTALL);
        Matcher constructorMatcher = constructor.matcher(body);
        assertTrue(constructorMatcher.find(), fileName + ": constructor call not found in decode lambda");
        List<String> arguments = splitTopLevel(constructorMatcher.group(1));
        List<Integer> positions = new ArrayList<>();
        for (String argument : arguments) {
            String name = argument.trim();
            Integer fieldPosition = variableFieldPositions.get(name);
            assertTrue(fieldPosition != null,
                    fileName + ": constructor argument '" + name + "' is not a decoded local variable");
            positions.add(fieldPosition);
        }
        return positions;
    }

    private static Path recipeSourceDir() {
        List<Path> directCandidates = List.of(
                Path.of("src/main/java/com/kuronami/molta/recipe"),
                Path.of("common/src/main/java/com/kuronami/molta/recipe"));
        for (Path candidate : directCandidates) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            Path candidate = dir.resolve("common/src/main/java/com/kuronami/molta/recipe");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("Could not locate mc-26.x recipe sources from " + Path.of("").toAbsolutePath());
    }
}
