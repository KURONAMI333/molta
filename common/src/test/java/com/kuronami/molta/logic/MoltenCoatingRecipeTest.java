package com.kuronami.molta.logic;

import com.kuronami.molta.logic.MoltenCoatingLogic;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-Java contract checks for molten coating (consume_cast) casting recipes.
 * Reads the source definitions so the test runs without Minecraft bootstrap.
 */
class MoltenCoatingRecipeTest {

    private static final List<String> CASTING_RECIPE_PATHS = List.of(
            "src/main/java/com/kuronami/molta/recipe/CastingRecipe.java",
            "common/src/main/java/com/kuronami/molta/recipe/CastingRecipe.java",
            "mod-183-molta/common/src/main/java/com/kuronami/molta/recipe/CastingRecipe.java");

    private static final List<String> PROVIDER_PATHS = List.of(
            "../neoforge/src/main/java/com/kuronami/molta/data/ModRecipeProvider.java",
            "neoforge/src/main/java/com/kuronami/molta/data/ModRecipeProvider.java",
            "mod-183-molta/neoforge/src/main/java/com/kuronami/molta/data/ModRecipeProvider.java");

    private record Coating(String name, String metal, int amount, String cast, String result, int resultCount,
            int ticks) {
    }

    private static final List<Coating> EXPECTED_COATINGS = List.of(
            new Coating("cast_iron_casing", "cast_iron", 432, "Items.POLISHED_DEEPSLATE",
                    "ModBlocks.CAST_IRON_CASING.get()", 1, 100),
            new Coating("bronze_casing", "bronze", 576, "ModBlocks.CAST_IRON_CASING.get()",
                    "ModBlocks.BRONZE_CASING.get()", 1, 120),
            new Coating("copper_trimmed_deepslate_bricks", "copper", 144, "Items.DEEPSLATE_BRICKS",
                    "ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get()", 2, 80),
            new Coating("bronze_fluid_pipe", "bronze", 36, "ModBlocks.CAST_IRON_FLUID_PIPE.get()",
                    "ModBlocks.BRONZE_FLUID_PIPE.get()", 1, 40),
            new Coating("bronze_item_pipe", "bronze", 24, "ModBlocks.CAST_IRON_ITEM_PIPE.get()",
                    "ModBlocks.BRONZE_ITEM_PIPE.get()", 1, 40),
            new Coating("cinder_gold_fluid_pipe", "cinder_gold", 36, "ModBlocks.BRONZE_FLUID_PIPE.get()",
                    "ModBlocks.CINDER_GOLD_FLUID_PIPE.get()", 1, 50),
            new Coating("tantalum_casing_from_tantalum", "tantalum", 432, "ModBlocks.CAST_IRON_CASING.get()",
                    "ModBlocks.TANTALUM_CASING.get()", 1, 120),
            new Coating("tantalum_casing_from_palladium", "palladium", 432, "ModBlocks.CAST_IRON_CASING.get()",
                    "ModBlocks.TANTALUM_CASING.get()", 1, 120),
            new Coating("moltanium_tiles", "moltanium", 288, "Items.POLISHED_BLACKSTONE",
                    "ModBlocks.MOLTANIUM_TILES.get()", 4, 100),
            new Coating("moltanium_core_pillar", "moltanium", 144, "ModItems.CINDER_GOLD_INGOT.get()",
                    "ModBlocks.MOLTANIUM_CORE_PILLAR.get()", 2, 100),
            new Coating("golden_apple_coating", "gold", 576, "Items.APPLE",
                    "Items.GOLDEN_APPLE", 1, 100),
            new Coating("golden_carrot_coating", "gold", 96, "Items.CARROT",
                    "Items.GOLDEN_CARROT", 1, 80),
            new Coating("glistering_melon_coating", "gold", 96, "Items.MELON_SLICE",
                    "Items.GLISTERING_MELON_SLICE", 1, 80),
            new Coating("lightning_rod_coating", "copper", 144, "Items.COPPER_INGOT",
                    "Items.LIGHTNING_ROD", 1, 80));

    private static String readFirst(List<String> candidates) throws IOException {
        for (String candidate : candidates) {
            Path path = Path.of(candidate);
            if (Files.isRegularFile(path)) {
                return Files.readString(path, StandardCharsets.UTF_8);
            }
        }
        throw new IOException("Source file not found among " + candidates);
    }

    private static String normalize(String value) {
        return value.replaceAll("\\s+", "");
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    /** Splits a Java argument list at top-level commas (parenthesis and brace aware). */
    private static List<String> splitArgs(String body) {
        List<String> args = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '(' || c == '{' || c == '[') {
                depth++;
            } else if (c == ')' || c == '}' || c == ']') {
                depth--;
            } else if (c == ',' && depth == 0) {
                args.add(normalize(body.substring(start, i)));
                start = i + 1;
            }
        }
        String tail = normalize(body.substring(start));
        if (!tail.isEmpty()) {
            args.add(tail);
        }
        return args;
    }

    /** Every argument list passed to {@code callName(...)} in the source, including its declaration if present. */
    private static List<List<String>> calls(String source, String callName) {
        List<List<String>> result = new ArrayList<>();
        String needle = callName + "(";
        int from = 0;
        while (true) {
            int index = source.indexOf(needle, from);
            if (index < 0) {
                return result;
            }
            int open = index + callName.length();
            int depth = 0;
            int close = -1;
            for (int i = open; i < source.length(); i++) {
                char c = source.charAt(i);
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                    if (depth == 0) {
                        close = i;
                        break;
                    }
                }
            }
            if (close < 0) {
                return result;
            }
            result.add(splitArgs(source.substring(open + 1, close)));
            from = close + 1;
        }
    }

    /** Calls whose first argument is {@code output} (skips method declarations). */
    private static List<List<String>> outputCalls(String source, String callName) {
        List<List<String>> result = new ArrayList<>();
        for (List<String> args : calls(source, callName)) {
            if (!args.isEmpty() && "output".equals(args.get(0))) {
                result.add(args);
            }
        }
        return result;
    }

    @Test
    void consumeCastDefaultsToFalseInRecipeDefinition() throws IOException {
        String source = readFirst(CASTING_RECIPE_PATHS);
        assertTrue(source.contains("private final boolean consumeCast;"),
                "CastingRecipe must declare the consumeCast flag");
        assertTrue(source.contains("Codec.BOOL.optionalFieldOf(\"consume_cast\", false)"),
                "codec must default consume_cast to false");
        assertTrue(source.contains("this(fluid, amount, cast, result, resultTag, ticks, 1, List.of(), false);"),
                "legacy 6-arg constructor must default consumeCast to false");
        assertTrue(source.contains(
                "this(fluid, amount, cast, result, resultTag, ticks, resultCount, preferredNamespaces, false);"),
                "legacy 8-arg constructor must default consumeCast to false");
        assertTrue(source.contains("this.consumeCast = consumeCast;"),
                "explicit 9-arg constructor must store consumeCast");
        assertTrue(source.contains("public boolean isConsumeCast()"),
                "CastingRecipe must expose isConsumeCast()");
        assertTrue(source.contains("ByteBufCodecs.BOOL.encode(buf, r.consumeCast);"),
                "stream codec must write consume_cast");
        assertTrue(source.contains("ByteBufCodecs.BOOL.decode(buf)"),
                "stream codec must read consume_cast");
    }

    @Test
    void batchLimitHonorsConsumeCast() {
        assertEquals(3, MoltenCoatingLogic.batchLimit(false, 3, 1),
                "reusable casts keep the normal batch size");
        assertEquals(0, MoltenCoatingLogic.batchLimit(false, 4, 0));
        assertEquals(1, MoltenCoatingLogic.batchLimit(true, 3, 1),
                "coating is capped by the available base items");
        assertEquals(2, MoltenCoatingLogic.batchLimit(true, 4, 2));
        assertEquals(4, MoltenCoatingLogic.batchLimit(true, 4, 8));
    }

    @Test
    void coatingRecipesMatchContractAndCannotProliferate() throws IOException {
        String source = readFirst(PROVIDER_PATHS);

        int helperStart = source.indexOf("private static void castingCoating");
        assertTrue(helperStart >= 0, "castingCoating helper is missing");
        int helperEnd = source.indexOf("\n    }", helperStart);
        assertTrue(helperEnd > helperStart, "castingCoating helper body is truncated");
        String helper = source.substring(helperStart, helperEnd);
        assertTrue(helper.contains("List.of(), true)"),
                "castingCoating must set consumeCast to true");
        assertTrue(helper.contains("new CastingRecipe("),
                "castingCoating must build a CastingRecipe");

        List<List<String>> parsed = outputCalls(source, "castingCoating");
        assertEquals(EXPECTED_COATINGS.size(), parsed.size(),
                "expected exactly " + EXPECTED_COATINGS.size() + " molten coating recipes");

        Map<String, Coating> actual = new LinkedHashMap<>();
        for (List<String> args : parsed) {
            assertEquals(8, args.size(), "unexpected castingCoating argument count: " + args);
            assertEquals("output", args.get(0));
            String name = unquote(args.get(1));
            Coating coating = new Coating(name, unquote(args.get(2)), Integer.parseInt(args.get(3)), args.get(4),
                    args.get(5), Integer.parseInt(args.get(6)), Integer.parseInt(args.get(7)));
            assertTrue(actual.put(name, coating) == null, "duplicate coating recipe: " + name);
        }

        for (Coating expected : EXPECTED_COATINGS) {
            Coating found = actual.get(expected.name());
            assertEquals(expected, found, "coating recipe mismatch for " + expected.name());
            assertTrue(found.amount() > 0, "molten amount must be positive: " + found.name());
            assertTrue(found.resultCount() >= 1, "result count must be positive: " + found.name());
            assertTrue(found.ticks() > 0, "ticks must be positive: " + found.name());
        }

        Set<String> meltableInputs = meltableInputs(source);
        for (Coating coating : EXPECTED_COATINGS) {
            assertFalse(meltableInputs.contains(coating.result()),
                    "coating output must not be meltable back (metal duplication): " + coating.name());
        }
    }

    /** Item expressions that have a melting/meltingFluid recipe, i.e. would return metal when melted. */
    private static Set<String> meltableInputs(String source) {
        Set<String> inputs = new LinkedHashSet<>();
        for (String call : List.of("melting", "meltingFluid")) {
            for (List<String> args : outputCalls(source, call)) {
                for (String arg : args) {
                    if (arg.startsWith("Ingredient.of(") && arg.endsWith(")")) {
                        inputs.add(arg.substring("Ingredient.of(".length(), arg.length() - 1));
                    }
                }
            }
        }
        return inputs;
    }
}
