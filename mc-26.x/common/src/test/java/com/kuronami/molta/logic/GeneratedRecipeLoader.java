package com.kuronami.molta.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Loads generated 26.x recipe JSON for {@link RecipeDagValidator}. In the
 * 26.x data format ingredients are plain strings ({@code "minecraft:iron_ingot"},
 * {@code "#c:ingots/bronze"}) instead of the 1.21.1 {@code {"item": ...}} /
 * {@code {"tag": ...}} objects, so each ingredient position is normalized to
 * the object form the validator parses.
 */
public final class GeneratedRecipeLoader {

    /** Top-level fields that always hold an ingredient in the 26.x formats. */
    private static final List<String> INGREDIENT_FIELDS = List.of(
            "ingredient", "input", "cast", "primary_ingredient", "secondary_ingredient");

    private GeneratedRecipeLoader() {
    }

    public static List<RecipeDagValidator.Recipe> load(Path... directories) throws IOException {
        List<RecipeDagValidator.Recipe> recipes = new ArrayList<>();
        for (Path directory : directories) {
            if (directory == null || !Files.isDirectory(directory)) {
                continue;
            }
            List<Path> files;
            try (Stream<Path> stream = Files.walk(directory)) {
                files = stream.filter(p -> p.getFileName().toString().endsWith(".json"))
                        .sorted(Comparator.comparing(Path::toString))
                        .toList();
            } catch (java.nio.file.NoSuchFileException absent) {
                continue;
            }
            for (Path file : files) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                recipes.add(RecipeDagValidator.parseRecipe(file.getFileName().toString(), normalize(raw)));
            }
        }
        return recipes;
    }

    static String normalize(String text) {
        JsonElement root = JsonParser.parseString(text);
        if (!root.isJsonObject()) {
            return text;
        }
        JsonObject obj = root.getAsJsonObject();
        for (String field : INGREDIENT_FIELDS) {
            if (obj.has(field)) {
                obj.add(field, normalizeIngredient(obj.get(field)));
            }
        }
        if (obj.has("key") && obj.get("key").isJsonObject()) {
            JsonObject key = obj.getAsJsonObject("key");
            for (String keyChar : key.keySet()) {
                key.add(keyChar, normalizeIngredient(key.get(keyChar)));
            }
        }
        if (obj.has("ingredients")) {
            obj.add("ingredients", normalizeIngredient(obj.get("ingredients")));
        }
        String type = obj.has("type") ? obj.get("type").getAsString() : "";
        if ("molta:distilling".equals(type)) {
            // Distilling input_a/input_b are item ingredients; alloying's are fluid tags.
            for (String field : List.of("input_a", "input_b")) {
                if (obj.has(field)) {
                    obj.add(field, normalizeIngredient(obj.get(field)));
                }
            }
        }
        return obj.toString();
    }

    private static JsonElement normalizeIngredient(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return element;
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            return normalizeId(element.getAsString());
        }
        if (element.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement child : element.getAsJsonArray()) {
                out.add(normalizeIngredient(child));
            }
            return out;
        }
        return element;
    }

    private static JsonElement normalizeId(String raw) {
        JsonObject converted = new JsonObject();
        if (raw.startsWith("#")) {
            converted.addProperty("tag", raw.substring(1));
        } else {
            converted.addProperty("item", raw);
        }
        return converted;
    }
}
