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
 * Loads generated recipe JSON for the 1.20.1 data format before handing it to
 * {@link RecipeDagValidator}: vanilla results use {@code {"item": ...}} or a
 * plain item string instead of the 1.21.1 {@code {"id": ...}} form.
 */
public final class VersionedRecipeLoader {

    private static final List<String> OUTPUT_FIELDS = List.of(
            "result", "result_item", "primary_output", "secondary_output", "output",
            "bonus_primary_nugget", "bonus_byproduct_nugget");

    private VersionedRecipeLoader() {
    }

    public static List<RecipeDagValidator.Recipe> load(Path... directories) throws IOException {
        return loadInternal(false, directories);
    }

    /**
     * Loads Forge 1.20.1 recipes and normalizes {@code forge:} tag prefixes to
     * {@code c:} so the loader-neutral DAG and molten-value policies can verify
     * the Forge recipe set independently of the Fabric set.
     */
    public static List<RecipeDagValidator.Recipe> loadForgeNormalized(Path... directories) throws IOException {
        return loadInternal(true, directories);
    }

    private static List<RecipeDagValidator.Recipe> loadInternal(boolean normalizeForgeTags, Path... directories)
            throws IOException {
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
                if (normalizeForgeTags) {
                    raw = raw.replace("\"forge:", "\"c:").replace("\"#forge:", "\"#c:");
                }
                String normalized = normalize(raw);
                recipes.add(RecipeDagValidator.parseRecipe(file.getFileName().toString(), normalized));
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
        for (String field : OUTPUT_FIELDS) {
            if (obj.has(field)) {
                obj.add(field, normalizeOutput(obj.get(field)));
            }
        }
        return obj.toString();
    }

    private static JsonElement normalizeOutput(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return element;
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            JsonObject converted = new JsonObject();
            converted.addProperty("id", element.getAsString());
            return converted;
        }
        if (element.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement child : element.getAsJsonArray()) {
                out.add(normalizeOutput(child));
            }
            return out;
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (!obj.has("id") && obj.has("item") && obj.get("item").isJsonPrimitive()) {
                obj.addProperty("id", obj.get("item").getAsString());
                obj.remove("item");
            }
        }
        return element;
    }
}
