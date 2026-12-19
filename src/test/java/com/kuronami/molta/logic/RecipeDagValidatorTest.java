package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeDagValidatorTest {

    private static Path generatedDir(String relative) {
        Path direct = Path.of("src", "generated", "resources").resolve(relative);
        if (Files.isDirectory(direct)) {
            return direct;
        }
        return Path.of("mod-183-molta", "src", "generated", "resources").resolve(relative);
    }

    private static final Set<String> BASE_ITEMS = Set.of(
            "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:gold_ingot",
            "minecraft:coal", "minecraft:charcoal",
            "minecraft:raw_iron", "minecraft:raw_copper", "minecraft:raw_gold",
            "molta:raw_tin", "molta:raw_lead",
            "molta:raw_tantalum", "molta:raw_palladium",
            "molta:tin_ore", "molta:deepslate_tin_ore", "molta:lead_ore", "molta:deepslate_lead_ore",
            "minecraft:stone", "minecraft:cobblestone", "minecraft:glass", "minecraft:stick",
            "minecraft:deepslate_bricks", "minecraft:iron_bars", "minecraft:leather",
            "minecraft:stone_bricks", "minecraft:gravel", "minecraft:sand",
            "minecraft:oak_planks", "minecraft:oak_log",
            "minecraft:water", "minecraft:lava", "minecraft:ice", "minecraft:blue_ice", "minecraft:lapis_lazuli",
            "minecraft:slime_ball",
            "minecraft:bone_meal", "minecraft:wheat", "minecraft:sweet_berries", "minecraft:wheat_seeds",
            "minecraft:glistering_melon_slice", "minecraft:red_mushroom", "minecraft:golden_carrot");

    private List<RecipeDagValidator.Recipe> loadRecipes() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = new java.util.ArrayList<>();
        recipes.addAll(RecipeDagValidator.load(generatedDir("data/molta/recipe")));
        recipes.addAll(RecipeDagValidator.load(generatedDir("data/minecraft/recipe")));
        return recipes;
    }

    private static Map<String, List<String>> tagMembers() {
        Map<String, List<String>> members = new HashMap<>(RecipeDagValidator.DEFAULT_TAG_MEMBERS);
        members.put("c:seeds", List.of("minecraft:wheat_seeds"));
        for (String metal : List.of("iron", "copper", "gold", "tin", "lead", "cast_iron",
                "bronze", "cinder_gold", "tantalum", "palladium", "moltanium")) {
            members.put("c:molten_" + metal, List.of("molta:molten_" + metal));
        }
        return members;
    }

    @Test
    void generatedRecipesWereLoaded() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = loadRecipes();
        assertTrue(recipes.size() >= 100,
                "expected the generated recipe set (>=100 files), got " + recipes.size());
        assertTrue(recipes.stream().anyMatch(r -> r.type().equals("molta:crushing")),
                "crushing recipes missing from generated output");
        assertTrue(recipes.stream().anyMatch(r -> r.type().equals("molta:rolling")),
                "rolling recipes missing from generated output");
        assertTrue(recipes.stream().anyMatch(r -> r.type().equals("molta:steam_smelting")),
                "steam smelting recipes missing from generated output");
        assertTrue(recipes.stream().anyMatch(r -> r.type().equals("molta:distilling")),
                "distilling recipes missing from generated output");
        assertTrue(recipes.stream().anyMatch(r -> r.type().equals("molta:quenching")),
                "quenching recipes missing from generated output");
        assertTrue(recipes.stream().anyMatch(r -> r.type().equals("molta:core_forging")),
                "core forging recipes missing from generated output");
    }

    @Test
    void noProgressionBreakingCycles() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = loadRecipes();
        var breaking = RecipeDagValidator.progressionBreakingCycles(recipes, BASE_ITEMS, tagMembers());
        assertTrue(breaking.isEmpty(),
                "progression-breaking recipe cycles (no entry from base resources): " + breaking);
    }

    @Test
    void coreItemsAreReachableFromBaseResources() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = loadRecipes();
        Set<String> reached = RecipeDagValidator.reachableItems(recipes, BASE_ITEMS, tagMembers());
        List<String> targets = List.of(
                "molta:smithing_hammer",
                "molta:water_intake",
                "molta:cast_iron_fluid_pipe",
                "molta:cast_iron_tank",
                "molta:steam_boiler",
                "molta:steam_crusher",
                "molta:steam_furnace",
                "molta:steam_roller",
                "molta:heavy_blast_door",
                "molta:bronze_block", "molta:bronze_casing", "molta:bronze_plate", "molta:bronze_gear",
                "molta:cinder_gold_ingot", "molta:cinder_gold_plate", "molta:cinder_gold_gear",
                "molta:magma_boiler",
                "molta:tantalum_ingot", "molta:palladium_ingot",
                "molta:tantalum_plate", "molta:tantalum_gear", "molta:tantalum_block",
                "molta:tantalum_casing",
                "molta:high_pressure_boiler_controller", "molta:high_pressure_boiler_vent",
                "molta:distillation_alembic", "molta:quenching_bath",
                "molta:catalyst_oil", "molta:geothermal_fuel",
                "molta:moltanium_ingot", "molta:moltanium_plate", "molta:parallel_chamber",
                "molta:buggy_supercharger",
                "molta:forged_glass",
                "molta:anchor_core", "molta:subterranean_relay", "molta:great_forge_press");
        for (String target : targets) {
            assertTrue(reached.contains(target), "unreachable from base resources: " + target);
        }
    }

    @Test
    void noShapedCraftingRecipeCollisions() throws IOException {
        Map<String, List<String>> seen = new LinkedHashMap<>();
        List<Path> dirs = List.of(
                generatedDir("data/molta/recipe"),
                generatedDir("data/minecraft/recipe"));
        int shapedCount = 0;
        for (Path dir : dirs) {
            if (!Files.isDirectory(dir)) {
                continue;
            }
            List<Path> files;
            try (Stream<Path> stream = Files.walk(dir)) {
                files = stream.filter(p -> p.getFileName().toString().endsWith(".json"))
                        .sorted(Comparator.comparing(Path::toString))
                        .toList();
            }
            for (Path file : files) {
                Object parsed = RecipeDagValidator.JsonParser.parse(Files.readString(file, StandardCharsets.UTF_8));
                if (!(parsed instanceof Map<?, ?> map)) {
                    continue;
                }
                if (!"minecraft:crafting_shaped".equals(map.get("type"))) {
                    continue;
                }
                shapedCount++;
                String signature = canonicalShapedSignature(map);
                String rel = dir.getParent().getParent().relativize(file).toString();
                seen.computeIfAbsent(signature, k -> new ArrayList<>()).add(rel);
            }
        }
        assertTrue(shapedCount >= 50, "expected >= 50 shaped crafting recipes, got " + shapedCount);
        List<String> collisions = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : seen.entrySet()) {
            if (entry.getValue().size() > 1) {
                collisions.add(entry.getValue() + " -> " + entry.getKey());
            }
        }
        assertTrue(collisions.isEmpty(),
                "shaped crafting recipes with identical normalized pattern and keys: " + collisions);
    }

    private static String canonicalShapedSignature(Map<?, ?> map) {
        Map<Character, String> keyNorm = new HashMap<>();
        if (map.get("key") instanceof Map<?, ?> keyMap) {
            for (Map.Entry<?, ?> entry : keyMap.entrySet()) {
                String k = String.valueOf(entry.getKey());
                if (k.length() == 1) {
                    keyNorm.put(k.charAt(0), canonicalIngredient(entry.getValue()));
                }
            }
        }
        List<String> rawRows = new ArrayList<>();
        if (map.get("pattern") instanceof List<?> pattern) {
            for (Object row : pattern) {
                if (row instanceof String s) {
                    rawRows.add(s);
                }
            }
        }
        int width = 0;
        for (String row : rawRows) {
            width = Math.max(width, row.length());
        }
        int height = rawRows.size();
        String[][] grid = new String[height][width];
        int minR = height, maxR = -1, minC = width, maxC = -1;
        for (int r = 0; r < height; r++) {
            String row = rawRows.get(r);
            for (int c = 0; c < width; c++) {
                char ch = c < row.length() ? row.charAt(c) : ' ';
                String token = ch == ' ' ? "" : keyNorm.getOrDefault(ch, "unknown:" + ch);
                grid[r][c] = token;
                if (!token.isEmpty()) {
                    minR = Math.min(minR, r);
                    maxR = Math.max(maxR, r);
                    minC = Math.min(minC, c);
                    maxC = Math.max(maxC, c);
                }
            }
        }
        if (maxR < minR || maxC < minC) {
            return "";
        }
        String forward = encodeGrid(grid, minR, maxR, minC, maxC, false);
        String mirrored = encodeGrid(grid, minR, maxR, minC, maxC, true);
        return forward.compareTo(mirrored) <= 0 ? forward : mirrored;
    }

    private static String encodeGrid(String[][] grid, int minR, int maxR, int minC, int maxC, boolean mirror) {
        StringBuilder sb = new StringBuilder();
        for (int r = minR; r <= maxR; r++) {
            if (r > minR) {
                sb.append('|');
            }
            for (int c = minC; c <= maxC; c++) {
                if (c > minC) {
                    sb.append(',');
                }
                int col = mirror ? (maxC - (c - minC)) : c;
                sb.append(grid[r][col]);
            }
        }
        return sb.toString();
    }

    private static String canonicalIngredient(Object node) {
        if (node instanceof Map<?, ?> m) {
            if (m.get("item") instanceof String item) {
                return "item:" + item;
            }
            if (m.get("tag") instanceof String tag) {
                return "tag:" + tag;
            }
            List<String> parts = new ArrayList<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                parts.add(e.getKey() + "=" + canonicalIngredient(e.getValue()));
            }
            parts.sort(Comparator.naturalOrder());
            return "{" + String.join(";", parts) + "}";
        }
        if (node instanceof List<?> list) {
            List<String> parts = new ArrayList<>();
            for (Object item : list) {
                parts.add(canonicalIngredient(item));
            }
            parts.sort(Comparator.naturalOrder());
            return "[" + String.join("+", parts) + "]";
        }
        return String.valueOf(node);
    }
}
