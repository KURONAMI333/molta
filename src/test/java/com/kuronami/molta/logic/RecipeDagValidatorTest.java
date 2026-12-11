package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
            "molta:tin_ore", "molta:deepslate_tin_ore", "molta:lead_ore", "molta:deepslate_lead_ore",
            "minecraft:stone", "minecraft:cobblestone", "minecraft:glass", "minecraft:stick",
            "minecraft:deepslate_bricks", "minecraft:iron_bars", "minecraft:leather",
            "minecraft:stone_bricks", "minecraft:gravel", "minecraft:sand",
            "minecraft:oak_planks", "minecraft:oak_log",
            "minecraft:water", "minecraft:ice", "minecraft:blue_ice", "minecraft:lapis_lazuli",
            "minecraft:blaze_powder", "minecraft:magma_cream", "minecraft:slime_ball",
            "minecraft:bone_meal", "minecraft:wheat", "minecraft:sweet_berries", "minecraft:wheat_seeds",
            "minecraft:glistering_melon_slice", "minecraft:red_mushroom", "minecraft:golden_carrot",
            // Core alloy ingot has no crafting recipe; it is produced only by
            // the magma core forge, so downstream progression starts from it.
            "molta:core_alloy_ingot");

    private List<RecipeDagValidator.Recipe> loadRecipes() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = new java.util.ArrayList<>();
        recipes.addAll(RecipeDagValidator.load(generatedDir("data/molta/recipe")));
        recipes.addAll(RecipeDagValidator.load(generatedDir("data/minecraft/recipe")));
        return recipes;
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
    }

    @Test
    void noProgressionBreakingCycles() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = loadRecipes();
        var breaking = RecipeDagValidator.progressionBreakingCycles(recipes, BASE_ITEMS);
        assertTrue(breaking.isEmpty(),
                "progression-breaking recipe cycles (no entry from base resources): " + breaking);
    }

    @Test
    void coreItemsAreReachableFromBaseResources() throws IOException {
        List<RecipeDagValidator.Recipe> recipes = loadRecipes();
        var tagMembers = new java.util.HashMap<>(RecipeDagValidator.DEFAULT_TAG_MEMBERS);
        tagMembers.put("c:seeds", List.of("minecraft:wheat_seeds"));
        Set<String> reached = RecipeDagValidator.reachableItems(recipes, BASE_ITEMS, tagMembers);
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
                "molta:magma_boiler", "molta:steam_assembler",
                "molta:hot_steel_ingot",
                "molta:tempered_blacksteel_ingot", "molta:tempered_blacksteel_plate",
                "molta:tempered_blacksteel_gear", "molta:tempered_blacksteel_block",
                "molta:blacksteel_casing",
                "molta:high_pressure_boiler_controller", "molta:high_pressure_boiler_vent",
                "molta:distillation_alembic", "molta:quenching_bath",
                "molta:catalyst_oil", "molta:blaze_fuel",
                "molta:core_alloy_plate", "molta:parallel_chamber", "molta:buggy_supercharger",
                "molta:forged_glass", "molta:precision_regulator",
                "molta:anchor_core", "molta:subterranean_relay", "molta:great_forge_press");
        for (String target : targets) {
            assertTrue(reached.contains(target), "unreachable from base resources: " + target);
        }
    }
}
