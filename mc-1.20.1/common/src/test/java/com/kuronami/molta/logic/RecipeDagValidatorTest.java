package com.kuronami.molta.logic;

import com.google.gson.Gson;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeDagValidatorTest {

    private static Path generatedDir(String relative) {
        Path direct = Path.of("src", "generated", "resources").resolve(relative);
        if (Files.isDirectory(direct)) {
            return direct;
        }
        return Path.of("mod-183-molta", "src", "generated", "resources").resolve(relative);
    }

    /**
     * Recipe directories for the 1.20.1 band: common holds the plain recipes,
     * while loader-tagged recipes (c: / forge: tags and conditions) are split
     * into the loaders' generated resources. The Fabric copy keeps the c: tag
     * ids the audit policy models; Forge mirrors the same set with forge: tags.
     */
    private static List<Path> recipeDirs(String relative) {
        return recipeDirs(relative, "fabric");
    }

    private static List<Path> recipeDirs(String relative, String loader) {
        List<Path> dirs = new ArrayList<>();
        Path common = generatedDir(relative);
        if (Files.isDirectory(common)) {
            dirs.add(common);
        }
        for (Path base : List.of(
                Path.of("..", loader, "src", "generated", "resources"),
                Path.of(loader, "src", "generated", "resources"),
                Path.of("mc-1.20.1", loader, "src", "generated", "resources"))) {
            Path candidate = base.resolve(relative);
            if (Files.isDirectory(candidate)) {
                dirs.add(candidate);
                break;
            }
        }
        return dirs;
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
        List<Path> dirs = new ArrayList<>();
        dirs.addAll(recipeDirs("data/molta/recipes", "fabric"));
        dirs.addAll(recipeDirs("data/minecraft/recipes", "fabric"));
        return VersionedRecipeLoader.load(dirs.toArray(Path[]::new));
    }

    private List<RecipeDagValidator.Recipe> loadForgeRecipes() throws IOException {
        List<Path> dirs = new ArrayList<>();
        dirs.addAll(recipeDirs("data/molta/recipes", "forge"));
        dirs.addAll(recipeDirs("data/minecraft/recipes", "forge"));
        return VersionedRecipeLoader.loadForgeNormalized(dirs.toArray(Path[]::new));
    }

    private static final List<String> WASH_METALS = List.of("iron", "copper", "gold", "tin", "lead");

    /** Vanilla metals whose ingot/nugget/block ids live in the minecraft namespace. */
    private static final Set<String> VANILLA_METALS = Set.of("iron", "copper", "gold");

    private static String ingotId(String metal) {
        return (VANILLA_METALS.contains(metal) ? "minecraft:" : "molta:") + metal + "_ingot";
    }

    private static String nuggetId(String metal) {
        return (VANILLA_METALS.contains(metal) && !metal.equals("copper") ? "minecraft:" : "molta:")
                + metal + "_nugget";
    }

    private static String blockId(String metal) {
        return (VANILLA_METALS.contains(metal) ? "minecraft:" : "molta:") + metal + "_block";
    }

    private static String rawId(String metal) {
        return VANILLA_METALS.contains(metal) ? "minecraft:raw_" + metal : "molta:raw_" + metal;
    }

    private static Set<String> trackedMetalItems() {
        Set<String> items = new java.util.TreeSet<>();
        items.add("minecraft:raw_iron_block");
        items.add("minecraft:raw_copper_block");
        items.add("minecraft:raw_gold_block");
        items.add("molta:raw_tin_block");
        items.add("molta:raw_lead_block");
        for (String metal : WASH_METALS) {
            items.add(ingotId(metal));
            items.add(nuggetId(metal));
            items.add(blockId(metal));
            items.add(rawId(metal));
            items.add("molta:" + metal + "_dust");
        }
        return items;
    }

    private static Map<String, List<String>> tagMembers() {
        Map<String, List<String>> members = new HashMap<>(RecipeDagValidator.DEFAULT_TAG_MEMBERS);
        members.put("c:seeds", List.of("minecraft:wheat_seeds"));
        for (String metal : List.of("iron", "copper", "gold", "tin", "lead", "cast_iron",
                "bronze", "cinder_gold", "tantalum", "palladium", "moltanium")) {
            members.put("molta:molten_" + metal, List.of("molta:molten_" + metal));
        }
        for (String metal : WASH_METALS) {
            members.put("c:ingots/" + metal, List.of(ingotId(metal)));
            members.put("c:nuggets/" + metal, List.of(nuggetId(metal)));
            members.put("c:storage_blocks/" + metal, List.of(blockId(metal)));
            members.put("c:raw_materials/" + metal, List.of(rawId(metal)));
            members.put("c:dusts/" + metal, List.of("molta:" + metal + "_dust"));
            members.put("c:storage_blocks/raw_" + metal,
                    List.of(VANILLA_METALS.contains(metal) ? "minecraft:raw_" + metal + "_block"
                            : "molta:raw_" + metal + "_block"));
        }
        return members;
    }

    /**
     * Vanilla nugget/ingot/block storage recipes for the metals whose conversion
     * recipes are not emitted into this mod's generated data (iron and gold nuggets,
     * vanilla metal blocks). They are 1:1 or 9:1 neutral, as in the vanilla recipes.
     */
    private static List<RecipeDagValidator.Recipe> vanillaMetalStorageRecipes() {
        List<RecipeDagValidator.Recipe> recipes = new ArrayList<>();
        for (String metal : WASH_METALS) {
            if (metal.equals("iron") || metal.equals("gold")) {
                recipes.add(syntheticMassRecipe("vanilla_" + metal + "_ingot_from_nuggets.json",
                        "minecraft:crafting_shapeless",
                        Map.of(nuggetId(metal), 9), Map.of(), Map.of(ingotId(metal), 1.0)));
                recipes.add(syntheticMassRecipe("vanilla_" + metal + "_nugget_from_ingot.json",
                        "minecraft:crafting_shapeless",
                        Map.of(ingotId(metal), 1), Map.of(), Map.of(nuggetId(metal), 9.0)));
            }
            if (VANILLA_METALS.contains(metal)) {
                recipes.add(syntheticMassRecipe("vanilla_" + metal + "_block.json",
                        "minecraft:crafting_shaped",
                        Map.of(ingotId(metal), 9), Map.of(), Map.of(blockId(metal), 1.0)));
                recipes.add(syntheticMassRecipe("vanilla_" + metal + "_ingot_from_block.json",
                        "minecraft:crafting_shapeless",
                        Map.of(blockId(metal), 1), Map.of(), Map.of(ingotId(metal), 9.0)));
            }
        }
        return recipes;
    }

    private static RecipeDagValidator.Recipe syntheticMassRecipe(String id, String type,
            Map<String, Integer> inputCounts, Map<String, Integer> tagInputCounts,
            Map<String, Double> expectedOutputs) {
        Map<String, Integer> outputCounts = new LinkedHashMap<>();
        expectedOutputs.forEach((item, count) -> outputCounts.put(item, (int) Math.max(1, Math.round(count))));
        return new RecipeDagValidator.Recipe(id, type, Set.copyOf(inputCounts.keySet()),
                Set.copyOf(tagInputCounts.keySet()), Set.copyOf(expectedOutputs.keySet()),
                Map.copyOf(inputCounts), Map.copyOf(outputCounts), Map.of(), Map.of(),
                Map.copyOf(tagInputCounts), Map.copyOf(expectedOutputs));
    }

    @Test
    void metalWashingRecipesAcceptRawOreOnly() throws IOException {
        List<RecipeDagValidator.Recipe> washing = loadRecipes().stream()
                .filter(r -> r.type().equals("molta:washing"))
                .toList();
        for (String metal : WASH_METALS) {
            String dust = "molta:" + metal + "_dust";
            String rawTag = "c:raw_materials/" + metal;
            List<RecipeDagValidator.Recipe> matching = washing.stream()
                    .filter(r -> r.expectedOutputCounts().containsKey(dust))
                    .toList();
            assertEquals(1, matching.size(), "expected exactly one washing recipe for " + metal);
            RecipeDagValidator.Recipe recipe = matching.get(0);
            assertEquals(Set.of(rawTag), recipe.tagInputs(),
                    metal + " washing must take only the raw ore tag");
            assertTrue(recipe.inputs().isEmpty(),
                    metal + " washing must not take a concrete dust item: " + recipe.inputs());
            assertEquals(1.0, recipe.expectedOutputCounts().getOrDefault(dust, 0.0), 1.0e-9,
                    metal + " washing must output 1 dust");
            double sameNuggets = recipe.expectedOutputCounts().getOrDefault(nuggetId(metal), 0.0);
            double byproductNuggets = recipe.expectedOutputCounts().entrySet().stream()
                    .filter(e -> !e.getKey().equals(dust) && !e.getKey().equals(nuggetId(metal)))
                    .mapToDouble(Map.Entry::getValue).sum();
            assertTrue(sameNuggets >= 5.0,
                    metal + " washing expected same-metal nuggets >= 5, got " + sameNuggets);
            double expectedIngots = 1.0 + (sameNuggets + byproductNuggets) / 9.0;
            assertTrue(expectedIngots > 1.5,
                    metal + " washing expected yield " + expectedIngots
                            + " must beat the Tier 1 crusher (1.5 ingots)");
            assertTrue(expectedIngots < 2.0,
                    metal + " washing expected yield " + expectedIngots + " should stay below 2.0 ingots");
            assertFalse(recipe.tagInputs().stream().anyMatch(t -> t.startsWith("c:dusts/")),
                    metal + " washing must never take dust tags: " + recipe.tagInputs());
        }
        for (RecipeDagValidator.Recipe recipe : washing) {
            assertFalse(recipe.tagInputs().stream().anyMatch(t -> t.startsWith("c:dusts/")),
                    "no washing recipe may accept a dust tag: " + recipe.tagInputs());
        }
    }

    @Test
    void noProfitableMetalConversionCycles() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = new ArrayList<>(loadRecipes());
        recipes.addAll(vanillaMetalStorageRecipes());
        List<String> cycles = RecipeDagValidator.profitableConversionCycles(
                recipes, trackedMetalItems(), tagMembers());
        assertTrue(cycles.isEmpty(), "net-positive metal conversion cycle (infinite metal): " + cycles);
    }

    @Test
    void forgeLoaderRecipesMatchFabricCountAndHaveNoCycles() throws IOException {
        List<RecipeDagValidator.Recipe> fabricRecipes = loadRecipes();
        List<RecipeDagValidator.Recipe> forgeRecipes = new ArrayList<>(loadForgeRecipes());
        assertEquals(fabricRecipes.size(), forgeRecipes.size(),
                "Forge 1.20.1 recipe set must mirror Fabric 1.20.1 recipe count");
        forgeRecipes.addAll(vanillaMetalStorageRecipes());
        List<String> cycles = RecipeDagValidator.profitableConversionCycles(
                forgeRecipes, trackedMetalItems(), tagMembers());
        assertTrue(cycles.isEmpty(), "Forge 1.20.1 net-positive metal conversion cycle: " + cycles);
    }

    @Test
    void profitableCycleDetectorCatchesWashingDustLoop() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = new ArrayList<>(loadRecipes());
        recipes.addAll(vanillaMetalStorageRecipes());
        recipes.add(syntheticMassRecipe("synthetic_old_iron_washing.json", "molta:washing",
                Map.of("molta:iron_dust", 1), Map.of(),
                Map.of("molta:iron_dust", 1.0,
                        "minecraft:iron_nugget", 0.66,
                        "molta:tin_nugget", 0.66)));
        List<String> cycles = RecipeDagValidator.profitableConversionCycles(
                recipes, trackedMetalItems(), tagMembers());
        assertFalse(cycles.isEmpty(),
                "detector must flag a dust -> dust + nugget -> ingot -> dust loop");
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
        List<Path> dirs = new ArrayList<>();
        dirs.addAll(recipeDirs("data/molta/recipes"));
        dirs.addAll(recipeDirs("data/minecraft/recipes"));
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

    private static final List<String> MACHINE_RECIPE_TYPES = List.of(
            "molta:crushing", "molta:sawing", "molta:washing", "molta:rolling",
            "molta:steam_smelting", "molta:quenching", "molta:distilling",
            "molta:casting", "molta:alloying");

    @Test
    void allMachineRecipesHaveNoAmbiguousInputCollision() throws Exception {
        Gson gson = new Gson();
        List<String> collisions = new ArrayList<>();
        int checked = 0;
        for (String loader : List.of("fabric", "forge")) {
            List<Path> dirs = recipeDirs("data/molta/recipes", loader);
            assertFalse(dirs.isEmpty(), "recipe directory not found for " + loader);
            for (String type : MACHINE_RECIPE_TYPES) {
                Map<String, String> seen = new HashMap<>();
                int typeCount = 0;
                for (Path recipeRoot : dirs) {
                    List<Path> files;
                    try (Stream<Path> stream = Files.walk(recipeRoot)) {
                        files = stream.filter(p -> p.toString().endsWith(".json")).sorted().toList();
                    }
                    for (Path file : files) {
                        Map<?, ?> obj = gson.fromJson(Files.readString(file, StandardCharsets.UTF_8), Map.class);
                        if (!type.equals(obj.get("type"))) {
                            continue;
                        }
                        String key = machineInputSignature(type, obj);
                        String rel = recipeRoot.relativize(file).toString();
                        String prev = seen.putIfAbsent(key, rel);
                        if (prev != null) {
                            collisions.add(loader + ":" + type + " " + key + " -> " + prev + " vs " + rel);
                        }
                        typeCount++;
                    }
                }
                assertTrue(typeCount > 0, "no recipes found for machine type " + type + " (" + loader + ")");
                checked += typeCount;
            }
        }
        assertTrue(collisions.isEmpty(),
                "Ambiguous same-machine input collisions: " + collisions);
        assertTrue(checked >= 250, "expected >= 250 machine recipes checked, got " + checked);
    }

    private static String machineInputSignature(String type, Map<?, ?> obj) {
        return switch (type) {
            case "molta:crushing", "molta:sawing", "molta:washing" ->
                    "input=" + canonicalIngredient(obj.get("input"));
            case "molta:rolling" -> {
                Object input = obj.containsKey("input") ? obj.get("input") : obj.get("ingredient");
                int count = obj.get("input_count") instanceof Number n ? n.intValue() : 1;
                yield "input=" + canonicalIngredient(input) + "|count=" + count;
            }
            case "molta:steam_smelting" -> {
                int secondaryCount = obj.get("secondary_count") instanceof Number n ? n.intValue() : 0;
                String secondary = secondaryCount > 0
                        ? canonicalIngredient(obj.get("secondary_ingredient"))
                        : "none";
                yield "primary=" + canonicalIngredient(obj.get("primary_ingredient"))
                        + "|secondary=" + secondary;
            }
            case "molta:quenching" ->
                    "input=" + canonicalIngredient(obj.get("input"))
                            + "|fluid=" + fluidId(obj.get("quench_fluid"));
            case "molta:casting" ->
                    "fluid=" + obj.get("fluid") + "|cast=" + canonicalIngredient(obj.get("cast"));
            case "molta:distilling" -> {
                int bCount = obj.get("input_b_count") instanceof Number n ? n.intValue() : 0;
                String inputB = bCount > 0 ? canonicalIngredient(obj.get("input_b")) : "none";
                yield "a=" + canonicalIngredient(obj.get("input_a")) + "|b=" + inputB
                        + "|fluid=" + fluidId(obj.get("input_fluid"));
            }
            case "molta:alloying" -> {
                String a = String.valueOf(obj.get("input_a"));
                String b = String.valueOf(obj.get("input_b"));
                yield "a=" + (a.compareTo(b) <= 0 ? a : b) + "|b=" + (a.compareTo(b) <= 0 ? b : a);
            }
            default -> throw new IllegalArgumentException("not a machine recipe type: " + type);
        };
    }

    private static String fluidId(Object node) {
        if (node instanceof Map<?, ?> m && m.get("id") instanceof String id) {
            return id;
        }
        return String.valueOf(node);
    }

    private static Map<String, List<String>> fixtureTagMembers() {
        Map<String, List<String>> members = new HashMap<>(tagMembers());
        members.put("c:dusts/coal", List.of("molta:coal_dust"));
        members.put("c:gems/certus_quartz", List.of("ae2:certus_quartz_crystal"));
        members.put("c:dusts/certus_quartz", List.of("ae2:certus_quartz_dust"));
        return members;
    }

    private static Set<String> fixtureTrackedItems() {
        Set<String> items = new java.util.TreeSet<>(trackedMetalItems());
        items.addAll(List.of(
                "minecraft:blaze_rod", "minecraft:blaze_powder",
                "immersiveengineering:dust_sulfur",
                "minecraft:coal", "minecraft:charcoal", "molta:coal_dust",
                "ae2:certus_quartz_crystal", "ae2:certus_quartz_dust"));
        return items;
    }

    private static List<RecipeDagValidator.Recipe> externalReverseConversionFixtures() {
        List<RecipeDagValidator.Recipe> fixtures = new ArrayList<>();
        // Immersive Engineering crusher: blaze rod -> 4 blaze powder (+ 50% sulfur dust).
        fixtures.add(syntheticMassRecipe("fixture_ie_crusher_blaze_rod.json",
                "immersiveengineering:crusher",
                Map.of("minecraft:blaze_rod", 1), Map.of(),
                Map.of("minecraft:blaze_powder", 4.0,
                        "immersiveengineering:dust_sulfur", 0.5)));
        // Create crushing/compacting: coal -> coal dust (via c:dusts/coal) -> coal.
        fixtures.add(syntheticMassRecipe("fixture_create_crushing_coal.json",
                "create:crushing",
                Map.of("minecraft:coal", 1), Map.of(),
                Map.of("molta:coal_dust", 1.0)));
        fixtures.add(syntheticMassRecipe("fixture_create_compacting_coal.json",
                "create:compacting",
                Map.of(), Map.of("c:dusts/coal", 1),
                Map.of("minecraft:coal", 1.0)));
        // AE2 certus quartz crystal -> certus quartz dust 1:1.
        fixtures.add(syntheticMassRecipe("fixture_ae2_quartz_crushing.json",
                "ae2:crushing",
                Map.of("ae2:certus_quartz_crystal", 1), Map.of(),
                Map.of("ae2:certus_quartz_dust", 1.0)));
        return fixtures;
    }

    @Test
    void externalReverseConversionFixturesDoNotCreateProfitableCycles() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = new ArrayList<>(loadRecipes());
        recipes.addAll(vanillaMetalStorageRecipes());
        recipes.addAll(externalReverseConversionFixtures());
        List<String> cycles = RecipeDagValidator.profitableConversionCycles(
                recipes, fixtureTrackedItems(), fixtureTagMembers());
        assertTrue(cycles.isEmpty(),
                "external mod reverse conversion created a net-positive cycle: " + cycles);
    }

    @Test
    void externalFixtureDetectorCatchesProfitableGain() throws IOException {
        // Control: a fixture returning 2 crystals per dust must be flagged, proving
        // the external fixtures above actually enter the conversion graph.
        List<RecipeDagValidator.Recipe> recipes = new ArrayList<>(loadRecipes());
        recipes.addAll(externalReverseConversionFixtures());
        recipes.add(syntheticMassRecipe("fixture_ae2_reverse_dust_to_crystal.json",
                "ae2:crushing",
                Map.of("ae2:certus_quartz_dust", 1), Map.of(),
                Map.of("ae2:certus_quartz_crystal", 2.0)));
        List<String> cycles = RecipeDagValidator.profitableConversionCycles(
                recipes, fixtureTrackedItems(), fixtureTagMembers());
        assertFalse(cycles.isEmpty(), "detector must flag a profitable external reverse conversion");
    }

    @Test
    void quenchingInputCountIsParsedWithDefaultOne() {
        String template = """
                {"type":"molta:quenching","input":{"item":"minecraft:iron_ingot"},
                 "quench_fluid":{"id":"minecraft:water","amount":100},
                 "result":{"id":"molta:iron_plate","count":1}}
                """;
        RecipeDagValidator.Recipe defaulted = RecipeDagValidator.parseRecipe("quench_default.json", template);
        assertEquals(1, defaulted.inputCounts().get("minecraft:iron_ingot"),
                "quenching input_count omitted must default to 1");
        String counted = template.replace("\"type\":\"molta:quenching\",",
                "\"type\":\"molta:quenching\",\"input_count\":2,");
        RecipeDagValidator.Recipe withCount = RecipeDagValidator.parseRecipe("quench_two.json", counted);
        assertEquals(2, withCount.inputCounts().get("minecraft:iron_ingot"),
                "quenching input_count must be read from JSON");
    }

    @Test
    void meltingRecipesNeverUseExternalGearTags() throws Exception {
        List<String> offenders = new ArrayList<>();
        int recipeCount = 0;
        for (String loader : List.of("fabric", "forge")) {
            for (Path recipeRoot : recipeDirs("data/molta/recipes/melting", loader)) {
                try (var stream = Files.walk(recipeRoot)) {
                    for (Path file : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                        String content = Files.readString(file, StandardCharsets.UTF_8);
                        recipeCount++;
                        if (content.contains("c:gears/") || content.contains("forge:gears/")) {
                            offenders.add(loader + ":" + recipeRoot.relativize(file).toString());
                        }
                    }
                }
            }
        }
        assertTrue(recipeCount > 0, "melting recipe directory not found");
        assertTrue(offenders.isEmpty(), "Melting recipes must not melt external gear tags (4x IE dupe): " + offenders);
    }
}
