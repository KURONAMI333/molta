package com.kuronami.molta.logic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-Java contract checks for molten coating (consume_cast) casting recipes.
 * Reads the recipe source and the committed generated resource JSON so the
 * test runs without Minecraft bootstrap.
 */
class MoltenCoatingRecipeTest {

    private static final String CASTING_RECIPE_SOURCE =
            "src/main/java/com/kuronami/molta/recipe/CastingRecipe.java";
    private static final Path CASTING_DIR = Path.of("src/generated/resources/data/molta/recipes/casting");
    private static final Path MELTING_DIR = Path.of("src/generated/resources/data/molta/recipes/melting");

    private record Coating(String name, String metal, int amount, String castItem, String resultId,
            int resultCount, int ticks) {
    }

    private static final List<Coating> EXPECTED_COATINGS = List.of(
            new Coating("cast_iron_casing", "cast_iron", 432, "minecraft:polished_deepslate",
                    "molta:cast_iron_casing", 1, 100),
            new Coating("bronze_casing", "bronze", 576, "molta:cast_iron_casing",
                    "molta:bronze_casing", 1, 120),
            new Coating("copper_trimmed_deepslate_bricks", "copper", 144, "minecraft:deepslate_bricks",
                    "molta:copper_trimmed_deepslate_bricks", 2, 80),
            new Coating("bronze_fluid_pipe", "bronze", 36, "molta:cast_iron_fluid_pipe",
                    "molta:bronze_fluid_pipe", 1, 40),
            new Coating("bronze_item_pipe", "bronze", 24, "molta:cast_iron_item_pipe",
                    "molta:bronze_item_pipe", 1, 40),
            new Coating("cinder_gold_fluid_pipe", "cinder_gold", 36, "molta:bronze_fluid_pipe",
                    "molta:cinder_gold_fluid_pipe", 1, 50),
            new Coating("tantalum_casing_from_tantalum", "tantalum", 432, "molta:cast_iron_casing",
                    "molta:tantalum_casing", 1, 120),
            new Coating("tantalum_casing_from_palladium", "palladium", 432, "molta:cast_iron_casing",
                    "molta:tantalum_casing", 1, 120),
            new Coating("moltanium_tiles", "moltanium", 288, "minecraft:polished_blackstone",
                    "molta:moltanium_tiles", 4, 100),
            new Coating("moltanium_core_pillar", "moltanium", 144, "molta:cinder_gold_ingot",
                    "molta:moltanium_core_pillar", 2, 100),
            new Coating("golden_apple_coating", "gold", 576, "minecraft:apple",
                    "minecraft:golden_apple", 1, 100),
            new Coating("golden_carrot_coating", "gold", 96, "minecraft:carrot",
                    "minecraft:golden_carrot", 1, 80),
            new Coating("glistering_melon_coating", "gold", 96, "minecraft:melon_slice",
                    "minecraft:glistering_melon_slice", 1, 80),
            new Coating("lightning_rod_coating", "copper", 144, "minecraft:copper_ingot",
                    "minecraft:lightning_rod", 1, 80));

    private static String readSource(String path) throws IOException {
        Path file = Path.of(path);
        if (!Files.isRegularFile(file)) {
            throw new IOException("Source file not found: " + path);
        }
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    private static JsonObject readJson(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void consumeCastDefaultsToFalseInRecipeDefinition() throws IOException {
        String source = readSource(CASTING_RECIPE_SOURCE);
        assertTrue(source.contains("private final boolean consumeCast;"),
                "CastingRecipe must declare the consumeCast flag");
        assertTrue(source.contains("this(fluid, amount, cast, result, resultTag, ticks, 1, List.of(), false);"),
                "legacy 6-arg constructor must default consumeCast to false");
        assertTrue(source.contains(
                "this(fluid, amount, cast, result, resultTag, ticks, resultCount, preferredNamespaces, false);"),
                "legacy 8-arg constructor must default consumeCast to false");
        assertTrue(source.contains("this.consumeCast = consumeCast;"),
                "explicit constructor must store consumeCast");
        assertTrue(source.contains("public boolean isConsumeCast()"),
                "CastingRecipe must expose isConsumeCast()");
        assertTrue(source.contains("MoltaRecipeJsonHelper.getBoolean(json, \"consume_cast\", false)"),
                "JSON serializer must default consume_cast to false");
        assertTrue(source.contains("buf.writeBoolean(recipe.consumeCast);"),
                "network serializer must write consume_cast");
        assertTrue(source.contains("boolean consumeCast = buf.readBoolean();"),
                "network deserializer must read consume_cast");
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
        Map<String, Coating> actual = new LinkedHashMap<>();
        Set<String> consumeCastFiles = new LinkedHashSet<>();
        try (Stream<Path> files = Files.list(CASTING_DIR)) {
            List<Path> jsonFiles = files.filter(p -> p.getFileName().toString().endsWith(".json")).toList();
            for (Path file : jsonFiles) {
                JsonObject json = readJson(file);
                if (json.has("consume_cast") && json.get("consume_cast").getAsBoolean()) {
                    consumeCastFiles.add(file.getFileName().toString());
                }
            }
        }

        for (Coating expected : EXPECTED_COATINGS) {
            Path file = CASTING_DIR.resolve(expected.name() + ".json");
            assertTrue(Files.isRegularFile(file), "missing coating recipe JSON: " + expected.name());
            JsonObject json = readJson(file);

            assertEquals("molta:casting", json.get("type").getAsString(), "type for " + expected.name());
            assertTrue(json.has("consume_cast") && json.get("consume_cast").getAsBoolean(),
                    "coating recipe must set consume_cast true: " + expected.name());
            assertEquals("molta:molten_" + expected.metal(), json.get("fluid").getAsString(),
                    "fluid for " + expected.name());
            assertEquals(expected.amount(), json.get("amount").getAsInt(),
                    "molten amount for " + expected.name());
            assertEquals(expected.castItem(), json.getAsJsonObject("cast").get("item").getAsString(),
                    "cast item for " + expected.name());
            JsonObject result = json.getAsJsonObject("result");
            assertEquals(expected.resultId(), result.get("id").getAsString(),
                    "result item for " + expected.name());
            assertEquals(expected.resultCount(), result.get("count").getAsInt(),
                    "result count for " + expected.name());
            if (json.has("result_count")) {
                assertEquals(expected.resultCount(), json.get("result_count").getAsInt(),
                        "result_count for " + expected.name());
            }
            int ticks = json.has("ticks") ? json.get("ticks").getAsInt() : 80;
            assertEquals(expected.ticks(), ticks, "ticks for " + expected.name());

            assertTrue(actual.put(expected.name(), expected) == null,
                    "duplicate coating recipe: " + expected.name());
            assertTrue(expected.amount() > 0, "molten amount must be positive: " + expected.name());
            assertTrue(expected.resultCount() >= 1, "result count must be positive: " + expected.name());
            assertTrue(expected.ticks() > 0, "ticks must be positive: " + expected.name());
        }

        assertEquals(EXPECTED_COATINGS.size(), consumeCastFiles.size(),
                "expected exactly " + EXPECTED_COATINGS.size() + " molten coating recipes, found " + consumeCastFiles);
        for (Coating coating : EXPECTED_COATINGS) {
            assertTrue(consumeCastFiles.contains(coating.name() + ".json"),
                    "unexpected consume_cast recipe set: " + consumeCastFiles);
        }

        Set<String> meltableInputs = meltableInputs();
        for (Coating coating : EXPECTED_COATINGS) {
            assertFalse(meltableInputs.contains(coating.resultId()),
                    "coating output must not be meltable back (metal duplication): " + coating.name());
        }
    }

    /** Item ids used as inputs to any melting recipe, i.e. would return metal when melted. */
    private static Set<String> meltableInputs() throws IOException {
        Set<String> inputs = new LinkedHashSet<>();
        if (!Files.isDirectory(MELTING_DIR)) {
            return inputs;
        }
        try (Stream<Path> files = Files.list(MELTING_DIR)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith(".json")).toList()) {
                JsonObject json = readJson(file);
                if (json.has("input") && json.get("input").isJsonObject()) {
                    JsonObject input = json.getAsJsonObject("input");
                    if (input.has("item")) {
                        inputs.add(input.get("item").getAsString());
                    }
                }
            }
        }
        return inputs;
    }
}
