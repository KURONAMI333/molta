package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
            "minecraft:magma_cream", "minecraft:slime_ball",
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
}
