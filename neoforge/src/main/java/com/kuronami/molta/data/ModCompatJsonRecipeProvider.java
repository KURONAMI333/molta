package com.kuronami.molta.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Generates mod-specific external-ID compat recipes guarded by mod_loaded conditions,
 * without requiring target mods on the datagen classpath.
 * Fabric load_conditions are mirrored automatically by tools/sync_version_resources.py.
 */
public class ModCompatJsonRecipeProvider implements DataProvider {
    private final PackOutput.PathProvider recipePaths;

    public ModCompatJsonRecipeProvider(PackOutput output) {
        this.recipePaths = output.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cached) {
        List<CompletableFuture<?>> futures = new ArrayList<>();

        // Create: Andesite + 16 mB molten iron or zinc (exact 1 nugget parity) -> Andesite Alloy
        futures.add(save(cached, "compat/create/andesite_alloy_from_iron",
                quenching("create", "minecraft:andesite", "molta:molten_iron", 16, "create:andesite_alloy", 1, 60)));
        futures.add(save(cached, "compat/create/andesite_alloy_from_zinc",
                quenching("create", "minecraft:andesite", "molta:molten_zinc", 16, "create:andesite_alloy", 1, 60)));

        // AE2: Sky Stone Block -> 1 Sky Dust (exact 1:1 parity with AE2 Inscriber)
        futures.add(save(cached, "compat/ae2/sky_stone_crushing",
                crushing("ae2", "ae2:sky_stone_block", "ae2:sky_dust", 1, 100)));

        // Farmer's Delight: Rice Panicle -> Rice + Straw, Cabbage -> 2 Cabbage Leaf (Saw)
        futures.add(save(cached, "compat/farmersdelight/rice_panicle_sawing",
                sawing("farmersdelight", "farmersdelight:rice_panicle",
                        "farmersdelight:rice", 1, "farmersdelight:straw", 1, 1.0F, 40)));
        futures.add(save(cached, "compat/farmersdelight/cabbage_sawing",
                sawing("farmersdelight", "farmersdelight:cabbage",
                        "farmersdelight:cabbage_leaf", 2, null, 0, 0.0F, 30)));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private CompletableFuture<?> save(CachedOutput cached, String relPath, JsonObject json) {
        Path path = recipePaths.json(ResourceLocation.fromNamespaceAndPath(Molta.MODID, relPath));
        return DataProvider.saveStable(cached, json, path);
    }

    private static JsonObject withModLoaded(String modId) {
        JsonObject root = new JsonObject();
        JsonArray neo = new JsonArray();
        JsonObject cond = new JsonObject();
        cond.addProperty("type", "neoforge:mod_loaded");
        cond.addProperty("modid", modId);
        neo.add(cond);
        root.add("neoforge:conditions", neo);

        JsonArray fab = new JsonArray();
        JsonObject fcond = new JsonObject();
        fcond.addProperty("condition", "fabric:all_mods_loaded");
        JsonArray mods = new JsonArray();
        mods.add(modId);
        fcond.add("values", mods);
        fab.add(fcond);
        root.add("fabric:load_conditions", fab);
        return root;
    }

    private static JsonObject itemObj(String id, int count) {
        JsonObject o = new JsonObject();
        o.addProperty("count", count);
        o.addProperty("id", id);
        return o;
    }

    private static JsonObject ingredientItem(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("item", id);
        return o;
    }

    private static JsonObject quenching(String modId, String inputItem, String fluidId, int fluidMb,
            String resultItem, int count, int ticks) {
        JsonObject root = withModLoaded(modId);
        root.addProperty("type", "molta:quenching");
        root.add("input", ingredientItem(inputItem));
        JsonObject fluid = new JsonObject();
        fluid.addProperty("amount", fluidMb);
        fluid.addProperty("id", fluidId);
        root.add("quench_fluid", fluid);
        root.add("result", itemObj(resultItem, count));
        root.addProperty("ticks", ticks);
        return root;
    }

    private static JsonObject crushing(String modId, String inputItem, String resultItem, int count, int ticks) {
        JsonObject root = withModLoaded(modId);
        root.addProperty("type", "molta:crushing");
        root.add("input", ingredientItem(inputItem));
        root.add("primary_output", itemObj(resultItem, count));
        root.addProperty("ticks", ticks);
        return root;
    }

    private static JsonObject sawing(String modId, String inputItem, String outputItem, int outputCount,
            String secondaryItem, int secondaryCount, float secondaryChance, int ticks) {
        JsonObject root = withModLoaded(modId);
        root.addProperty("type", "molta:sawing");
        root.add("input", ingredientItem(inputItem));
        root.add("output", itemObj(outputItem, outputCount));
        if (secondaryItem != null && secondaryCount > 0 && secondaryChance > 0.0F) {
            root.add("secondary_output", itemObj(secondaryItem, secondaryCount));
            root.addProperty("secondary_chance", secondaryChance);
        }
        root.addProperty("ticks", ticks);
        return root;
    }

    @Override
    public String getName() {
        return "Molta External Mod Compat Recipes";
    }
}
