package com.kuronami.molta.logic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoltenCoatingRecipeTest {

    private static Path generatedDir(String relative) {
        Path direct = Path.of("src", "generated", "resources").resolve(relative);
        if (Files.isDirectory(direct)) {
            return direct;
        }
        return Path.of("mod-183-molta", "src", "generated", "resources").resolve(relative);
    }

    private static Path sourceFile(String relative) {
        Path direct = Path.of("src", "main", "java").resolve(relative);
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        Path module = Path.of("common", "src", "main", "java").resolve(relative);
        if (Files.isRegularFile(module)) {
            return module;
        }
        Path common = Path.of("mc-26.x", "common", "src", "main", "java").resolve(relative);
        if (Files.isRegularFile(common)) {
            return common;
        }
        return Path.of("mod-183-molta", "mc-26.x", "common", "src", "main", "java").resolve(relative);
    }

    @Test
    void consumeCastDefaultsToFalseInRecipeSource() throws IOException {
        String source = Files.readString(
                sourceFile("com/kuronami/molta/recipe/CastingRecipe.java"), StandardCharsets.UTF_8);
        assertTrue(source.contains("private final boolean consumeCast;"));
        assertTrue(source.contains("List.of(), false)"));
        assertTrue(source.contains("Codec.BOOL.optionalFieldOf(\"consume_cast\", false)"));
        assertTrue(source.contains("public boolean isConsumeCast()"));
        assertFalse(source.contains("this.consumeCast = true;"));
    }

    @Test
    void batchLimitHonorsConsumedAndReusableCasts() {
        assertEquals(0, MoltenCoatingLogic.batchLimit(true, 0, 10));
        assertEquals(8, MoltenCoatingLogic.batchLimit(true, 8, 10));
        assertEquals(4, MoltenCoatingLogic.batchLimit(true, 8, 4));
        assertEquals(0, MoltenCoatingLogic.batchLimit(true, 5, 0));
        assertEquals(8, MoltenCoatingLogic.batchLimit(false, 8, 10));
        assertEquals(8, MoltenCoatingLogic.batchLimit(false, 8, 1));
        assertEquals(0, MoltenCoatingLogic.batchLimit(false, 8, 0));
        assertEquals(0, MoltenCoatingLogic.batchLimit(false, 0, 10));
    }

    private record Expected(String fluid, int amount, String cast, String result, int count, int ticks) {
    }

    private static Map<String, Expected> expectedRecipes() {
        Map<String, Expected> map = new LinkedHashMap<>();
        map.put("cast_iron_casing", new Expected("molta:molten_cast_iron", 432,
                "minecraft:polished_deepslate", "molta:cast_iron_casing", 1, 100));
        map.put("bronze_casing", new Expected("molta:molten_bronze", 576,
                "molta:cast_iron_casing", "molta:bronze_casing", 1, 120));
        map.put("copper_trimmed_deepslate_bricks", new Expected("molta:molten_copper", 144,
                "minecraft:deepslate_bricks", "molta:copper_trimmed_deepslate_bricks", 2, 80));
        map.put("bronze_fluid_pipe", new Expected("molta:molten_bronze", 36,
                "molta:cast_iron_fluid_pipe", "molta:bronze_fluid_pipe", 1, 40));
        map.put("bronze_item_pipe", new Expected("molta:molten_bronze", 24,
                "molta:cast_iron_item_pipe", "molta:bronze_item_pipe", 1, 40));
        map.put("cinder_gold_fluid_pipe", new Expected("molta:molten_cinder_gold", 36,
                "molta:bronze_fluid_pipe", "molta:cinder_gold_fluid_pipe", 1, 50));
        map.put("tantalum_casing_from_tantalum", new Expected("molta:molten_tantalum", 432,
                "molta:cast_iron_casing", "molta:tantalum_casing", 1, 120));
        map.put("tantalum_casing_from_palladium", new Expected("molta:molten_palladium", 432,
                "molta:cast_iron_casing", "molta:tantalum_casing", 1, 120));
        map.put("moltanium_tiles", new Expected("molta:molten_moltanium", 288,
                "minecraft:polished_blackstone", "molta:moltanium_tiles", 4, 100));
        map.put("moltanium_core_pillar", new Expected("molta:molten_moltanium", 144,
                "molta:cinder_gold_ingot", "molta:moltanium_core_pillar", 2, 100));
        map.put("golden_apple_coating", new Expected("molta:molten_gold", 576,
                "minecraft:apple", "minecraft:golden_apple", 1, 100));
        map.put("golden_carrot_coating", new Expected("molta:molten_gold", 96,
                "minecraft:carrot", "minecraft:golden_carrot", 1, 80));
        map.put("glistering_melon_coating", new Expected("molta:molten_gold", 96,
                "minecraft:melon_slice", "minecraft:glistering_melon_slice", 1, 80));
        map.put("lightning_rod_coating", new Expected("molta:molten_copper", 144,
                "minecraft:copper_ingot", "minecraft:lightning_rod", 1, 80));
        return map;
    }

    @Test
    void generatedCoatingRecipesMatchTable() throws IOException {
        Path dir = generatedDir("data/molta/recipe/casting");
        for (Map.Entry<String, Expected> entry : expectedRecipes().entrySet()) {
            Path file = dir.resolve(entry.getKey() + ".json");
            assertTrue(Files.isRegularFile(file), "missing coating recipe " + file);
            JsonObject obj = JsonParser.parseString(
                    Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            Expected exp = entry.getValue();
            assertEquals("molta:casting", obj.get("type").getAsString());
            assertEquals(exp.fluid(), obj.get("fluid").getAsString());
            assertEquals(exp.amount(), obj.get("amount").getAsInt());
            assertEquals(exp.cast(), obj.get("cast").getAsString());
            assertTrue(obj.get("consume_cast").getAsBoolean());
            int actualTicks = obj.has("ticks") ? obj.get("ticks").getAsInt() : 80;
            assertEquals(exp.ticks(), actualTicks);
            JsonObject result = obj.getAsJsonObject("result");
            assertEquals(exp.result(), result.get("id").getAsString());
            assertEquals(exp.count(), result.get("count").getAsInt());
        }
    }
}
