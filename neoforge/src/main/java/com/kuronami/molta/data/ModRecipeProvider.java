package com.kuronami.molta.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.recipe.AlloyingRecipe;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.DigestingRecipe;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import com.kuronami.molta.recipe.WashingRecipe;
import com.kuronami.molta.recipe.SawingRecipe;
import com.kuronami.molta.recipe.DistillingRecipe;
import com.kuronami.molta.recipe.QuenchingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.conditions.AndCondition;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.NotCondition;
import net.neoforged.neoforge.common.conditions.TagEmptyCondition;
import net.neoforged.neoforge.common.extensions.IRecipeOutputExtension;
import com.kuronami.molta.transfer.MoltaFluidStack;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider {
    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected CompletableFuture<?> run(CachedOutput cachedOutput, HolderLookup.Provider registries) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        futures.add(super.run(cachedOutput, registries));
        // Create is absent from the datagen classpath, so emit Create coating compat JSONs directly.
        futures.add(saveCompatCasting(cachedOutput, "compat/create/andesite_alloy_coating_iron",
                "create", "molta:molten_iron", 16, "item", "minecraft:andesite",
                "create:andesite_alloy", 1, 60));
        futures.add(saveCompatCasting(cachedOutput, "compat/create/andesite_alloy_coating_zinc",
                "create", "molta:molten_zinc", 16, "item", "minecraft:andesite",
                "create:andesite_alloy", 1, 60));
        futures.add(saveCompatCasting(cachedOutput, "compat/create/copper_casing_coating",
                "create", "molta:molten_copper", 144, "tag", "c:stripped_logs",
                "create:copper_casing", 1, 80));
        futures.add(saveCompatCasting(cachedOutput, "compat/create/brass_casing_coating",
                "create", "molta:molten_brass", 144, "tag", "c:stripped_logs",
                "create:brass_casing", 1, 80));
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private CompletableFuture<?> saveCompatCasting(CachedOutput cachedOutput, String relPath, String modId,
            String fluidTag, int fluidMb, String castKey, String castValue,
            String resultItem, int resultCount, int ticks) {
        JsonObject root = new JsonObject();
        JsonArray neo = new JsonArray();
        JsonObject neoCond = new JsonObject();
        neoCond.addProperty("type", "neoforge:mod_loaded");
        neoCond.addProperty("modid", modId);
        neo.add(neoCond);
        root.add("neoforge:conditions", neo);

        JsonArray fab = new JsonArray();
        JsonObject fabCond = new JsonObject();
        fabCond.addProperty("condition", "fabric:all_mods_loaded");
        JsonArray mods = new JsonArray();
        mods.add(modId);
        fabCond.add("values", mods);
        fab.add(fabCond);
        root.add("fabric:load_conditions", fab);

        root.addProperty("type", "molta:casting");
        root.addProperty("fluid", fluidTag);
        root.addProperty("amount", fluidMb);
        JsonObject cast = new JsonObject();
        cast.addProperty(castKey, castValue);
        root.add("cast", cast);
        root.addProperty("consume_cast", true);
        JsonObject result = new JsonObject();
        result.addProperty("id", resultItem);
        result.addProperty("count", resultCount);
        root.add("result", result);
        root.addProperty("ticks", ticks);

        Path path = this.recipePathProvider.json(ResourceLocation.fromNamespaceAndPath(Molta.MODID, relPath));
        return DataProvider.saveStable(cachedOutput, root, path);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        // Cast iron: iron ingot + coal (provisional smelt path).
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.CAST_IRON_INGOT.get())
                .requires(Items.IRON_INGOT)
                .requires(ItemTags.COALS)
                .unlockedBy(getHasName(Items.IRON_INGOT), has(Items.IRON_INGOT))
                .save(output);

        // Engineer's manual: book + coal/charcoal (easy early re-craft).
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.ENGINEERS_MANUAL.get())
                .requires(Items.BOOK)
                .requires(ItemTags.COALS)
                .unlockedBy(getHasName(Items.BOOK), has(Items.BOOK))
                .save(output);

        // Smelting / blasting (all under molta namespace).
        moltaSmelting(output, List.of(ModItems.RAW_TIN.get(), ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get()),
                RecipeCategory.MISC, ModItems.TIN_INGOT.get(), 0.7F, 200, "tin");
        moltaBlasting(output, List.of(ModItems.RAW_TIN.get(), ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get()),
                RecipeCategory.MISC, ModItems.TIN_INGOT.get(), 0.7F, 100, "tin");
        moltaSmelting(output, List.of(ModItems.RAW_LEAD.get(), ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get()),
                RecipeCategory.MISC, ModItems.LEAD_INGOT.get(), 0.7F, 200, "lead");
        moltaBlasting(output, List.of(ModItems.RAW_LEAD.get(), ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get()),
                RecipeCategory.MISC, ModItems.LEAD_INGOT.get(), 0.7F, 100, "lead");

        moltaSmelting(output, List.of(ModItems.CAST_IRON_DUST.get()),
                RecipeCategory.MISC, ModItems.CAST_IRON_INGOT.get(), 0.1F, 200, "cast_iron_dust");
        moltaSmelting(output, List.of(ModItems.TIN_DUST.get()),
                RecipeCategory.MISC, ModItems.TIN_INGOT.get(), 0.1F, 200, "tin_dust");
        moltaSmelting(output, List.of(ModItems.LEAD_DUST.get()),
                RecipeCategory.MISC, ModItems.LEAD_INGOT.get(), 0.1F, 200, "lead_dust");
        moltaSmelting(output, List.of(ModItems.IRON_DUST.get()),
                RecipeCategory.MISC, Items.IRON_INGOT, 0.1F, 200, "iron_dust");
        moltaSmelting(output, List.of(ModItems.COPPER_DUST.get()),
                RecipeCategory.MISC, Items.COPPER_INGOT, 0.1F, 200, "copper_dust");
        moltaSmelting(output, List.of(ModItems.GOLD_DUST.get()),
                RecipeCategory.MISC, Items.GOLD_INGOT, 0.1F, 200, "gold_dust");

        // Sawdust: 4 -> paper.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.PAPER)
                .requires(ModItems.SAWDUST.get(), 4)
                .unlockedBy(getHasName(ModItems.SAWDUST.get()), has(ModItems.SAWDUST.get()))
                .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID, "paper_from_sawdust"));

        // Sawdust briquette: 4 sawdust pressed by hand (the roller gives 3 -> 1).
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.SAWDUST_BRIQUETTE.get())
                .requires(ModItems.SAWDUST.get(), 4)
                .unlockedBy(getHasName(ModItems.SAWDUST.get()), has(ModItems.SAWDUST.get()))
                .save(output);

        // A briquette burns like charcoal and also chars into it in a furnace.
        moltaSmelting(output, List.of(ModItems.SAWDUST_BRIQUETTE.get()),
                RecipeCategory.MISC, Items.CHARCOAL, 0.15F, 200, "sawdust_briquette");

        // 9 <-> block storage (unpacked 9 -> 1 block, 1 block -> 9 unpacked, under molta namespace).
        moltaStorageBlock(output, ModItems.CAST_IRON_INGOT.get(), ModBlocks.CAST_IRON_BLOCK.get());
        moltaStorageBlock(output, ModItems.TIN_INGOT.get(), ModBlocks.TIN_BLOCK.get());
        moltaStorageBlock(output, ModItems.LEAD_INGOT.get(), ModBlocks.LEAD_BLOCK.get());
        moltaStorageBlock(output, ModItems.RAW_TIN.get(), ModBlocks.RAW_TIN_BLOCK.get());
        moltaStorageBlock(output, ModItems.RAW_LEAD.get(), ModBlocks.RAW_LEAD_BLOCK.get());

        // 9 nuggets <-> ingot.
        nuggetRecipes(output, ModItems.CAST_IRON_NUGGET.get(), ModItems.CAST_IRON_INGOT.get());
        nuggetRecipes(output, ModItems.TIN_NUGGET.get(), ModItems.TIN_INGOT.get());
        nuggetRecipes(output, ModItems.LEAD_NUGGET.get(), ModItems.LEAD_INGOT.get());
        nuggetRecipes(output, ModItems.COPPER_NUGGET.get(), Items.COPPER_INGOT);

        // Smithing hammer.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SMITHING_HAMMER.get())
                .define('#', ModItems.CAST_IRON_INGOT.get())
                .define('C', Items.COPPER_INGOT)
                .define('S', Items.STICK)
                .pattern("#C#")
                .pattern(" # ")
                .pattern(" S ")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        // Hammer plates: 2 ingots + hammer -> 1 plate (hammer is returned).
        hammerPlate(output, ModItems.CAST_IRON_INGOT.get(), ModItems.CAST_IRON_PLATE.get());
        hammerPlate(output, ModItems.TIN_INGOT.get(), ModItems.TIN_PLATE.get());
        hammerPlate(output, ModItems.LEAD_INGOT.get(), ModItems.LEAD_PLATE.get());
        hammerPlate(output, Items.IRON_INGOT, ModItems.IRON_PLATE.get());
        hammerPlate(output, Items.COPPER_INGOT, ModItems.COPPER_PLATE.get());
        hammerPlate(output, Items.GOLD_INGOT, ModItems.GOLD_PLATE.get());

        // Gears: plate corners + center ingot.
        gear(output, ModItems.CAST_IRON_PLATE.get(), ModItems.CAST_IRON_INGOT.get(), ModItems.CAST_IRON_GEAR.get());
        gear(output, ModItems.TIN_PLATE.get(), ModItems.TIN_INGOT.get(), ModItems.TIN_GEAR.get());
        gear(output, ModItems.LEAD_PLATE.get(), ModItems.LEAD_INGOT.get(), ModItems.LEAD_GEAR.get());
        gear(output, ModItems.IRON_PLATE.get(), Items.IRON_INGOT, ModItems.IRON_GEAR.get());
        gear(output, ModItems.COPPER_PLATE.get(), Items.COPPER_INGOT, ModItems.COPPER_GEAR.get());

        // Building blocks.
        // Cast iron casing: four plates at the corners and four ingots at the edges make two casings.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CAST_IRON_CASING.get(), 2)
                .define('#', ModItems.CAST_IRON_PLATE.get())
                .define('I', ModItems.CAST_IRON_INGOT.get())
                .pattern("#I#")
                .pattern("I I")
                .pattern("#I#")
                .unlockedBy(getHasName(ModItems.CAST_IRON_PLATE.get()), has(ModItems.CAST_IRON_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.RIVETED_CAST_IRON_PLATE.get())
                .define('#', ModItems.CAST_IRON_PLATE.get())
                .pattern("##")
                .pattern("##")
                .unlockedBy(getHasName(ModItems.CAST_IRON_PLATE.get()), has(ModItems.CAST_IRON_PLATE.get()))
                .save(output);

        stairBuilder(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get(), net.minecraft.world.item.crafting.Ingredient.of(ModBlocks.RIVETED_CAST_IRON_PLATE.get()))
                .unlockedBy(getHasName(ModBlocks.RIVETED_CAST_IRON_PLATE.get()), has(ModBlocks.RIVETED_CAST_IRON_PLATE.get()))
                .save(output);
        slab(output, RecipeCategory.BUILDING_BLOCKS, ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get(),
                ModBlocks.RIVETED_CAST_IRON_PLATE.get());
        wall(output, RecipeCategory.BUILDING_BLOCKS, ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get(),
                ModBlocks.RIVETED_CAST_IRON_PLATE.get());

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CAST_IRON_GRATE.get())
                .define('#', ModItems.CAST_IRON_INGOT.get())
                .pattern("# #")
                .pattern("###")
                .pattern("# #")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get())
                .requires(Items.DEEPSLATE_BRICKS)
                .requires(ModItems.COPPER_PLATE.get())
                .unlockedBy(getHasName(Items.DEEPSLATE_BRICKS), has(Items.DEEPSLATE_BRICKS))
                .save(output);

        stairBuilder(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get(),
                        net.minecraft.world.item.crafting.Ingredient.of(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get()))
                .unlockedBy(getHasName(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get()),
                        has(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get()))
                .save(output);
        slab(output, RecipeCategory.BUILDING_BLOCKS, ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get(),
                ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
        wall(output, RecipeCategory.BUILDING_BLOCKS, ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get(),
                ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.GRAND_SMOKESTACK.get())
                .define('#', ModItems.CAST_IRON_INGOT.get())
                .define('B', Items.IRON_BARS)
                .pattern("# #")
                .pattern("#B#")
                .pattern("###")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.FORGED_GLASS.get(), 8)
                .define('#', Items.GLASS)
                .define('N', ModItems.CAST_IRON_NUGGET.get())
                .pattern("###")
                .pattern("#N#")
                .pattern("###")
                .unlockedBy(getHasName(Items.GLASS), has(Items.GLASS))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.STEAM_LANTERN.get())
                .define('#', ModItems.CAST_IRON_NUGGET.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .pattern(" # ")
                .pattern("#G#")
                .pattern(" # ")
                .unlockedBy(getHasName(ModBlocks.FORGED_GLASS.get()), has(ModBlocks.FORGED_GLASS.get()))
                .save(output);

        // Dwarven forge architecture (Pillar 2).
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.FORGED_PILLAR.get(), 4)
                .define('B', Items.DEEPSLATE_BRICKS)
                .define('C', Items.COPPER_INGOT)
                .define('I', ModItems.CAST_IRON_INGOT.get())
                .pattern("BB")
                .pattern("CI")
                .unlockedBy(getHasName(Items.DEEPSLATE_BRICKS), has(Items.DEEPSLATE_BRICKS))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.EMBER_GRATE.get(), 4)
                .define('G', ModBlocks.CAST_IRON_GRATE.get())
                .define('M', Items.MAGMA_BLOCK)
                .define('C', Items.COPPER_INGOT)
                .pattern("GCG")
                .pattern("GMG")
                .pattern("GCG")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_GRATE.get()), has(ModBlocks.CAST_IRON_GRATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.GILDED_FORGE_TILES.get(), 8)
                .define('T', Items.DEEPSLATE_TILES)
                .define('C', Items.COPPER_INGOT)
                .define('G', Items.GOLD_NUGGET)
                .pattern("TTT")
                .pattern("TCT")
                .pattern("GTG")
                .unlockedBy(getHasName(Items.DEEPSLATE_TILES), has(Items.DEEPSLATE_TILES))
                .save(output);

        stairBuilder(ModBlocks.GILDED_FORGE_TILES_STAIRS.get(),
                        net.minecraft.world.item.crafting.Ingredient.of(ModBlocks.GILDED_FORGE_TILES.get()))
                .unlockedBy(getHasName(ModBlocks.GILDED_FORGE_TILES.get()),
                        has(ModBlocks.GILDED_FORGE_TILES.get()))
                .save(output);
        slab(output, RecipeCategory.BUILDING_BLOCKS, ModBlocks.GILDED_FORGE_TILES_SLAB.get(),
                ModBlocks.GILDED_FORGE_TILES.get());
        moltaStonecutting(output, RecipeCategory.BUILDING_BLOCKS,
                ModBlocks.GILDED_FORGE_TILES_STAIRS.get(), ModBlocks.GILDED_FORGE_TILES.get(), 1);
        moltaStonecutting(output, RecipeCategory.BUILDING_BLOCKS,
                ModBlocks.GILDED_FORGE_TILES_SLAB.get(), ModBlocks.GILDED_FORGE_TILES.get(), 2);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.BRASS_SCONCE.get(), 4)
                .define('C', Items.COPPER_INGOT)
                .define('N', ModItems.CAST_IRON_NUGGET.get())
                .define('T', Items.TORCH)
                .pattern(" C ")
                .pattern("NTN")
                .pattern(" N ")
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.STEAM_VENT_GRATE.get(), 4)
                .define('G', ModBlocks.CAST_IRON_GRATE.get())
                .define('C', Items.COPPER_INGOT)
                .pattern("GGG")
                .pattern("C C")
                .pattern("GGG")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_GRATE.get()), has(ModBlocks.CAST_IRON_GRATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CARVED_DWARVEN_KEYSTONE.get(), 4)
                .define('K', ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get())
                .define('C', Items.COPPER_INGOT)
                .pattern("KKK")
                .pattern("KCK")
                .pattern("KKK")
                .unlockedBy(getHasName(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get()),
                        has(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get()))
                .save(output);
        moltaStonecutting(output, RecipeCategory.BUILDING_BLOCKS,
                ModBlocks.CARVED_DWARVEN_KEYSTONE.get(), ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get(), 1);

        // Logistics: unified simple 1-row pipe recipes (no glass, no tin nuggets).
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CAST_IRON_FLUID_PIPE.get(), 8)
                .define('I', ModItems.CAST_IRON_INGOT.get())
                .pattern("III")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CAST_IRON_ITEM_PIPE.get(), 8)
                .define('I', ModItems.CAST_IRON_INGOT.get())
                .define('C', Items.CHEST)
                .pattern("ICI")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        // Metal storage crates: compact single-block high-capacity storage that keeps contents on break.
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.CAST_IRON_CRATE.get())
                .define('I', ModItems.CAST_IRON_INGOT.get())
                .define('C', Items.CHEST)
                .pattern(" I ")
                .pattern("ICI")
                .pattern(" I ")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.BRONZE_CRATE.get())
                .define('I', ModItems.BRONZE_INGOT.get())
                .define('C', Items.CHEST)
                .pattern(" I ")
                .pattern("ICI")
                .pattern(" I ")
                .unlockedBy(getHasName(ModItems.BRONZE_INGOT.get()), has(ModItems.BRONZE_INGOT.get()))
                .save(output);

        // Water intake: a light casing frame with two plates and two iron bars.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.WATER_INTAKE.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .define('B', Items.IRON_BARS)
                .pattern("B B")
                .pattern("PCP")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.MOLTEN_TROUGH.get())
                .define('C', ModItems.CAST_IRON_INGOT.get())
                .pattern("C C")
                .pattern("C C")
                .pattern("CCC")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.MOLTEN_SPOUT.get())
                .define('C', ModItems.CAST_IRON_INGOT.get())
                .define('I', Items.COPPER_INGOT)
                .pattern(" C ")
                .pattern("CCC")
                .pattern(" I ")
                .unlockedBy(getHasName(ModItems.CAST_IRON_INGOT.get()), has(ModItems.CAST_IRON_INGOT.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.COPPER_VALVE.get())
                .define('C', Items.COPPER_INGOT)
                .define('G', ModItems.COPPER_GEAR.get())
                .pattern(" C ")
                .pattern("CGC")
                .pattern(" C ")
                .unlockedBy(getHasName(ModItems.COPPER_GEAR.get()), has(ModItems.COPPER_GEAR.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.PRESSURE_GAUGE.get())
                .define('G', Items.GLASS)
                .define('C', ModItems.COPPER_PLATE.get())
                .define('N', ModItems.CAST_IRON_NUGGET.get())
                .pattern("G G")
                .pattern(" C ")
                .pattern(" N ")
                .unlockedBy(getHasName(ModItems.COPPER_PLATE.get()), has(ModItems.COPPER_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.PRESSURE_REGULATOR.get())
                .define('V', ModBlocks.COPPER_VALVE.get())
                .define('G', ModBlocks.PRESSURE_GAUGE.get())
                .define('B', ModItems.BRONZE_INGOT.get())
                .pattern(" V ")
                .pattern("GBG")
                .pattern(" V ")
                .unlockedBy(getHasName(ModBlocks.PRESSURE_GAUGE.get()), has(ModBlocks.PRESSURE_GAUGE.get()))
                .save(output);


        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CAST_IRON_TANK.get(), 2)
                .define('I', ModItems.CAST_IRON_PLATE.get())
                .define('L', ModItems.LEAD_PLATE.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .pattern("III")
                .pattern("LGL")
                .pattern("LLL")
                .unlockedBy(getHasName(ModBlocks.FORGED_GLASS.get()), has(ModBlocks.FORGED_GLASS.get()))
                .save(output);

        // Pressure drum: plate shell over a cast-iron tank core, lead base.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.PRESSURE_DRUM.get())
                .define('I', ModItems.CAST_IRON_PLATE.get())
                .define('L', ModItems.LEAD_PLATE.get())
                .define('T', ModBlocks.CAST_IRON_TANK.get())
                .pattern("III")
                .pattern("ITI")
                .pattern("LLL")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_TANK.get()), has(ModBlocks.CAST_IRON_TANK.get()))
                .save(output);

        // Safety relief valve (Era 1): cast-iron cap over a copper-plated body.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.SAFETY_RELIEF_VALVE.get())
                .define('B', ModItems.CAST_IRON_PLATE.get())
                .define('P', ModItems.COPPER_PLATE.get())
                .define('C', Items.COPPER_INGOT)
                .pattern(" B ")
                .pattern("BPB")
                .pattern("CCC")
                .unlockedBy(getHasName(ModItems.COPPER_PLATE.get()), has(ModItems.COPPER_PLATE.get()))
                .save(output);

        // Steam boiler: forged glass window over a two-casing frame with four cast-iron plates.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_BOILER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('C', ModItems.COPPER_PLATE.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("G#G")
                .pattern("PCP")
                .pattern("P#P")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);

        // Copper bellows: copper plates over leather.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.COPPER_BELLOWS.get())
                .define('P', ModItems.COPPER_PLATE.get())
                .define('L', Items.LEATHER)
                .pattern("P P")
                .pattern(" L ")
                .pattern("P P")
                .unlockedBy(getHasName(ModItems.COPPER_PLATE.get()), has(ModItems.COPPER_PLATE.get()))
                .save(output);


        // Steam crusher: two-casing frame with an iron gear at its heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_CRUSHER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('R', ModItems.IRON_GEAR.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("P#P")
                .pattern("GRG")
                .pattern(" # ")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);

        // Steam furnace: two-casing frame with a grate firebox window.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_FURNACE.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('F', ModBlocks.CAST_IRON_GRATE.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("P#P")
                .pattern("GFG")
                .pattern("P#P")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);

        // Steam saver valve module.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.STEAM_SAVER_VALVE.get())
                .define('C', Items.COPPER_INGOT)
                .define('G', ModItems.COPPER_GEAR.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern(" C ")
                .pattern("GPG")
                .pattern(" P ")
                .unlockedBy(getHasName(ModItems.COPPER_GEAR.get()), has(ModItems.COPPER_GEAR.get()))
                .save(output);

        // Auto eject gear module.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.AUTO_EJECT_GEAR.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('G', ModItems.CAST_IRON_GEAR.get())
                .pattern("P P")
                .pattern(" G ")
                .pattern("P P")
                .unlockedBy(getHasName(ModItems.CAST_IRON_GEAR.get()), has(ModItems.CAST_IRON_GEAR.get()))
                .save(output);

        // Byproduct sieve module.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.BYPRODUCT_SIEVE.get())
                .define('P', ModItems.TIN_PLATE.get())
                .define('G', ModItems.TIN_GEAR.get())
                .pattern("P P")
                .pattern(" G ")
                .pattern("P P")
                .unlockedBy(getHasName(ModItems.TIN_GEAR.get()), has(ModItems.TIN_GEAR.get()))
                .save(output);


        // Parallel chamber module: moltanium frame around a cinder gold heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.PARALLEL_CHAMBER.get())
                .define('P', ModItems.MOLTANIUM_PLATE.get())
                .define('T', ModItems.TANTALUM_PLATE.get())
                .define('G', ModItems.CINDER_GOLD_GEAR.get())
                .pattern("TPT")
                .pattern("PGP")
                .pattern("TPT")
                .unlockedBy(getHasName(ModItems.MOLTANIUM_PLATE.get()), has(ModItems.MOLTANIUM_PLATE.get()))
                .save(output);

        // Buggy supercharger: bronze housing around a palladium heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.BUGGY_SUPERCHARGER.get())
                .define('C', ModBlocks.BRONZE_CASING.get())
                .define('I', ModItems.PALLADIUM_INGOT.get())
                .define('G', ModItems.CINDER_GOLD_GEAR.get())
                .pattern("CCC")
                .pattern("CIC")
                .pattern(" G ")
                .unlockedBy(getHasName(ModItems.PALLADIUM_INGOT.get()), has(ModItems.PALLADIUM_INGOT.get()))
                .save(output);

        // Buggy tunnel drill module: tantalum bit on a bronze drum.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.BUGGY_DRILL_MODULE.get())
                .define('K', ModItems.TANTALUM_INGOT.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .define('G', ModItems.BRONZE_GEAR.get())
                .pattern(" K ")
                .pattern("PBP")
                .pattern(" G ")
                .unlockedBy(getHasName(ModItems.TANTALUM_INGOT.get()),
                        has(ModItems.TANTALUM_INGOT.get()))
                .save(output);

        // Buggy fluid tank module: cast iron reservoir braced with bronze.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.BUGGY_TANK_MODULE.get())
                .define('T', ModItems.CAST_IRON_TANK.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .define('A', ModItems.TANTALUM_PLATE.get())
                .define('D', ModItems.PALLADIUM_INGOT.get())
                .pattern("PBP")
                .pattern("BTB")
                .pattern("ADA")
                .unlockedBy(getHasName(ModItems.CAST_IRON_TANK.get()), has(ModItems.CAST_IRON_TANK.get()))
                .save(output);

        // Buggy sonar tower: cinder gold sensor behind forged glass.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.BUGGY_SONAR_TOWER.get())
                .define('G', ModItems.CINDER_GOLD_GEAR.get())
                .define('L', ModItems.FORGED_GLASS.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('A', ModItems.TANTALUM_PLATE.get())
                .define('D', ModItems.PALLADIUM_INGOT.get())
                .pattern(" G ")
                .pattern("ALD")
                .pattern(" B ")
                .unlockedBy(getHasName(ModItems.CINDER_GOLD_GEAR.get()), has(ModItems.CINDER_GOLD_GEAR.get()))
                .save(output);

        // Magma boiler: bronze casing with a lead-plated firebox.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.MAGMA_BOILER.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('L', ModItems.LEAD_PLATE.get())
                .define('G', ModItems.CINDER_GOLD_GEAR.get())
                .pattern("BBB")
                .pattern("LGL")
                .pattern("LLL")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        // Waste heat boiler: bronze casing with a copper core.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.WASTE_HEAT_BOILER.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('C', ModItems.COPPER_PLATE.get())
                .define('G', ModItems.COPPER_GEAR.get())
                .pattern("BBB")
                .pattern("CGC")
                .pattern("BBB")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);


        // Side port: bronze plates around a cast-iron heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.SIDE_PORT.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('N', ModItems.TIN_NUGGET.get())
                .pattern("B B")
                .pattern("NPN")
                .pattern("B B")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        // Steam gear (M2-W4): backtank, charging stand, grapple, sonar hammer, dwarven armor.
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.STEAM_BACKTANK.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('G', ModItems.BRONZE_GEAR.get())
                .pattern("B B")
                .pattern("BGB")
                .pattern("BBB")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_CHARGING_STAND.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('G', ModItems.BRONZE_GEAR.get())
                .define('C', ModItems.COPPER_PLATE.get())
                .pattern("BBB")
                .pattern("BGB")
                .pattern("CCC")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.STEAM_GRAPPLE.get())
                .define('C', Items.COPPER_INGOT)
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('S', Items.STICK)
                .pattern("C")
                .pattern("B")
                .pattern("S")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        // Lv 3 rewards: bench-crafted from Lv 3 parts, not forged in the Lv 4 core.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.HIGH_PRESSURE_GRAPPLE.get())
                .define('T', ModItems.TANTALUM_INGOT.get())
                .define('G', ModItems.STEAM_GRAPPLE.get())
                .define('D', ModItems.PALLADIUM_GEAR.get())
                .pattern(" T ")
                .pattern("TGT")
                .pattern(" D ")
                .unlockedBy(getHasName(ModItems.STEAM_GRAPPLE.get()), has(ModItems.STEAM_GRAPPLE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.STEAM_PILE_HAMMER.get())
                .define('T', ModItems.TANTALUM_INGOT.get())
                .define('P', ModItems.TANTALUM_PLATE.get())
                .define('G', ModItems.PALLADIUM_GEAR.get())
                .define('S', Items.STICK)
                .pattern("TTT")
                .pattern("PGP")
                .pattern(" S ")
                .unlockedBy(getHasName(ModItems.TANTALUM_INGOT.get()),
                        has(ModItems.TANTALUM_INGOT.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SEISMIC_SONAR_HAMMER.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('G', ModItems.CINDER_GOLD_GEAR.get())
                .define('S', Items.STICK)
                .pattern("BBB")
                .pattern(" G ")
                .pattern(" S ")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.DWARVEN_GOGGLES_HELMET.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .pattern("GGG")
                .pattern("B B")
                .unlockedBy(getHasName(ModBlocks.FORGED_GLASS.get()), has(ModBlocks.FORGED_GLASS.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.DWARVEN_GREAVES.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .pattern("BBB")
                .pattern("B B")
                .pattern("B B")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.DWARVEN_BOOTS.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('C', ModItems.CINDER_GOLD_PLATE.get())
                .pattern("B B")
                .pattern("CCC")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, ModItems.STEAM_BUGGY.get())
                .define('B', ModItems.BRONZE_GEAR.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('C', ModBlocks.BRONZE_CASING.get())
                .define('T', Items.CHEST)
                .define('G', ModItems.CINDER_GOLD_INGOT.get())
                .pattern("BPB")
                .pattern("CTC")
                .pattern("PGP")
                .unlockedBy(getHasName(ModItems.BRONZE_GEAR.get()), has(ModItems.BRONZE_GEAR.get()))
                .save(output);

        // Precision gearwork: rare central clockwork heart (1x, no glass).
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.PRECISION_GEARWORK.get(), 1)
                .define('P', ModItems.CINDER_GOLD_PLATE.get())
                .define('C', ModItems.CINDER_GOLD_GEAR.get())
                .define('B', ModItems.BRONZE_GEAR.get())
                .define('R', Items.REDSTONE_BLOCK)
                .pattern("PCP")
                .pattern("BRB")
                .pattern("PCP")
                .unlockedBy(getHasName(ModItems.CINDER_GOLD_GEAR.get()), has(ModItems.CINDER_GOLD_GEAR.get()))
                .save(output);

        // Steam automaton core (Pillar 3A): precision gearwork at the center, boiler above.
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.STEAM_AUTOMATON_CORE.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .define('P', ModItems.COPPER_PLATE.get())
                .define('G', ModItems.PRECISION_GEARWORK.get())
                .define('B', ModItems.STEAM_BOILER.get())
                .pattern("CBC")
                .pattern("PGP")
                .pattern("CPC")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        // Autonomous docks and port: each anchors a single precision gearwork at the center.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.STEAM_SCAVENGER_DOCK.get())
                .define('P', ModItems.PRECISION_GEARWORK.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModItems.BRONZE_GEAR.get())
                .define('H', Items.HOPPER)
                .define('Q', Items.CHEST)
                .pattern("CHC")
                .pattern("GPG")
                .pattern("CQC")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.STEAM_HARVESTER_DOCK.get())
                .define('P', ModItems.PRECISION_GEARWORK.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModItems.BRONZE_GEAR.get())
                .define('I', Items.IRON_HOE)
                .define('Q', Items.CHEST)
                .pattern("CIC")
                .pattern("GPG")
                .pattern("CQC")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.STEAM_DRONE_PORT.get())
                .define('P', ModItems.PRECISION_GEARWORK.get())
                .define('B', ModItems.CINDER_GOLD_PLATE.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModItems.BRONZE_GEAR.get())
                .define('T', ModBlocks.CAST_IRON_TANK.get())
                .pattern("BTB")
                .pattern("CPC")
                .pattern("GCG")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.DRONE_ROUTE_CARD.get())
                .define('R', Items.REDSTONE)
                .define('B', ModItems.CINDER_GOLD_PLATE.get())
                .define('C', Items.COMPASS)
                .pattern(" R ")
                .pattern("BCB")
                .pattern(" B ")
                .unlockedBy(getHasName(ModItems.CINDER_GOLD_PLATE.get()), has(ModItems.CINDER_GOLD_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.PORTABLE_STEAM_BOILER.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('T', ModBlocks.CAST_IRON_TANK.get())
                .define('V', ModItems.STEAM_SAVER_VALVE.get())
                .define('C', Items.COPPER_INGOT)
                .pattern(" B ")
                .pattern("TVT")
                .pattern(" C ")
                .unlockedBy(getHasName(ModItems.STEAM_SAVER_VALVE.get()), has(ModItems.STEAM_SAVER_VALVE.get()))
                .save(output);

        // Rare-metal drill line: Lv 2 entry drill, Lv 3 quenched drill, Lv 4 moltanium drill.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.BRONZE_CINDER_DRILL.get())
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('C', ModItems.CINDER_GOLD_INGOT.get())
                .define('G', ModItems.BRONZE_GEAR.get())
                .pattern(" B ")
                .pattern("BCB")
                .pattern(" G ")
                .unlockedBy(getHasName(ModItems.BRONZE_GEAR.get()), has(ModItems.BRONZE_GEAR.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.TANTALUM_QUENCHED_DRILL.get())
                .define('T', ModItems.TANTALUM_PLATE.get())
                .define('D', ModItems.BRONZE_CINDER_DRILL.get())
                .define('P', ModItems.PALLADIUM_GEAR.get())
                .pattern(" T ")
                .pattern("TDT")
                .pattern(" P ")
                .unlockedBy(getHasName(ModItems.TANTALUM_PLATE.get()), has(ModItems.TANTALUM_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.MOLTANIUM_DRILL.get())
                .define('M', ModItems.MOLTANIUM_INGOT.get())
                .define('D', ModItems.TANTALUM_QUENCHED_DRILL.get())
                .define('G', ModItems.MOLTANIUM_GEAR.get())
                .pattern(" M ")
                .pattern("MDM")
                .pattern(" G ")
                .unlockedBy(getHasName(ModItems.TANTALUM_QUENCHED_DRILL.get()),
                        has(ModItems.TANTALUM_QUENCHED_DRILL.get()))
                .save(output);

        // Moltanium building set: pulsing tiles with stairs and slab, plus the glowing core pillar.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOLTANIUM_TILES.get(), 4)
                .define('#', ModItems.MOLTANIUM_PLATE.get())
                .pattern("##")
                .pattern("##")
                .unlockedBy(getHasName(ModItems.MOLTANIUM_PLATE.get()), has(ModItems.MOLTANIUM_PLATE.get()))
                .save(output);
        stairBuilder(ModBlocks.MOLTANIUM_TILES_STAIRS.get(), Ingredient.of(ModBlocks.MOLTANIUM_TILES.get()))
                .unlockedBy(getHasName(ModBlocks.MOLTANIUM_TILES.get()), has(ModBlocks.MOLTANIUM_TILES.get()))
                .save(output);
        slab(output, RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOLTANIUM_TILES_SLAB.get(),
                ModBlocks.MOLTANIUM_TILES.get());
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.MOLTANIUM_CORE_PILLAR.get(), 2)
                .define('#', ModItems.MOLTANIUM_PLATE.get())
                .define('C', ModItems.CINDER_GOLD_INGOT.get())
                .pattern("#")
                .pattern("C")
                .pattern("#")
                .unlockedBy(getHasName(ModItems.MOLTANIUM_PLATE.get()), has(ModItems.MOLTANIUM_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_WHISTLE.get())
                .define('C', Items.COPPER_INGOT)
                .define('B', ModItems.BRONZE_PLATE.get())
                .define('P', ModItems.COPPER_PLATE.get())
                .pattern(" C ")
                .pattern("CBC")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        // Copper pipe nozzle: copper plate shell, tantalum plates and a pipe core.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.COPPER_PIPE_NOZZLE.get())
                .define('P', ModItems.COPPER_PLATE.get())
                .define('T', ModItems.TANTALUM_PLATE.get())
                .define('C', ModItems.CINDER_GOLD_PLATE.get())
                .define('F', ModBlocks.BRONZE_FLUID_PIPE.get())
                .pattern("PTP")
                .pattern("CFC")
                .pattern("PTP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_FLUID_PIPE.get()), has(ModBlocks.BRONZE_FLUID_PIPE.get()))
                .save(output);

        // Handheld nozzle: portable sprayer grip with the same nozzle core.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.HANDHELD_NOZZLE.get())
                .define('P', ModItems.COPPER_PLATE.get())
                .define('T', ModItems.TANTALUM_PLATE.get())
                .define('C', ModItems.CINDER_GOLD_PLATE.get())
                .define('F', ModBlocks.BRONZE_FLUID_PIPE.get())
                .pattern("PTP")
                .pattern("CFC")
                .pattern(" C ")
                .unlockedBy(getHasName(ModBlocks.BRONZE_FLUID_PIPE.get()), has(ModBlocks.BRONZE_FLUID_PIPE.get()))
                .save(output);

        // Bronze fluid pipe: unified 1-row recipe (3 bronze ingots -> 8 pipes).
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.BRONZE_FLUID_PIPE.get(), 8)
                .define('I', ModItems.BRONZE_INGOT.get())
                .pattern("III")
                .unlockedBy(getHasName(ModItems.BRONZE_INGOT.get()), has(ModItems.BRONZE_INGOT.get()))
                .save(output);

        // Bronze item pipe: unified 1-row recipe (2 bronze ingots + chest -> 8 pipes).
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.BRONZE_ITEM_PIPE.get(), 8)
                .define('I', ModItems.BRONZE_INGOT.get())
                .define('C', Items.CHEST)
                .pattern("ICI")
                .unlockedBy(getHasName(ModItems.BRONZE_INGOT.get()), has(ModItems.BRONZE_INGOT.get()))
                .save(output);

        // Item filter: cast-iron frame around a tin gear.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.ITEM_FILTER.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('G', ModItems.TIN_GEAR.get())
                .pattern("PPP")
                .pattern("PGP")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.TIN_GEAR.get()), has(ModItems.TIN_GEAR.get()))
                .save(output);

        // Fluid filter: bronze frame around a copper gear.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.FLUID_FILTER.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .define('G', ModItems.COPPER_GEAR.get())
                .pattern("PPP")
                .pattern("PGP")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.COPPER_GEAR.get()), has(ModItems.COPPER_GEAR.get()))
                .save(output);

        // Steam roller: two-casing frame, forged-glass sides and a copper gear heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_ROLLER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('R', ModItems.COPPER_GEAR.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("P#P")
                .pattern("GRG")
                .pattern(" # ")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);

        // Anchor core: tantalum casing body anchored by a moltanium gear heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.ANCHOR_CORE.get())
                .define('#', ModBlocks.TANTALUM_CASING.get())
                .define('G', ModItems.MOLTANIUM_GEAR.get())
                .define('P', ModItems.MOLTANIUM_PLATE.get())
                .pattern("###")
                .pattern("#G#")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.MOLTANIUM_PLATE.get()), has(ModItems.MOLTANIUM_PLATE.get()))
                .save(output);

        // Subterranean relay: tantalum casing body regulated around a tantalum gear heart,
        // with a moltanium core plate tying it to the Era 4 material line.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.SUBTERRANEAN_RELAY.get())
                .define('#', ModBlocks.TANTALUM_CASING.get())
                .define('G', ModItems.TANTALUM_GEAR.get())
                .define('P', ModItems.TANTALUM_PLATE.get())
                .define('M', ModItems.MOLTANIUM_INGOT.get())
                .pattern("###")
                .pattern("#G#")
                .pattern("PMP")
                .unlockedBy(getHasName(ModItems.TANTALUM_GEAR.get()), has(ModItems.TANTALUM_GEAR.get()))
                .unlockedBy(getHasName(ModItems.MOLTANIUM_INGOT.get()), has(ModItems.MOLTANIUM_INGOT.get()))
                .save(output);

        // Great forge press: tantalum casing body, forged-glass sides and a moltanium gear heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.GREAT_FORGE_PRESS.get())
                .define('#', ModBlocks.TANTALUM_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('R', ModItems.MOLTANIUM_GEAR.get())
                .define('P', ModItems.MOLTANIUM_PLATE.get())
                .pattern("###")
                .pattern("GRG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.MOLTANIUM_PLATE.get()), has(ModItems.MOLTANIUM_PLATE.get()))
                .save(output);

        // Heavy blast door: lead plates over cast-iron casing, gear at the heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.HEAVY_BLAST_DOOR.get())
                .define('L', ModItems.LEAD_PLATE.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .define('R', ModItems.CAST_IRON_GEAR.get())
                .pattern("LCL")
                .pattern("LRL")
                .pattern("LCL")
                .unlockedBy(getHasName(ModItems.LEAD_PLATE.get()), has(ModItems.LEAD_PLATE.get()))
                .save(output);

        // Bronze / cinder gold material cycle.
        moltaStorageBlock(output, ModItems.BRONZE_INGOT.get(), ModBlocks.BRONZE_BLOCK.get());
        moltaStorageBlock(output, ModItems.CINDER_GOLD_INGOT.get(), ModBlocks.CINDER_GOLD_BLOCK.get());
        nuggetRecipes(output, ModItems.BRONZE_NUGGET.get(), ModItems.BRONZE_INGOT.get());
        nuggetRecipes(output, ModItems.CINDER_GOLD_NUGGET.get(), ModItems.CINDER_GOLD_INGOT.get());
        moltaStorageBlock(output, ModItems.TANTALUM_INGOT.get(), ModBlocks.TANTALUM_BLOCK.get());
        moltaStorageBlock(output, ModItems.PALLADIUM_INGOT.get(), ModBlocks.PALLADIUM_BLOCK.get());
        moltaStorageBlock(output, ModItems.MOLTANIUM_INGOT.get(), ModBlocks.MOLTANIUM_BLOCK.get());
        nuggetRecipes(output, ModItems.TANTALUM_NUGGET.get(), ModItems.TANTALUM_INGOT.get());
        nuggetRecipes(output, ModItems.PALLADIUM_NUGGET.get(), ModItems.PALLADIUM_INGOT.get());
        nuggetRecipes(output, ModItems.MOLTANIUM_NUGGET.get(), ModItems.MOLTANIUM_INGOT.get());
        hammerPlate(output, ModItems.TANTALUM_INGOT.get(), ModItems.TANTALUM_PLATE.get());
        hammerPlate(output, ModItems.PALLADIUM_INGOT.get(), ModItems.PALLADIUM_PLATE.get());
        hammerPlate(output, ModItems.MOLTANIUM_INGOT.get(), ModItems.MOLTANIUM_PLATE.get());
        gear(output, ModItems.TANTALUM_PLATE.get(), ModItems.TANTALUM_INGOT.get(), ModItems.TANTALUM_GEAR.get());
        gear(output, ModItems.PALLADIUM_PLATE.get(), ModItems.PALLADIUM_INGOT.get(), ModItems.PALLADIUM_GEAR.get());
        gear(output, ModItems.MOLTANIUM_PLATE.get(), ModItems.MOLTANIUM_INGOT.get(), ModItems.MOLTANIUM_GEAR.get());
        moltaSmelting(output, List.of(ModItems.BRONZE_DUST.get()),
                RecipeCategory.MISC, ModItems.BRONZE_INGOT.get(), 0.1F, 200, "bronze_dust");
        moltaSmelting(output, List.of(ModItems.CINDER_GOLD_DUST.get()),
                RecipeCategory.MISC, ModItems.CINDER_GOLD_INGOT.get(), 0.1F, 200, "cinder_gold_dust");
        moltaSmelting(output, List.of(ModItems.TANTALUM_DUST.get()),
                RecipeCategory.MISC, ModItems.TANTALUM_INGOT.get(), 0.1F, 200, "tantalum_dust");
        moltaBlasting(output, List.of(ModItems.TANTALUM_DUST.get()),
                RecipeCategory.MISC, ModItems.TANTALUM_INGOT.get(), 0.1F, 100, "tantalum_dust");
        moltaSmelting(output, List.of(ModItems.PALLADIUM_DUST.get()),
                RecipeCategory.MISC, ModItems.PALLADIUM_INGOT.get(), 0.1F, 200, "palladium_dust");
        moltaBlasting(output, List.of(ModItems.PALLADIUM_DUST.get()),
                RecipeCategory.MISC, ModItems.PALLADIUM_INGOT.get(), 0.1F, 100, "palladium_dust");
        hammerPlate(output, ModItems.BRONZE_INGOT.get(), ModItems.BRONZE_PLATE.get());
        hammerPlate(output, ModItems.CINDER_GOLD_INGOT.get(), ModItems.CINDER_GOLD_PLATE.get());
        gear(output, ModItems.BRONZE_PLATE.get(), ModItems.BRONZE_INGOT.get(), ModItems.BRONZE_GEAR.get());
        gear(output, ModItems.CINDER_GOLD_PLATE.get(), ModItems.CINDER_GOLD_INGOT.get(), ModItems.CINDER_GOLD_GEAR.get());

        // Bronze casing: nine bronze plates.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.BRONZE_CASING.get())
                .define('#', ModItems.BRONZE_PLATE.get())
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .unlockedBy(getHasName(ModItems.BRONZE_PLATE.get()), has(ModItems.BRONZE_PLATE.get()))
                .save(output);

        // Reusable foundry casts (never consumed by casting).
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.INGOT_CAST.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('I', ModItems.CAST_IRON_INGOT.get())
                .pattern(" P ")
                .pattern(" I ")
                .pattern(" P ")
                .unlockedBy(getHasName(ModItems.CAST_IRON_PLATE.get()), has(ModItems.CAST_IRON_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.PLATE_CAST.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("P P")
                .pattern("PPP")
                .pattern("P P")
                .unlockedBy(getHasName(ModItems.CAST_IRON_PLATE.get()), has(ModItems.CAST_IRON_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.GEAR_CAST.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('G', ModItems.CAST_IRON_GEAR.get())
                .pattern(" P ")
                .pattern("PGP")
                .pattern(" P ")
                .unlockedBy(getHasName(ModItems.CAST_IRON_GEAR.get()), has(ModItems.CAST_IRON_GEAR.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.NUGGET_CAST.get())
                .define('N', ModItems.CAST_IRON_NUGGET.get())
                .pattern("N N")
                .pattern(" N ")
                .pattern("N N")
                .unlockedBy(getHasName(ModItems.CAST_IRON_NUGGET.get()), has(ModItems.CAST_IRON_NUGGET.get()))
                .save(output);

        // Foundry machines (T1 materials only).
        // Crucible melter: casing body with a grate firepot at its heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CRUCIBLE_MELTER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('F', ModBlocks.CAST_IRON_GRATE.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("###")
                .pattern("GFG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);

        // Alloy mixer: casing body, cast-iron gear heart, lead plate base.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.ALLOY_MIXER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('R', ModItems.CAST_IRON_GEAR.get())
                .define('L', ModItems.LEAD_PLATE.get())
                .pattern("###")
                .pattern("GRG")
                .pattern("LLL")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);

        // Casting stamper: casing body with a plate ram at its heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CASTING_STAMPER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("###")
                .pattern("GPG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
                .save(output);


        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.ORE_WASHER.get())
                .define('#', ModBlocks.BRONZE_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('R', ModItems.BRONZE_GEAR.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .pattern("###")
                .pattern("GRG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_SAW.get())
                .define('#', ModBlocks.BRONZE_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('R', ModItems.BRONZE_GEAR.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .pattern("#R#")
                .pattern("GRG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_PUMP.get())
                .define('#', ModBlocks.BRONZE_CASING.get())
                .define('F', ModBlocks.BRONZE_FLUID_PIPE.get())
                .define('R', ModItems.BRONZE_GEAR.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .pattern("###")
                .pattern("FRF")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        // Tantalum casing: tantalum plates around a lead plate core.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.TANTALUM_CASING.get())
                .define('T', ModItems.TANTALUM_PLATE.get())
                .define('L', ModItems.LEAD_PLATE.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .pattern("TTT")
                .pattern("LCL")
                .pattern("TTT")
                .unlockedBy(getHasName(ModItems.TANTALUM_PLATE.get()), has(ModItems.TANTALUM_PLATE.get()))
                .save(output);

        // High-pressure boiler controller: bronze casing with a forged-glass window.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("BBB")
                .pattern("GPG")
                .pattern("BBB")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        // High-pressure boiler vent: bronze casing with a cast-iron grate.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.HIGH_PRESSURE_BOILER_VENT.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('F', ModBlocks.CAST_IRON_GRATE.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .pattern("BBB")
                .pattern("BFB")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        // Magma Core shell: tantalum casing with a palladium gear heart.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.MAGMA_CORE_CONTROLLER.get())
                .define('B', ModBlocks.TANTALUM_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('P', ModItems.PALLADIUM_GEAR.get())
                .pattern("BBB")
                .pattern("GPG")
                .pattern("BBB")
                .unlockedBy(getHasName(ModBlocks.TANTALUM_CASING.get()), has(ModBlocks.TANTALUM_CASING.get()))
                .save(output);


        // Distillation alembic: bronze casing, forged glass, cinder-gold and copper plates.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.DISTILLATION_ALEMBIC.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('C', ModItems.CINDER_GOLD_PLATE.get())
                .define('P', ModItems.COPPER_PLATE.get())
                .pattern("BBB")
                .pattern("GCG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        // Quenching bath: bronze casing with a tantalum quench basin and palladium lining.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.QUENCHING_BATH.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('T', ModItems.TANTALUM_PLATE.get())
                .define('G', ModItems.CINDER_GOLD_GEAR.get())
                .define('P', ModItems.PALLADIUM_INGOT.get())
                .pattern("BTB")
                .pattern("TGT")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.TANTALUM_PLATE.get()), has(ModItems.TANTALUM_PLATE.get()))
                .save(output);


        // Cooling jacket: cast-iron casing with a tantalum frame around a palladium core.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.COOLING_JACKET.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('T', ModItems.TANTALUM_PLATE.get())
                .define('L', ModItems.PALLADIUM_PLATE.get())
                .define('P', ModItems.PALLADIUM_INGOT.get())
                .pattern("#T#")
                .pattern("TLT")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.TANTALUM_PLATE.get()), has(ModItems.TANTALUM_PLATE.get()))
                .save(output);

        // Subterranean bore: bronze casing reinforced with cinder gold plates and twin bronze gears.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.SUBTERRANEAN_BORE.get())
                .define('#', ModBlocks.BRONZE_CASING.get())
                .define('C', ModItems.CINDER_GOLD_PLATE.get())
                .define('R', ModItems.BRONZE_GEAR.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .pattern("###")
                .pattern("CRC")
                .pattern("PRP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        // Automation line: single precision gearwork anchored at the center with a vanilla control part on top.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_CRAFTER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModItems.PRECISION_GEARWORK.get())
                .define('W', net.minecraft.world.level.block.Blocks.CRAFTING_TABLE)
                .pattern("#W#")
                .pattern("#G#")
                .pattern("###")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_BREAKER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModItems.PRECISION_GEARWORK.get())
                .define('P', Items.IRON_PICKAXE)
                .pattern("#P#")
                .pattern("#G#")
                .pattern("###")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_PLACER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModItems.PRECISION_GEARWORK.get())
                .define('P', net.minecraft.world.level.block.Blocks.PISTON)
                .pattern("#P#")
                .pattern("#G#")
                .pattern("###")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.FLUID_BOTTLER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModItems.PRECISION_GEARWORK.get())
                .define('B', Items.BUCKET)
                .pattern("#B#")
                .pattern("#G#")
                .pattern("###")
                .unlockedBy(getHasName(ModItems.PRECISION_GEARWORK.get()), has(ModItems.PRECISION_GEARWORK.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.SLAG_DRAIN.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.CAST_IRON_GRATE.get())
                .define('M', net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                .pattern("#G#")
                .pattern("#M#")
                .pattern("###")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_GRATE.get()), has(ModBlocks.CAST_IRON_GRATE.get()))
                .save(output);

        // Large bronze vault: bronze shell around a chest core, cast-iron base.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.LARGE_BRONZE_VAULT.get())
                .define('#', ModBlocks.BRONZE_CASING.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .define('I', ModItems.CAST_IRON_PLATE.get())
                .define('C', net.minecraft.world.level.block.Blocks.CHEST)
                .pattern("###")
                .pattern("PCP")
                .pattern("III")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        // Large bronze tank: glass windows over a bronze shell with a cast-iron reservoir.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.LARGE_BRONZE_TANK.get())
                .define('#', ModBlocks.BRONZE_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('P', ModItems.BRONZE_PLATE.get())
                .define('T', ModBlocks.CAST_IRON_TANK.get())
                .pattern("G#G")
                .pattern("GTG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);


        // Cinder gold heatproof fluid pipe: unified 1-row recipe (3 cinder gold ingots -> 8 pipes).
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), 8)
                .define('I', ModItems.CINDER_GOLD_INGOT.get())
                .pattern("III")
                .unlockedBy(getHasName(ModItems.CINDER_GOLD_INGOT.get()), has(ModItems.CINDER_GOLD_INGOT.get()))
                .save(output);

        // Steam digester (Era 2): bronze-clad autoclave with relief valve, gauges, tank, and bronze pipe.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_DIGESTER.get())
                .define('B', ModBlocks.BRONZE_CASING.get())
                .define('V', ModBlocks.SAFETY_RELIEF_VALVE.get())
                .define('G', ModBlocks.PRESSURE_GAUGE.get())
                .define('T', ModBlocks.CAST_IRON_TANK.get())
                .define('P', ModBlocks.BRONZE_FLUID_PIPE.get())
                .pattern("BVB")
                .pattern("GTG")
                .pattern("BPB")
                .unlockedBy(getHasName(ModBlocks.BRONZE_CASING.get()), has(ModBlocks.BRONZE_CASING.get()))
                .save(output);

        buildWashingRecipes(output);
        buildSawingRecipes(output);
        buildCrushingRecipes(output);
        buildSteamSmeltingRecipes(output);
        buildRollingRecipes(output);
        buildMeltingRecipes(output);
        buildAlloyingRecipes(output);
        buildCastingRecipes(output);
        buildDistillingRecipes(output);
        buildDigestingRecipes(output);
        buildQuenchingRecipes(output);
        buildCoreForgingRecipes(output);
    }

    private static void washing(RecipeOutput output, String name, TagKey<Item> inputTag,
            ItemLike primary, ItemLike bonusPrimary, ItemLike bonusByproduct) {
        washing(output, name, Ingredient.of(inputTag), primary, bonusPrimary, bonusByproduct);
    }

    private static void washing(RecipeOutput output, String name, Ingredient input,
            ItemLike primary, ItemLike bonusPrimary, ItemLike bonusByproduct) {
        WashingRecipe recipe = new WashingRecipe(
                input,
                new ItemStack(primary),
                bonusPrimary == null ? ItemStack.EMPTY : new ItemStack(bonusPrimary, 2),
                0.33F,
                bonusByproduct == null ? ItemStack.EMPTY : new ItemStack(bonusByproduct, 2),
                0.33F, 1000, 100);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washing/" + name), recipe, null);
    }

    private static void washing(RecipeOutput output, String name, Ingredient input,
            ItemStack primary, ItemStack bonusPrimary, float bonusPrimaryChance) {
        WashingRecipe recipe = new WashingRecipe(
                input, primary, bonusPrimary, bonusPrimaryChance,
                ItemStack.EMPTY, 0.0F, 1000, 100);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washing/" + name), recipe, null);
    }

    private static void washing(RecipeOutput output, String name, Ingredient input,
            ItemStack primary, ItemStack bonusPrimary, float bonusPrimaryChance,
            ItemStack bonusByproduct, float bonusByproductChance) {
        WashingRecipe recipe = new WashingRecipe(
                input, primary, bonusPrimary, bonusPrimaryChance,
                bonusByproduct, bonusByproductChance, 1000, 100);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washing/" + name), recipe, null);
    }

    private static void buildWashingRecipes(RecipeOutput output) {
        // Metal washing takes raw ore only, never metal dust. This keeps the
        // ingot -> crusher -> dust route from ever re-entering the washer, so the
        // dust -> smelt -> ingot -> dust loop cannot multiply metal.
        // 1 raw ore -> 1 metal dust + 5 same-metal nuggets (100%)
        //            + 3 byproduct nuggets (50%) = ~1.72 ingots expected,
        // strictly above the Tier 1 crusher's 1.5 ingots from 1 raw ore.
        washing(output, "iron", Ingredient.of(itemTag("raw_materials/iron")),
                new ItemStack(ModItems.IRON_DUST.get()),
                new ItemStack(Items.IRON_NUGGET, 5), 1.0F,
                new ItemStack(ModItems.TIN_NUGGET.get(), 3), 0.5F);
        washing(output, "copper", Ingredient.of(itemTag("raw_materials/copper")),
                new ItemStack(ModItems.COPPER_DUST.get()),
                new ItemStack(ModItems.COPPER_NUGGET.get(), 5), 1.0F,
                new ItemStack(Items.GOLD_NUGGET, 3), 0.5F);
        washing(output, "gold", Ingredient.of(itemTag("raw_materials/gold")),
                new ItemStack(ModItems.GOLD_DUST.get()),
                new ItemStack(Items.GOLD_NUGGET, 5), 1.0F,
                new ItemStack(ModItems.COPPER_NUGGET.get(), 3), 0.5F);
        washing(output, "tin", Ingredient.of(itemTag("raw_materials/tin")),
                new ItemStack(ModItems.TIN_DUST.get()),
                new ItemStack(ModItems.TIN_NUGGET.get(), 5), 1.0F,
                new ItemStack(ModItems.LEAD_NUGGET.get(), 3), 0.5F);
        washing(output, "lead", Ingredient.of(itemTag("raw_materials/lead")),
                new ItemStack(ModItems.LEAD_DUST.get()),
                new ItemStack(ModItems.LEAD_NUGGET.get(), 5), 1.0F,
                new ItemStack(Items.IRON_NUGGET, 3), 0.5F);
        // Vanilla-material washing: gravel sifts to flint with iron flecks.
        washing(output, "gravel", Ingredient.of(Items.GRAVEL), Items.FLINT, Items.IRON_NUGGET, null);
        washing(output, "sand", Ingredient.of(Items.SAND), Items.CLAY_BALL, null, null);
        washing(output, "soul_sand", Ingredient.of(Items.SOUL_SAND),
                new ItemStack(Items.QUARTZ), new ItemStack(Items.GOLD_NUGGET, 1), 0.20F);
        washing(output, "red_sand", Ingredient.of(Items.RED_SAND),
                new ItemStack(Items.CLAY_BALL), new ItemStack(Items.GOLD_NUGGET, 1), 0.25F);
        washing(output, "mud", Ingredient.of(Items.MUD), Items.CLAY_BALL, null, null);
        washing(output, "white_concrete", Ingredient.of(Items.WHITE_CONCRETE_POWDER),
                Items.WHITE_CONCRETE, null, null);
        washing(output, "orange_concrete", Ingredient.of(Items.ORANGE_CONCRETE_POWDER),
                Items.ORANGE_CONCRETE, null, null);
        washing(output, "magenta_concrete", Ingredient.of(Items.MAGENTA_CONCRETE_POWDER),
                Items.MAGENTA_CONCRETE, null, null);
        washing(output, "light_blue_concrete", Ingredient.of(Items.LIGHT_BLUE_CONCRETE_POWDER),
                Items.LIGHT_BLUE_CONCRETE, null, null);
        washing(output, "yellow_concrete", Ingredient.of(Items.YELLOW_CONCRETE_POWDER),
                Items.YELLOW_CONCRETE, null, null);
        washing(output, "lime_concrete", Ingredient.of(Items.LIME_CONCRETE_POWDER),
                Items.LIME_CONCRETE, null, null);
        washing(output, "pink_concrete", Ingredient.of(Items.PINK_CONCRETE_POWDER),
                Items.PINK_CONCRETE, null, null);
        washing(output, "gray_concrete", Ingredient.of(Items.GRAY_CONCRETE_POWDER),
                Items.GRAY_CONCRETE, null, null);
        washing(output, "light_gray_concrete", Ingredient.of(Items.LIGHT_GRAY_CONCRETE_POWDER),
                Items.LIGHT_GRAY_CONCRETE, null, null);
        washing(output, "cyan_concrete", Ingredient.of(Items.CYAN_CONCRETE_POWDER),
                Items.CYAN_CONCRETE, null, null);
        washing(output, "purple_concrete", Ingredient.of(Items.PURPLE_CONCRETE_POWDER),
                Items.PURPLE_CONCRETE, null, null);
        washing(output, "blue_concrete", Ingredient.of(Items.BLUE_CONCRETE_POWDER),
                Items.BLUE_CONCRETE, null, null);
        washing(output, "brown_concrete", Ingredient.of(Items.BROWN_CONCRETE_POWDER),
                Items.BROWN_CONCRETE, null, null);
        washing(output, "green_concrete", Ingredient.of(Items.GREEN_CONCRETE_POWDER),
                Items.GREEN_CONCRETE, null, null);
        washing(output, "red_concrete", Ingredient.of(Items.RED_CONCRETE_POWDER),
                Items.RED_CONCRETE, null, null);
        washing(output, "black_concrete", Ingredient.of(Items.BLACK_CONCRETE_POWDER),
                Items.BLACK_CONCRETE, null, null);

        // Cross-mod industrial metals: raw ore washing (dust 1 + 5 nuggets, no byproduct).
        for (String metal : List.of("zinc", "silver", "nickel", "aluminum", "osmium", "uranium")) {
            washingCompat(output, "compat_" + metal + "_raw",
                    "raw_materials/" + metal, "dusts/" + metal, "nuggets/" + metal);
        }

        // Cross-mod sulfur extraction from netherrack (no input collision in washing).
        WashingRecipe netherrackSulfur = new WashingRecipe(
                Ingredient.of(Items.NETHERRACK),
                ItemStack.EMPTY, Optional.of(itemTag("dusts/sulfur")), 1,
                ItemStack.EMPTY, Optional.empty(), 1, 0.0F,
                ItemStack.EMPTY, Optional.empty(), 1, 0.0F,
                1000, 100, TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES,
                5.0F, 0.0F);
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washing/compat_netherrack_sulfur"),
                netherrackSulfur, null, allTagsNonEmpty("dusts/sulfur"));
    }

    private static ICondition allTagsNonEmpty(String... cTagPaths) {
        List<ICondition> conds = new java.util.ArrayList<>(cTagPaths.length);
        for (String path : cTagPaths) {
            conds.add(new NotCondition(new TagEmptyCondition(
                    ResourceLocation.fromNamespaceAndPath("c", path))));
        }
        return conds.size() == 1 ? conds.get(0) : new AndCondition(conds);
    }

    private static void washingCompat(RecipeOutput output, String name, String rawTagPath,
            String dustTagPath, String nuggetTagPath) {
        var recipe = new WashingRecipe(
                Ingredient.of(itemTag(rawTagPath)),
                ItemStack.EMPTY, Optional.of(itemTag(dustTagPath)), 1,
                ItemStack.EMPTY, Optional.of(itemTag(nuggetTagPath)), 5, 1.0F,
                ItemStack.EMPTY, Optional.empty(), 1, 0.0F,
                1000, 100, TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES);
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washing/" + name),
                recipe, null, allTagsNonEmpty(rawTagPath, dustTagPath, nuggetTagPath));
    }

    private static void sawing(RecipeOutput output, String name, ItemLike input, ItemLike outputItem) {
        SawingRecipe recipe = new SawingRecipe(
                Ingredient.of(input), new ItemStack(outputItem, 6),
                new ItemStack(ModItems.SAWDUST.get()), 0.25F, 40);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sawing/" + name), recipe, null);
    }

    private static void sawing(RecipeOutput output, String name, Ingredient input, ItemStack outputItem,
            ItemStack secondary, float secondaryChance, int ticks) {
        SawingRecipe recipe = new SawingRecipe(input, outputItem, secondary, secondaryChance, ticks);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sawing/" + name), recipe, null);
    }

    private static void buildSawingRecipes(RecipeOutput output) {
        sawing(output, "oak", Items.OAK_LOG, Items.OAK_PLANKS);
        sawing(output, "spruce", Items.SPRUCE_LOG, Items.SPRUCE_PLANKS);
        sawing(output, "birch", Items.BIRCH_LOG, Items.BIRCH_PLANKS);
        sawing(output, "jungle", Items.JUNGLE_LOG, Items.JUNGLE_PLANKS);
        sawing(output, "acacia", Items.ACACIA_LOG, Items.ACACIA_PLANKS);
        sawing(output, "dark_oak", Items.DARK_OAK_LOG, Items.DARK_OAK_PLANKS);
        sawing(output, "mangrove", Items.MANGROVE_LOG, Items.MANGROVE_PLANKS);
        sawing(output, "cherry", Items.CHERRY_LOG, Items.CHERRY_PLANKS);
        sawing(output, "crimson_stem", Items.CRIMSON_STEM, Items.CRIMSON_PLANKS);
        sawing(output, "warped_stem", Items.WARPED_STEM, Items.WARPED_PLANKS);
        sawing(output, "bamboo_block", Ingredient.of(Items.BAMBOO_BLOCK),
                new ItemStack(Items.BAMBOO_PLANKS, 6), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "planks", Ingredient.of(ItemTags.PLANKS),
                new ItemStack(Items.STICK, 4), new ItemStack(ModItems.SAWDUST.get(), 1), 0.5F, 40);
        // Wood product disassembly (strictly below crafting cost to prevent loops).
        sawing(output, "disassemble_chest", Ingredient.of(Items.CHEST),
                new ItemStack(Items.OAK_PLANKS, 4), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "disassemble_crafting_table", Ingredient.of(Items.CRAFTING_TABLE),
                new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "disassemble_barrel", Ingredient.of(Items.BARREL),
                new ItemStack(Items.OAK_PLANKS, 4), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "disassemble_bookshelf", Ingredient.of(Items.BOOKSHELF),
                new ItemStack(Items.BOOK, 3), new ItemStack(ModItems.SAWDUST.get(), 2), 1.0F, 40);
        sawing(output, "disassemble_ladder", Ingredient.of(Items.LADDER),
                new ItemStack(Items.STICK, 2), new ItemStack(ModItems.SAWDUST.get(), 1), 0.5F, 40);
        sawing(output, "disassemble_beds", Ingredient.of(ItemTags.BEDS),
                new ItemStack(Items.WHITE_WOOL, 2), new ItemStack(ModItems.SAWDUST.get(), 1), 0.5F, 40);
        sawing(output, "disassemble_wooden_doors", Ingredient.of(ItemTags.WOODEN_DOORS),
                new ItemStack(Items.STICK, 2), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "disassemble_wooden_trapdoors", Ingredient.of(ItemTags.WOODEN_TRAPDOORS),
                new ItemStack(Items.STICK, 2), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "disassemble_wooden_fences", Ingredient.of(ItemTags.WOODEN_FENCES),
                new ItemStack(Items.STICK, 2), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "disassemble_fence_gates", Ingredient.of(ItemTags.FENCE_GATES),
                new ItemStack(Items.STICK, 2), new ItemStack(ModItems.SAWDUST.get(), 1), 1.0F, 40);
        sawing(output, "disassemble_boats", Ingredient.of(ItemTags.BOATS),
                new ItemStack(Items.STICK, 4), new ItemStack(ModItems.SAWDUST.get(), 2), 1.0F, 40);
    }

    private static void buildCrushingRecipes(RecipeOutput output) {
        crushing(output, "raw_iron", Items.RAW_IRON, ModItems.IRON_DUST.get(), 1,
                ModItems.IRON_DUST.get(), 1, 0.5F);
        crushing(output, "raw_copper", Items.RAW_COPPER, ModItems.COPPER_DUST.get(), 1,
                ModItems.COPPER_DUST.get(), 1, 0.5F);
        crushing(output, "raw_gold", Items.RAW_GOLD, ModItems.GOLD_DUST.get(), 1,
                ModItems.GOLD_DUST.get(), 1, 0.5F);
        crushing(output, "raw_tin", ModItems.RAW_TIN.get(), ModItems.TIN_DUST.get(), 1,
                ModItems.TIN_DUST.get(), 1, 0.5F);
        crushing(output, "raw_lead", ModItems.RAW_LEAD.get(), ModItems.LEAD_DUST.get(), 1,
                ModItems.LEAD_DUST.get(), 1, 0.5F);
        crushing(output, "cobblestone", Items.COBBLESTONE, Items.GRAVEL, 1, null, 0, 0.0F);
        crushing(output, "gravel", Items.GRAVEL, Items.SAND, 1, null, 0, 0.0F);
        crushing(output, "sandstone", Items.SANDSTONE, Items.SAND, 4, null, 0, 0.0F);
        crushing(output, "netherrack", Items.NETHERRACK, Items.GLOWSTONE_DUST, 1, Items.QUARTZ, 1, 0.25F);
        crushing(output, "coal", Ingredient.of(ItemTags.COALS), ModItems.COAL_DUST.get(), 1, null, 0, 0.0F);
        crushing(output, "iron_ingot", Items.IRON_INGOT, ModItems.IRON_DUST.get(), 1, null, 0, 0.0F);
        crushing(output, "copper_ingot", Items.COPPER_INGOT, ModItems.COPPER_DUST.get(), 1, null, 0, 0.0F);
        crushing(output, "gold_ingot", Items.GOLD_INGOT, ModItems.GOLD_DUST.get(), 1, null, 0, 0.0F);
        crushing(output, "cast_iron_ingot", ModItems.CAST_IRON_INGOT.get(), ModItems.CAST_IRON_DUST.get(), 1,
                null, 0, 0.0F);
        crushing(output, "tin_ingot", ModItems.TIN_INGOT.get(), ModItems.TIN_DUST.get(), 1, null, 0, 0.0F);
        crushing(output, "lead_ingot", ModItems.LEAD_INGOT.get(), ModItems.LEAD_DUST.get(), 1, null, 0, 0.0F);
        crushing(output, "bronze_ingot", ModItems.BRONZE_INGOT.get(), ModItems.BRONZE_DUST.get(), 1,
                null, 0, 0.0F);
        crushing(output, "cinder_gold_ingot", ModItems.CINDER_GOLD_INGOT.get(), ModItems.CINDER_GOLD_DUST.get(), 1,
                null, 0, 0.0F);
        crushing(output, "tantalum_ingot", ModItems.TANTALUM_INGOT.get(), ModItems.TANTALUM_DUST.get(), 1,
                null, 0, 0.0F);
        crushing(output, "palladium_ingot", ModItems.PALLADIUM_INGOT.get(), ModItems.PALLADIUM_DUST.get(), 1,
                null, 0, 0.0F);
        crushing(output, "moltanium_ingot", ModItems.MOLTANIUM_INGOT.get(), ModItems.MOLTANIUM_DUST.get(), 1,
                null, 0, 0.0F);
        // Vanilla rock and gem recycling. Andesite yields sand so it never closes a loop with gravel rolling.
        crushing(output, "andesite", Items.ANDESITE, Items.SAND, 1, Items.FLINT, 1, 0.25F);
        crushing(output, "tuff", Items.TUFF, Items.GRAVEL, 1, Items.IRON_NUGGET, 1, 0.25F);
        crushing(output, "diorite", Items.DIORITE, Items.GRAVEL, 1, Items.QUARTZ, 1, 0.15F);
        crushing(output, "granite", Items.GRANITE, Items.GRAVEL, 1, Items.REDSTONE, 1, 0.15F);
        crushing(output, "deepslate", Items.DEEPSLATE, Items.COBBLED_DEEPSLATE, 1, null, 0, 0.0F);
        crushing(output, "stone_bricks", Items.STONE_BRICKS, Items.CRACKED_STONE_BRICKS, 1, null, 0, 0.0F);
        crushing(output, "amethyst_block", Items.AMETHYST_BLOCK, Items.AMETHYST_SHARD, 4, null, 0, 0.0F);
        crushing(output, "quartz_block", Items.QUARTZ_BLOCK, Items.QUARTZ, 4, null, 0, 0.0F);
        crushing(output, "bone", Items.BONE, Items.BONE_MEAL, 5, Items.BONE_MEAL, 1, 0.5F);
        crushing(output, "blaze_rod", Items.BLAZE_ROD, Items.BLAZE_POWDER, 3, Items.BLAZE_POWDER, 1, 0.5F);
        crushing(output, "wool", Ingredient.of(ItemTags.WOOL), Items.STRING, 4, null, 0, 0.0F);
        // Flowers crush into dye: three dye per small flower, four per double flower.
        crushing(output, "dandelion", Items.DANDELION, Items.YELLOW_DYE, 3, null, 0, 0.0F);
        crushing(output, "poppy", Items.POPPY, Items.RED_DYE, 3, null, 0, 0.0F);
        crushing(output, "blue_orchid", Items.BLUE_ORCHID, Items.LIGHT_BLUE_DYE, 3, null, 0, 0.0F);
        crushing(output, "allium", Items.ALLIUM, Items.MAGENTA_DYE, 3, null, 0, 0.0F);
        crushing(output, "azure_bluet", Items.AZURE_BLUET, Items.WHITE_DYE, 3, null, 0, 0.0F);
        crushing(output, "red_tulip", Items.RED_TULIP, Items.RED_DYE, 3, null, 0, 0.0F);
        crushing(output, "orange_tulip", Items.ORANGE_TULIP, Items.ORANGE_DYE, 3, null, 0, 0.0F);
        crushing(output, "white_tulip", Items.WHITE_TULIP, Items.WHITE_DYE, 3, null, 0, 0.0F);
        crushing(output, "pink_tulip", Items.PINK_TULIP, Items.PINK_DYE, 3, null, 0, 0.0F);
        crushing(output, "oxeye_daisy", Items.OXEYE_DAISY, Items.WHITE_DYE, 3, null, 0, 0.0F);
        crushing(output, "cornflower", Items.CORNFLOWER, Items.BLUE_DYE, 3, null, 0, 0.0F);
        crushing(output, "lily_of_the_valley", Items.LILY_OF_THE_VALLEY, Items.WHITE_DYE, 3, null, 0, 0.0F);
        crushing(output, "sunflower", Items.SUNFLOWER, Items.YELLOW_DYE, 4, null, 0, 0.0F);
        crushing(output, "lilac", Items.LILAC, Items.MAGENTA_DYE, 4, null, 0, 0.0F);
        crushing(output, "rose_bush", Items.ROSE_BUSH, Items.RED_DYE, 4, null, 0, 0.0F);
        crushing(output, "peony", Items.PEONY, Items.PINK_DYE, 4, null, 0, 0.0F);

        // Cross-mod industrial metals: raw ore (1 + 50% dust = 1.5x) & ore block (2 dust).
        for (String metal : List.of("zinc", "silver", "nickel", "aluminum", "osmium", "uranium")) {
            crushingCompat(output, "compat_raw_" + metal,
                    Ingredient.of(itemTag("raw_materials/" + metal)),
                    "dusts/" + metal, 1, "dusts/" + metal, 1, 0.5F,
                    "raw_materials/" + metal, "dusts/" + metal);
            crushingCompat(output, "compat_ore_" + metal,
                    Ingredient.of(itemTag("ores/" + metal)),
                    "dusts/" + metal, 2, null, 1, 0.0F,
                    "ores/" + metal, "dusts/" + metal);
        }

        // Cross-mod 1:1 non-progression-skipping crushing (AE2 / Mekanism / Create).
        crushingCompat(output, "compat_certus_quartz",
                Ingredient.of(itemTag("gems/certus_quartz")),
                "dusts/certus_quartz", 1, null, 1, 0.0F,
                "gems/certus_quartz", "dusts/certus_quartz");
        crushingCompat(output, "compat_fluix",
                Ingredient.of(itemTag("gems/fluix")),
                "dusts/fluix", 1, null, 1, 0.0F,
                "gems/fluix", "dusts/fluix");
        crushingCompat(output, "compat_ender_pearl",
                Ingredient.of(Items.ENDER_PEARL),
                "dusts/ender_pearl", 1, null, 1, 0.0F,
                "dusts/ender_pearl");
        crushingCompat(output, "compat_fluorite",
                Ingredient.of(itemTag("gems/fluorite")),
                "dusts/fluorite", 1, null, 1, 0.0F,
                "gems/fluorite", "dusts/fluorite");
        crushingCompat(output, "compat_charcoal",
                Ingredient.of(Items.CHARCOAL),
                "dusts/charcoal", 1, null, 1, 0.0F,
                "dusts/charcoal");
        crushingCompat(output, "compat_wheat_flour",
                Ingredient.of(Items.WHEAT),
                "flours/wheat", 1, "flours/wheat", 1, 0.5F,
                "flours/wheat");
    }

    private static void crushingCompat(RecipeOutput output, String name, Ingredient input,
            String primaryTagPath, int primaryCount, String secondaryTagPath, int secondaryCount,
            float secondaryChance, String... requiredTagPaths) {
        var recipe = new CrushingRecipe(
                input, ItemStack.EMPTY, ItemStack.EMPTY, secondaryChance, 100,
                Optional.of(itemTag(primaryTagPath)), primaryCount,
                secondaryTagPath == null ? Optional.empty() : Optional.of(itemTag(secondaryTagPath)),
                secondaryCount, TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES);
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "crushing/" + name),
                recipe, null, allTagsNonEmpty(requiredTagPaths));
    }

    private static void buildRollingRecipes(RecipeOutput output) {
        // Ingot -> plate, 1:1.
        rolling(output, "cast_iron_plate", ModItems.CAST_IRON_INGOT.get(), 1, ModItems.CAST_IRON_PLATE.get(), 1);
        rolling(output, "tin_plate", ModItems.TIN_INGOT.get(), 1, ModItems.TIN_PLATE.get(), 1);
        rolling(output, "lead_plate", ModItems.LEAD_INGOT.get(), 1, ModItems.LEAD_PLATE.get(), 1);
        rolling(output, "iron_plate", Items.IRON_INGOT, 1, ModItems.IRON_PLATE.get(), 1);
        rolling(output, "copper_plate", Items.COPPER_INGOT, 1, ModItems.COPPER_PLATE.get(), 1);
        rolling(output, "gold_plate", Items.GOLD_INGOT, 1, ModItems.GOLD_PLATE.get(), 1);
        rolling(output, "bronze_plate", ModItems.BRONZE_INGOT.get(), 1, ModItems.BRONZE_PLATE.get(), 1);
        rolling(output, "cinder_gold_plate", ModItems.CINDER_GOLD_INGOT.get(), 1, ModItems.CINDER_GOLD_PLATE.get(), 1);
        // Four plates -> one gear.
        rolling(output, "cast_iron_gear", ModItems.CAST_IRON_PLATE.get(), 4, ModItems.CAST_IRON_GEAR.get(), 1);
        rolling(output, "tin_gear", ModItems.TIN_PLATE.get(), 4, ModItems.TIN_GEAR.get(), 1);
        rolling(output, "lead_gear", ModItems.LEAD_PLATE.get(), 4, ModItems.LEAD_GEAR.get(), 1);
        rolling(output, "iron_gear", ModItems.IRON_PLATE.get(), 4, ModItems.IRON_GEAR.get(), 1);
        rolling(output, "copper_gear", ModItems.COPPER_PLATE.get(), 4, ModItems.COPPER_GEAR.get(), 1);
        rolling(output, "bronze_gear", ModItems.BRONZE_PLATE.get(), 4, ModItems.BRONZE_GEAR.get(), 1);
        rolling(output, "cinder_gold_gear", ModItems.CINDER_GOLD_PLATE.get(), 4, ModItems.CINDER_GOLD_GEAR.get(), 1);
        rolling(output, "tantalum_plate", ModItems.TANTALUM_INGOT.get(), 1, ModItems.TANTALUM_PLATE.get(), 1);
        rolling(output, "tantalum_gear", ModItems.TANTALUM_PLATE.get(), 4, ModItems.TANTALUM_GEAR.get(), 1);
        rolling(output, "palladium_plate", ModItems.PALLADIUM_INGOT.get(), 1, ModItems.PALLADIUM_PLATE.get(), 1);
        rolling(output, "palladium_gear", ModItems.PALLADIUM_PLATE.get(), 4, ModItems.PALLADIUM_GEAR.get(), 1);
        rolling(output, "moltanium_plate", ModItems.MOLTANIUM_INGOT.get(), 1, ModItems.MOLTANIUM_PLATE.get(), 1);
        rolling(output, "moltanium_gear", ModItems.MOLTANIUM_PLATE.get(), 4, ModItems.MOLTANIUM_GEAR.get(), 1);
        // Sawdust briquette: the roller presses 3 sawdust instead of 4.
        rolling(output, "sawdust_briquette", ModItems.SAWDUST.get(), 3, ModItems.SAWDUST_BRIQUETTE.get(), 1);
        // Vanilla resources and building blocks, batch-pressed.
        rolling(output, "smooth_stone", Items.COBBLESTONE, 1, Items.SMOOTH_STONE, 1);
        rolling(output, "stone_bricks", Items.STONE, 1, Items.STONE_BRICKS, 1);
        rolling(output, "deepslate_bricks", Items.COBBLED_DEEPSLATE, 1, Items.DEEPSLATE_BRICKS, 1);
        rolling(output, "deepslate_tiles", Items.DEEPSLATE_BRICKS, 1, Items.DEEPSLATE_TILES, 1);
        // Vanilla helper presses.
        rolling(output, "cobbled_deepslate", Items.COBBLESTONE, 2, Items.COBBLED_DEEPSLATE, 1);
        rolling(output, "ice", Items.SNOWBALL, 4, Items.ICE, 1);
        rolling(output, "packed_ice", Items.ICE, 4, Items.PACKED_ICE, 1);
        rolling(output, "blue_ice", Items.PACKED_ICE, 4, Items.BLUE_ICE, 1);
        rolling(output, "paper", Items.SUGAR_CANE, 1, Items.PAPER, 2);
        rolling(output, "andesite", Items.GRAVEL, 2, Items.ANDESITE, 1);
        rolling(output, "tuff", Items.COBBLED_DEEPSLATE, 2, Items.TUFF, 1);

        // Cross-mod industrial metals: 1:1 plate rolling (rods excluded to avoid ingot input collision).
        for (String metal : List.of("zinc", "silver", "nickel", "aluminum", "osmium", "uranium",
                "brass", "electrum", "invar", "constantan", "steel")) {
            rollingCompat(output, "compat_" + metal + "_plate", "ingots/" + metal, "plates/" + metal, 1);
        }
    }

    private static void rollingCompat(RecipeOutput output, String name, String inputTagPath,
            String resultTagPath, int resultCount) {
        var recipe = new RollingRecipe(
                Ingredient.of(itemTag(inputTagPath)), 1, ItemStack.EMPTY,
                Optional.of(itemTag(resultTagPath)), resultCount, 60,
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES);
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "rolling/" + name),
                recipe, null, allTagsNonEmpty(inputTagPath, resultTagPath));
    }

    private static void rolling(RecipeOutput output, String name, ItemLike input, int inputCount,
            ItemLike result, int resultCount) {
        RollingRecipe recipe = new RollingRecipe(
                Ingredient.of(input), inputCount, new ItemStack(result, resultCount), 60);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "rolling/" + name), recipe, null);
    }

    private static void buildSteamSmeltingRecipes(RecipeOutput output) {
        SteamSmeltingRecipe recipe = new SteamSmeltingRecipe(
                Ingredient.of(Items.IRON_INGOT), 2,
                Ingredient.of(ItemTags.COALS), 1,
                new ItemStack(ModItems.CAST_IRON_INGOT.get(), 2), 80);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_smelting/cast_iron"), recipe, null);

        SteamSmeltingRecipe briquetteToCharcoal = new SteamSmeltingRecipe(
                Ingredient.of(ModItems.SAWDUST_BRIQUETTE.get()), 1,
                Ingredient.EMPTY, 0,
                new ItemStack(Items.CHARCOAL, 2), 80);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                "steam_smelting/sawdust_charcoal"), briquetteToCharcoal, null);

        SteamSmeltingRecipe compatSilicon = new SteamSmeltingRecipe(
                Ingredient.of(itemTag("gems/quartz")), 1,
                Ingredient.of(ModItems.COAL_DUST.get()), 1,
                ItemStack.EMPTY,
                Optional.of(itemTag("silicon")), 2,
                List.of("ae2", "refinedstorage", "enderio", "oritech"),
                100, 5.0F, 0.0F);
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_smelting/compat_silicon"),
                compatSilicon, null, allTagsNonEmpty("gems/quartz", "silicon"));
    }

    private static void crushing(RecipeOutput output, String name, ItemLike input,
            ItemLike primary, int primaryCount, @javax.annotation.Nullable ItemLike secondary,
            int secondaryCount, float secondaryChance) {
        crushing(output, name, Ingredient.of(input), primary, primaryCount, secondary, secondaryCount,
                secondaryChance);
    }

    private static void crushing(RecipeOutput output, String name, Ingredient input,
            ItemLike primary, int primaryCount, @javax.annotation.Nullable ItemLike secondary,
            int secondaryCount, float secondaryChance) {
        ItemStack secondaryStack = secondary == null ? ItemStack.EMPTY : new ItemStack(secondary, secondaryCount);
        CrushingRecipe recipe = new CrushingRecipe(
                input,
                new ItemStack(primary, primaryCount),
                secondaryStack,
                secondaryChance,
                100);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "crushing/" + name), recipe, null);
    }

    private static void distilling(RecipeOutput output, String name, Ingredient inputA, int inputACount,
            Ingredient inputB, int inputBCount, MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, int ticks) {
        distilling(output, name, inputA, inputACount, inputB, inputBCount, inputFluid, outputFluid,
                ItemStack.EMPTY, ticks);
    }

    private static void distilling(RecipeOutput output, String name, Ingredient inputA, int inputACount,
            Ingredient inputB, int inputBCount, MoltaFluidStack inputFluid, MoltaFluidStack outputFluid,
            ItemStack result, int ticks) {
        DistillingRecipe recipe = new DistillingRecipe(inputA, inputACount, inputB, inputBCount,
                inputFluid, outputFluid, result, ticks);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "distilling/" + name), recipe, null);
    }

    private static void distillingTagged(RecipeOutput output, String name, Ingredient inputA, int inputACount,
            Ingredient inputB, int inputBCount, MoltaFluidStack inputFluid, Optional<TagKey<Fluid>> inputFluidTag,
            MoltaFluidStack outputFluid, ItemStack result, int ticks, float minBar, float maxBar) {
        DistillingRecipe recipe = new DistillingRecipe(inputA, inputACount, inputB, inputBCount,
                inputFluid, outputFluid, result, ticks, inputFluidTag, minBar, maxBar);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "distilling/" + name), recipe, null);
    }

    private static void buildDistillingRecipes(RecipeOutput output) {
        MoltaFluidStack water500 = new MoltaFluidStack(net.minecraft.world.level.material.Fluids.WATER, 500);
        MoltaFluidStack catalyst250 = new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 250);
        MoltaFluidStack lava1000 = new MoltaFluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000);
        distilling(output, "catalyst_oil", Ingredient.of(ItemTags.COALS), 2,
                Ingredient.of(itemTag("seeds")), 4, water500,
                new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 500), 120);
        distillingTagged(output, "catalyst_oil_from_plant_oil",
                Ingredient.of(ModItems.COAL_DUST.get()), 2,
                Ingredient.EMPTY, 0,
                new MoltaFluidStack(ModFluids.PLANT_OIL.get(), 250),
                Optional.of(cFluidTag("plantoil")),
                new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 1000),
                ItemStack.EMPTY, 120, 5.0F, 6.0F);
        // Industrial coolant: lapis mineral salt + lead dust thermal additive in water.
        distilling(output, "coolant_fluid", Ingredient.of(Items.LAPIS_LAZULI), 1,
                Ingredient.of(ModItems.LEAD_DUST.get()), 1, water500,
                new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(), 1000), 120);
        // Geothermal fuel, 100% overworld: lava + coal dust + a cinder-gold catalyst.
        distilling(output, "geothermal_fuel", Ingredient.of(ModItems.COAL_DUST.get()), 2,
                Ingredient.of(ModItems.CINDER_GOLD_DUST.get()), 1, lava1000,
                new MoltaFluidStack(ModFluids.GEOTHERMAL_FUEL.get(), 500), 120);
        // Alternative: catalyst oil + coal dust over a magma block (no lava plumbing).
        distilling(output, "geothermal_fuel_catalyst", Ingredient.of(ModItems.COAL_DUST.get()), 2,
                Ingredient.of(Items.MAGMA_BLOCK), 1, catalyst250,
                new MoltaFluidStack(ModFluids.GEOTHERMAL_FUEL.get(), 500), 120);
        // Rare-metal refining: raw ore + coal dust + catalyst oil in the alembic
        // yields two refined ingots. The dust keeps the same 1:1 reversible
        // route every other metal dust has (crush an ingot, smelt it back).
        distilling(output, "tantalum_refining", Ingredient.of(ModItems.RAW_TANTALUM.get()), 1,
                Ingredient.of(ModItems.COAL_DUST.get()), 1, catalyst250,
                MoltaFluidStack.EMPTY, new ItemStack(ModItems.TANTALUM_INGOT.get(), 2), 120);
        distilling(output, "palladium_refining", Ingredient.of(ModItems.RAW_PALLADIUM.get()), 1,
                Ingredient.of(ModItems.COAL_DUST.get()), 1, catalyst250,
                MoltaFluidStack.EMPTY, new ItemStack(ModItems.PALLADIUM_INGOT.get(), 2), 120);
        // Growth mist: any plant matter works, so modded and vanilla plants alike feed it.
        TagKey<Item> growthMistPlants = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "growth_mist_plants"));
        distilling(output, "growth_mist", Ingredient.of(growthMistPlants), 2,
                Ingredient.EMPTY, 0, water500,
                new MoltaFluidStack(ModFluids.GROWTH_MIST.get(), 1000), 120);
        // Healing mist: any food item works, including foods from other mods.
        distilling(output, "healing_mist", Ingredient.of(itemTag("foods")), 1,
                Ingredient.EMPTY, 0, water500,
                new MoltaFluidStack(ModFluids.HEALING_MIST.get(), 1000), 120);
        // Industrial vanilla reagents. Every output is a dead end for these
        // inputs, so no recipe loop can close.
        distilling(output, "slime_ball", Ingredient.of(Items.WHEAT), 2,
                Ingredient.of(ModItems.SAWDUST.get()), 2, water500,
                MoltaFluidStack.EMPTY, new ItemStack(Items.SLIME_BALL, 2), 120);
        distilling(output, "gunpowder", Ingredient.of(ModItems.COAL_DUST.get()), 2,
                Ingredient.of(Items.SAND), 1, catalyst250,
                MoltaFluidStack.EMPTY, new ItemStack(Items.GUNPOWDER, 3), 120);
        distilling(output, "blaze_powder", Ingredient.of(ModItems.GOLD_DUST.get()), 1,
                Ingredient.of(ModItems.COAL_DUST.get()), 1, catalyst250,
                MoltaFluidStack.EMPTY, new ItemStack(Items.BLAZE_POWDER, 2), 120);
        distilling(output, "bone_meal", Ingredient.of(Items.BONE), 1,
                Ingredient.of(ModItems.SAWDUST.get()), 1, water500,
                MoltaFluidStack.EMPTY, new ItemStack(Items.BONE_MEAL, 4), 120);
        // Vanilla item synthesis helpers.
        distilling(output, "leather", Ingredient.of(Items.ROTTEN_FLESH), 2,
                Ingredient.of(ModItems.SAWDUST.get()), 2, water500,
                MoltaFluidStack.EMPTY, new ItemStack(Items.LEATHER), 120);
        distilling(output, "prismarine_shard", Ingredient.of(Items.LAPIS_LAZULI), 1,
                Ingredient.of(Items.SAND), 2, water500,
                MoltaFluidStack.EMPTY, new ItemStack(Items.PRISMARINE_SHARD, 2), 120);
        distilling(output, "quartz", Ingredient.of(Items.SAND), 2,
                Ingredient.of(ModItems.COAL_DUST.get()), 1, catalyst250,
                MoltaFluidStack.EMPTY, new ItemStack(Items.QUARTZ, 2), 120);
        // Lava is never amplified: magma melts down to 250 mB, and obsidian
        // returns exactly the 1000 mB it costs to make.
        distilling(output, "magma_block", Ingredient.of(Items.COBBLESTONE), 1,
                Ingredient.of(ModItems.COAL_DUST.get()), 1, lava1000,
                MoltaFluidStack.EMPTY, new ItemStack(Items.MAGMA_BLOCK), 120);
        distilling(output, "obsidian", Ingredient.of(Items.COBBLESTONE), 1,
                Ingredient.EMPTY, 0, lava1000,
                MoltaFluidStack.EMPTY, new ItemStack(Items.OBSIDIAN), 120);
        distilling(output, "ender_pearl", Ingredient.of(Items.LAPIS_LAZULI), 2,
                Ingredient.of(Items.QUARTZ), 2, new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 500),
                MoltaFluidStack.EMPTY, new ItemStack(Items.ENDER_PEARL), 120);
    }

    private static void digesting(RecipeOutput output, String name,
            Ingredient input, int inputCount,
            Optional<Ingredient> secondaryInput, int secondaryInputCount,
            Optional<TagKey<Fluid>> inputFluidTag, int inputFluidMb,
            float minBar, float maxBar,
            ItemStack outputItem, ItemStack secondaryOutput, float secondaryChance,
            MoltaFluidStack outputFluid, ICondition... conditions) {
        DigestingRecipe recipe = new DigestingRecipe(
                input, inputCount,
                secondaryInput, secondaryInputCount,
                inputFluidTag, inputFluidMb,
                minBar, maxBar, 400,
                outputItem, Optional.empty(), Math.max(1, outputItem.getCount()),
                secondaryOutput, Optional.empty(), Math.max(1, secondaryOutput.getCount()), secondaryChance,
                outputFluid, List.of(), 100);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "digesting/" + name);
        if (conditions.length > 0) {
            ((IRecipeOutputExtension) output).accept(id, recipe, null, conditions);
        } else {
            output.accept(id, recipe, null);
        }
    }

    private static void buildDigestingRecipes(RecipeOutput output) {
        digesting(output, "plant_oil_from_seeds",
                Ingredient.of(itemTag("seeds")), 4,
                Optional.empty(), 0,
                Optional.empty(), 0,
                3.0F, 6.0F,
                ItemStack.EMPTY, new ItemStack(ModItems.SAWDUST.get()), 0.5F,
                new MoltaFluidStack(ModFluids.PLANT_OIL.get(), 250));
        digesting(output, "paper_from_sawdust",
                Ingredient.of(ModItems.SAWDUST.get()), 4,
                Optional.empty(), 0,
                Optional.of(FluidTags.WATER), 250,
                3.0F, 0.0F,
                new ItemStack(Items.PAPER, 4), ItemStack.EMPTY, 0.0F,
                MoltaFluidStack.EMPTY);
        digesting(output, "leather_from_rotten_flesh",
                Ingredient.of(Items.ROTTEN_FLESH), 2,
                Optional.empty(), 0,
                Optional.of(cFluidTag("plantoil")), 100,
                5.0F, 6.0F,
                new ItemStack(Items.LEATHER, 2), ItemStack.EMPTY, 0.0F,
                MoltaFluidStack.EMPTY);
        digesting(output, "slime_ball_from_bone",
                Ingredient.of(Items.BONE), 2,
                Optional.empty(), 0,
                Optional.of(FluidTags.WATER), 250,
                5.0F, 0.0F,
                new ItemStack(Items.SLIME_BALL, 2), ItemStack.EMPTY, 0.0F,
                MoltaFluidStack.EMPTY);
        digesting(output, "gunpowder_from_sulfur",
                Ingredient.of(itemTag("dusts/sulfur")), 1,
                Optional.of(Ingredient.of(ModItems.COAL_DUST.get())), 2,
                Optional.of(FluidTags.WATER), 100,
                6.5F, 0.0F,
                new ItemStack(Items.GUNPOWDER, 4), ItemStack.EMPTY, 0.0F,
                MoltaFluidStack.EMPTY,
                allTagsNonEmpty("dusts/sulfur"));
    }

    private static void quenching(RecipeOutput output, String name, Ingredient input, MoltaFluidStack quenchFluid,
            ItemStack result, int ticks) {
        QuenchingRecipe recipe = new QuenchingRecipe(input, 1, quenchFluid, result, ticks);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "quenching/" + name), recipe, null);
    }

    private static void quenching(RecipeOutput output, String name, Ingredient input, int inputCount,
            MoltaFluidStack quenchFluid, ItemStack result, int ticks, float minBar, float maxBar) {
        QuenchingRecipe recipe = new QuenchingRecipe(input, inputCount, quenchFluid, result, ticks,
                Optional.empty(), minBar, maxBar);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "quenching/" + name), recipe, null);
    }

    private static void buildQuenchingRecipes(RecipeOutput output) {
        // Quenching bath direct plate forging from rare-metal ingots.
        quenching(output, "tantalum_plate",
                Ingredient.of(ModItems.TANTALUM_INGOT.get()),
                new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 100),
                new ItemStack(ModItems.TANTALUM_PLATE.get(), 1), 120);
        quenching(output, "palladium_plate",
                Ingredient.of(ModItems.PALLADIUM_INGOT.get()),
                new MoltaFluidStack(net.minecraft.world.level.material.Fluids.WATER, 250),
                new ItemStack(ModItems.PALLADIUM_PLATE.get(), 1), 90);
        // Era 3 high-value coolant quenching (5.0 BAR minimum).
        quenching(output, "crying_obsidian",
                Ingredient.of(Items.OBSIDIAN), 1,
                new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(), 250),
                new ItemStack(Items.CRYING_OBSIDIAN, 1), 120, 5.0F, 0.0F);
        quenching(output, "packed_ice",
                Ingredient.of(Items.ICE), 2,
                new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(), 250),
                new ItemStack(Items.PACKED_ICE, 1), 80, 5.0F, 0.0F);
        quenching(output, "blue_ice",
                Ingredient.of(Items.PACKED_ICE), 2,
                new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(), 500),
                new ItemStack(Items.BLUE_ICE, 1), 100, 5.0F, 0.0F);
    }

    private static void coreForging(RecipeOutput output, String name, List<Ingredient> ingredients,
            int minTempK, int steamPerTick, int durationTicks, ItemStack result) {
        CoreForgingRecipe recipe = new CoreForgingRecipe(
                ingredients, minTempK, steamPerTick, durationTicks, result);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "core_forging/" + name), recipe, null);
    }

    private static void buildCoreForgingRecipes(RecipeOutput output) {
        // Moltanium: overworld-only fusion of tantalum, palladium and cinder gold at 1,600 K.
        coreForging(output, "moltanium_ingot",
                List.of(Ingredient.of(ModItems.TANTALUM_INGOT.get()),
                        Ingredient.of(ModItems.PALLADIUM_INGOT.get()),
                        Ingredient.of(ModItems.CINDER_GOLD_INGOT.get())),
                1600, 40, 200, new ItemStack(ModItems.MOLTANIUM_INGOT.get()));

        // Beta 0.9 killer rewards: every recipe states min_temp_k, steam_per_tick and duration_ticks.
        coreForging(output, "overpressure_goggles_helmet",
                List.of(Ingredient.of(ModItems.DWARVEN_GOGGLES_HELMET.get()),
                        Ingredient.of(ModItems.MOLTANIUM_INGOT.get()),
                        Ingredient.of(ModItems.TANTALUM_PLATE.get())),
                1600, 40, 200, new ItemStack(ModItems.OVERPRESSURE_GOGGLES_HELMET.get()));
        coreForging(output, "overpressure_chestplate",
                List.of(Ingredient.of(ModItems.STEAM_BACKTANK.get()),
                        Ingredient.of(ModItems.MOLTANIUM_INGOT.get()),
                        Ingredient.of(ModItems.TANTALUM_PLATE.get())),
                1600, 40, 200, new ItemStack(ModItems.OVERPRESSURE_CHESTPLATE.get()));
        coreForging(output, "overpressure_leggings",
                List.of(Ingredient.of(ModItems.DWARVEN_GREAVES.get()),
                        Ingredient.of(ModItems.MOLTANIUM_INGOT.get()),
                        Ingredient.of(ModItems.TANTALUM_PLATE.get())),
                1600, 40, 200, new ItemStack(ModItems.OVERPRESSURE_LEGGINGS.get()));
        coreForging(output, "overpressure_boots",
                List.of(Ingredient.of(ModItems.DWARVEN_BOOTS.get()),
                        Ingredient.of(ModItems.MOLTANIUM_INGOT.get()),
                        Ingredient.of(ModItems.TANTALUM_PLATE.get())),
                1600, 40, 200, new ItemStack(ModItems.OVERPRESSURE_BOOTS.get()));
        coreForging(output, "core_automaton_upgrade",
                List.of(Ingredient.of(ModItems.STEAM_AUTOMATON_CORE.get()),
                        Ingredient.of(ModItems.MOLTANIUM_INGOT.get()),
                        Ingredient.of(ModItems.PALLADIUM_GEAR.get())),
                1600, 60, 260, new ItemStack(ModItems.CORE_AUTOMATON_UPGRADE.get()));

        // Vanilla resource synthesis at core temperature. The core consumes
        // one item per ingredient slot, so "4 coal blocks" is three slots of
        // coal blocks (27 coal) for one diamond.
        coreForging(output, "industrial_diamond",
                List.of(Ingredient.of(Items.COAL_BLOCK),
                        Ingredient.of(Items.COAL_BLOCK),
                        Ingredient.of(Items.COAL_BLOCK)),
                1600, 40, 200, new ItemStack(Items.DIAMOND));
        coreForging(output, "netherite_scrap",
                List.of(Ingredient.of(Items.ANCIENT_DEBRIS),
                        Ingredient.of(ModItems.CAST_IRON_INGOT.get())),
                1600, 40, 200, new ItemStack(Items.NETHERITE_SCRAP, 2));
        coreForging(output, "obsidian",
                List.of(Ingredient.of(Items.DEEPSLATE),
                        Ingredient.of(Items.MAGMA_BLOCK)),
                1600, 40, 160, new ItemStack(Items.OBSIDIAN));
        coreForging(output, "crying_obsidian",
                List.of(Ingredient.of(Items.OBSIDIAN),
                        Ingredient.of(Items.GHAST_TEAR)),
                1600, 40, 160, new ItemStack(Items.CRYING_OBSIDIAN));
        coreForging(output, "end_stone",
                List.of(Ingredient.of(Items.SANDSTONE),
                        Ingredient.of(Items.QUARTZ)),
                1600, 40, 160, new ItemStack(Items.END_STONE, 2));
        coreForging(output, "magma_block",
                List.of(Ingredient.of(Items.NETHERRACK),
                        Ingredient.of(Items.BLAZE_POWDER)),
                1600, 40, 160, new ItemStack(Items.MAGMA_BLOCK));
    }

    private static void moltaStorageBlock(RecipeOutput output, ItemLike unpacked, ItemLike packed) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, packed)
                .define('#', unpacked)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .unlockedBy(getHasName(unpacked), has(unpacked))
                .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID, getSimpleRecipeName(packed)));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, unpacked, 9)
                .requires(packed)
                .unlockedBy(getHasName(packed), has(packed))
                .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                        getSimpleRecipeName(unpacked) + "_from_" + getSimpleRecipeName(packed)));
    }

    private static void moltaSmelting(RecipeOutput output, List<ItemLike> ingredients, RecipeCategory category,
            ItemLike result, float exp, int time, String group) {
        for (ItemLike input : ingredients) {
            net.minecraft.data.recipes.SimpleCookingRecipeBuilder.smelting(
                            Ingredient.of(input), category, result, exp, time)
                    .group(group)
                    .unlockedBy(getHasName(input), has(input))
                    .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                            getSimpleRecipeName(result) + "_from_smelting_" + getSimpleRecipeName(input)));
        }
    }

    private static void moltaBlasting(RecipeOutput output, List<ItemLike> ingredients, RecipeCategory category,
            ItemLike result, float exp, int time, String group) {
        for (ItemLike input : ingredients) {
            net.minecraft.data.recipes.SimpleCookingRecipeBuilder.blasting(
                            Ingredient.of(input), category, result, exp, time)
                    .group(group)
                    .unlockedBy(getHasName(input), has(input))
                    .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                            getSimpleRecipeName(result) + "_from_blasting_" + getSimpleRecipeName(input)));
        }
    }

    private static void moltaStonecutting(RecipeOutput output, RecipeCategory category,
            ItemLike result, ItemLike input, int count) {
        net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(
                        Ingredient.of(input), category, result, count)
                .unlockedBy(getHasName(input), has(input))
                .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                        getSimpleRecipeName(result) + "_from_" + getSimpleRecipeName(input) + "_stonecutting"));
    }

    private static void nuggetRecipes(RecipeOutput output, ItemLike nugget, ItemLike ingot) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ingot)
                .requires(nugget, 9)
                .unlockedBy(getHasName(nugget), has(nugget))
                .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                        getSimpleRecipeName(ingot) + "_from_nuggets"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, nugget, 9)
                .requires(ingot)
                .unlockedBy(getHasName(ingot), has(ingot))
                .save(output, ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                        getSimpleRecipeName(nugget) + "_from_ingot"));
    }

    private static void hammerPlate(RecipeOutput output, ItemLike ingot, ItemLike plate) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, plate)
                .requires(ingot, 2)
                .requires(ModItems.SMITHING_HAMMER.get())
                .unlockedBy(getHasName(ModItems.SMITHING_HAMMER.get()), has(ModItems.SMITHING_HAMMER.get()))
                .save(output);
    }

    private static void gear(RecipeOutput output, ItemLike plate, ItemLike ingot, ItemLike gearItem) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, gearItem)
                .define('P', plate)
                .define('i', ingot)
                .pattern("P P")
                .pattern(" i ")
                .pattern("P P")
                .unlockedBy(getHasName(plate), has(plate))
                .save(output);
    }

    private static TagKey<Fluid> fluidTag(String path) {
        return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath(Molta.MODID, path));
    }

    private static TagKey<Fluid> cFluidTag(String path) {
        return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    private static void buildMeltingRecipes(RecipeOutput output) {
        // Core metals: ingot/plate/dust 144, nugget 16, gear 576 (except gold), block 1296, raw 192.
        melting(output, "iron_ingot", Ingredient.of(Items.IRON_INGOT), "iron", 144);
        melting(output, "iron_plate", Ingredient.of(ModItems.IRON_PLATE.get()), "iron", 144);
        melting(output, "iron_dust", Ingredient.of(ModItems.IRON_DUST.get()), "iron", 144);
        melting(output, "iron_nugget", Ingredient.of(Items.IRON_NUGGET), "iron", 16);
        melting(output, "iron_gear", Ingredient.of(ModItems.IRON_GEAR.get()), "iron", 576);
        melting(output, "iron_block", Ingredient.of(Items.IRON_BLOCK), "iron", 1296);
        melting(output, "raw_iron", Ingredient.of(Items.RAW_IRON), "iron", 144);

        melting(output, "copper_ingot", Ingredient.of(Items.COPPER_INGOT), "copper", 144);
        melting(output, "copper_plate", Ingredient.of(ModItems.COPPER_PLATE.get()), "copper", 144);
        melting(output, "copper_dust", Ingredient.of(ModItems.COPPER_DUST.get()), "copper", 144);
        melting(output, "copper_nugget", Ingredient.of(ModItems.COPPER_NUGGET.get()), "copper", 16);
        melting(output, "copper_gear", Ingredient.of(ModItems.COPPER_GEAR.get()), "copper", 576);
        melting(output, "copper_block", Ingredient.of(Items.COPPER_BLOCK), "copper", 1296);
        melting(output, "raw_copper", Ingredient.of(Items.RAW_COPPER), "copper", 144);

        melting(output, "gold_ingot", Ingredient.of(Items.GOLD_INGOT), "gold", 144);
        melting(output, "gold_plate", Ingredient.of(ModItems.GOLD_PLATE.get()), "gold", 144);
        melting(output, "gold_dust", Ingredient.of(ModItems.GOLD_DUST.get()), "gold", 144);
        melting(output, "gold_nugget", Ingredient.of(Items.GOLD_NUGGET), "gold", 16);
        melting(output, "gold_block", Ingredient.of(Items.GOLD_BLOCK), "gold", 1296);
        melting(output, "raw_gold", Ingredient.of(Items.RAW_GOLD), "gold", 144);

        melting(output, "tin_ingot", Ingredient.of(ModItems.TIN_INGOT.get()), "tin", 144);
        melting(output, "tin_plate", Ingredient.of(ModItems.TIN_PLATE.get()), "tin", 144);
        melting(output, "tin_dust", Ingredient.of(ModItems.TIN_DUST.get()), "tin", 144);
        melting(output, "tin_nugget", Ingredient.of(ModItems.TIN_NUGGET.get()), "tin", 16);
        melting(output, "tin_gear", Ingredient.of(ModItems.TIN_GEAR.get()), "tin", 576);
        melting(output, "tin_block", Ingredient.of(ModBlocks.TIN_BLOCK.get()), "tin", 1296);
        melting(output, "raw_tin", Ingredient.of(ModItems.RAW_TIN.get()), "tin", 144);

        melting(output, "lead_ingot", Ingredient.of(ModItems.LEAD_INGOT.get()), "lead", 144);
        melting(output, "lead_plate", Ingredient.of(ModItems.LEAD_PLATE.get()), "lead", 144);
        melting(output, "lead_dust", Ingredient.of(ModItems.LEAD_DUST.get()), "lead", 144);
        melting(output, "lead_nugget", Ingredient.of(ModItems.LEAD_NUGGET.get()), "lead", 16);
        melting(output, "lead_gear", Ingredient.of(ModItems.LEAD_GEAR.get()), "lead", 576);
        melting(output, "lead_block", Ingredient.of(ModBlocks.LEAD_BLOCK.get()), "lead", 1296);
        melting(output, "raw_lead", Ingredient.of(ModItems.RAW_LEAD.get()), "lead", 144);

        melting(output, "cast_iron_ingot", Ingredient.of(ModItems.CAST_IRON_INGOT.get()), "cast_iron", 144);
        melting(output, "cast_iron_plate", Ingredient.of(ModItems.CAST_IRON_PLATE.get()), "cast_iron", 144);
        melting(output, "cast_iron_dust", Ingredient.of(ModItems.CAST_IRON_DUST.get()), "cast_iron", 144);
        melting(output, "cast_iron_nugget", Ingredient.of(ModItems.CAST_IRON_NUGGET.get()), "cast_iron", 16);
        melting(output, "cast_iron_gear", Ingredient.of(ModItems.CAST_IRON_GEAR.get()), "cast_iron", 576);
        melting(output, "cast_iron_block", Ingredient.of(ModBlocks.CAST_IRON_BLOCK.get()), "cast_iron", 1296);

        melting(output, "bronze_ingot", Ingredient.of(ModItems.BRONZE_INGOT.get()), "bronze", 144);
        melting(output, "bronze_plate", Ingredient.of(ModItems.BRONZE_PLATE.get()), "bronze", 144);
        melting(output, "bronze_dust", Ingredient.of(ModItems.BRONZE_DUST.get()), "bronze", 144);
        melting(output, "bronze_nugget", Ingredient.of(ModItems.BRONZE_NUGGET.get()), "bronze", 16);
        melting(output, "bronze_gear", Ingredient.of(ModItems.BRONZE_GEAR.get()), "bronze", 576);
        melting(output, "bronze_block", Ingredient.of(ModBlocks.BRONZE_BLOCK.get()), "bronze", 1296);

        melting(output, "cinder_gold_ingot", Ingredient.of(ModItems.CINDER_GOLD_INGOT.get()), "cinder_gold", 144);
        melting(output, "cinder_gold_plate", Ingredient.of(ModItems.CINDER_GOLD_PLATE.get()), "cinder_gold", 144);
        melting(output, "cinder_gold_dust", Ingredient.of(ModItems.CINDER_GOLD_DUST.get()), "cinder_gold", 144);
        melting(output, "cinder_gold_nugget", Ingredient.of(ModItems.CINDER_GOLD_NUGGET.get()), "cinder_gold", 16);
        melting(output, "cinder_gold_gear", Ingredient.of(ModItems.CINDER_GOLD_GEAR.get()), "cinder_gold", 576);
        melting(output, "cinder_gold_block", Ingredient.of(ModBlocks.CINDER_GOLD_BLOCK.get()), "cinder_gold", 1296);

        melting(output, "tantalum_ingot", Ingredient.of(ModItems.TANTALUM_INGOT.get()), "tantalum", 144);
        melting(output, "tantalum_plate", Ingredient.of(ModItems.TANTALUM_PLATE.get()), "tantalum", 144);
        melting(output, "tantalum_dust", Ingredient.of(ModItems.TANTALUM_DUST.get()), "tantalum", 144);
        melting(output, "tantalum_nugget", Ingredient.of(ModItems.TANTALUM_NUGGET.get()), "tantalum", 16);
        melting(output, "tantalum_gear", Ingredient.of(ModItems.TANTALUM_GEAR.get()), "tantalum", 576);
        melting(output, "tantalum_block", Ingredient.of(ModBlocks.TANTALUM_BLOCK.get()), "tantalum", 1296);

        melting(output, "palladium_ingot", Ingredient.of(ModItems.PALLADIUM_INGOT.get()), "palladium", 144);
        melting(output, "palladium_plate", Ingredient.of(ModItems.PALLADIUM_PLATE.get()), "palladium", 144);
        melting(output, "palladium_dust", Ingredient.of(ModItems.PALLADIUM_DUST.get()), "palladium", 144);
        melting(output, "palladium_nugget", Ingredient.of(ModItems.PALLADIUM_NUGGET.get()), "palladium", 16);
        melting(output, "palladium_gear", Ingredient.of(ModItems.PALLADIUM_GEAR.get()), "palladium", 576);
        melting(output, "palladium_block", Ingredient.of(ModBlocks.PALLADIUM_BLOCK.get()), "palladium", 1296);

        melting(output, "moltanium_ingot", Ingredient.of(ModItems.MOLTANIUM_INGOT.get()), "moltanium", 144);
        melting(output, "moltanium_plate", Ingredient.of(ModItems.MOLTANIUM_PLATE.get()), "moltanium", 144);
        melting(output, "moltanium_dust", Ingredient.of(ModItems.MOLTANIUM_DUST.get()), "moltanium", 144);
        melting(output, "moltanium_nugget", Ingredient.of(ModItems.MOLTANIUM_NUGGET.get()), "moltanium", 16);
        melting(output, "moltanium_gear", Ingredient.of(ModItems.MOLTANIUM_GEAR.get()), "moltanium", 576);
        melting(output, "moltanium_block", Ingredient.of(ModBlocks.MOLTANIUM_BLOCK.get()), "moltanium", 1296);

        // Vanilla fluid recovery (stone->250 mB lava for automation; magma capped at 250 mB, obsidian 1:1).
        meltingFluid(output, "cobblestone", Ingredient.of(Items.COBBLESTONE),
                net.minecraft.world.level.material.Fluids.LAVA, 250);
        meltingFluid(output, "cobbled_deepslate", Ingredient.of(Items.COBBLED_DEEPSLATE),
                net.minecraft.world.level.material.Fluids.LAVA, 250);
        meltingFluid(output, "basalt", Ingredient.of(Items.BASALT),
                net.minecraft.world.level.material.Fluids.LAVA, 250);
        meltingFluid(output, "magma_block", Ingredient.of(Items.MAGMA_BLOCK),
                net.minecraft.world.level.material.Fluids.LAVA, 250);
        meltingFluid(output, "obsidian", Ingredient.of(Items.OBSIDIAN),
                net.minecraft.world.level.material.Fluids.LAVA, 1000);
        meltingFluid(output, "ice", Ingredient.of(Items.ICE),
                net.minecraft.world.level.material.Fluids.WATER, 1000);
        meltingFluid(output, "snow_block", Ingredient.of(Items.SNOW_BLOCK),
                net.minecraft.world.level.material.Fluids.WATER, 500);

        // Gear & tool recycling (strictly below crafting metal cost, zero dupe loops).
        melting(output, "recycle_iron_sword", Ingredient.of(Items.IRON_SWORD), "iron", 144);
        melting(output, "recycle_iron_shovel", Ingredient.of(Items.IRON_SHOVEL), "iron", 96);
        melting(output, "recycle_iron_pickaxe", Ingredient.of(Items.IRON_PICKAXE), "iron", 288);
        melting(output, "recycle_iron_axe", Ingredient.of(Items.IRON_AXE), "iron", 288);
        melting(output, "recycle_iron_hoe", Ingredient.of(Items.IRON_HOE), "iron", 144);
        melting(output, "recycle_iron_helmet", Ingredient.of(Items.IRON_HELMET), "iron", 288);
        melting(output, "recycle_iron_chestplate", Ingredient.of(Items.IRON_CHESTPLATE), "iron", 576);
        melting(output, "recycle_iron_leggings", Ingredient.of(Items.IRON_LEGGINGS), "iron", 432);
        melting(output, "recycle_iron_boots", Ingredient.of(Items.IRON_BOOTS), "iron", 288);
        melting(output, "recycle_iron_horse_armor", Ingredient.of(Items.IRON_HORSE_ARMOR), "iron", 432);
        melting(output, "recycle_chainmail_helmet", Ingredient.of(Items.CHAINMAIL_HELMET), "iron", 144);
        melting(output, "recycle_chainmail_chestplate", Ingredient.of(Items.CHAINMAIL_CHESTPLATE), "iron", 432);
        melting(output, "recycle_chainmail_leggings", Ingredient.of(Items.CHAINMAIL_LEGGINGS), "iron", 288);
        melting(output, "recycle_chainmail_boots", Ingredient.of(Items.CHAINMAIL_BOOTS), "iron", 144);
        melting(output, "recycle_golden_sword", Ingredient.of(Items.GOLDEN_SWORD), "gold", 144);
        melting(output, "recycle_golden_shovel", Ingredient.of(Items.GOLDEN_SHOVEL), "gold", 96);
        melting(output, "recycle_golden_pickaxe", Ingredient.of(Items.GOLDEN_PICKAXE), "gold", 288);
        melting(output, "recycle_golden_axe", Ingredient.of(Items.GOLDEN_AXE), "gold", 288);
        melting(output, "recycle_golden_hoe", Ingredient.of(Items.GOLDEN_HOE), "gold", 144);
        melting(output, "recycle_golden_helmet", Ingredient.of(Items.GOLDEN_HELMET), "gold", 288);
        melting(output, "recycle_golden_chestplate", Ingredient.of(Items.GOLDEN_CHESTPLATE), "gold", 576);
        melting(output, "recycle_golden_leggings", Ingredient.of(Items.GOLDEN_LEGGINGS), "gold", 432);
        melting(output, "recycle_golden_boots", Ingredient.of(Items.GOLDEN_BOOTS), "gold", 288);
        melting(output, "recycle_golden_horse_armor", Ingredient.of(Items.GOLDEN_HORSE_ARMOR), "gold", 432);

        // Compat metals: five safe forms via common tags (gears omitted so 1-ingot press gears from IE cannot dupe 4x).
        for (String metal : List.of("zinc", "silver", "nickel", "aluminum", "osmium")) {
            meltingCompat(output, metal + "_ingot", Ingredient.of(itemTag("ingots/" + metal)), metal, 144,
                    "ingots/" + metal);
            meltingCompat(output, metal + "_plate", Ingredient.of(itemTag("plates/" + metal)), metal, 144,
                    "plates/" + metal);
            meltingCompat(output, metal + "_dust", Ingredient.of(itemTag("dusts/" + metal)), metal, 144,
                    "dusts/" + metal);
            meltingCompat(output, metal + "_nugget", Ingredient.of(itemTag("nuggets/" + metal)), metal, 16,
                    "nuggets/" + metal);
            meltingCompat(output, metal + "_block", Ingredient.of(itemTag("storage_blocks/" + metal)), metal, 1296,
                    "storage_blocks/" + metal);
        }

        // Alloy metals: five safe forms (gears omitted to avoid 1-ingot gear press dupes).
        for (String metal : List.of("brass", "electrum", "invar", "constantan", "steel")) {
            meltingCompat(output, metal + "_ingot", Ingredient.of(itemTag("ingots/" + metal)), metal, 144,
                    "ingots/" + metal);
            meltingCompat(output, metal + "_plate", Ingredient.of(itemTag("plates/" + metal)), metal, 144,
                    "plates/" + metal);
            meltingCompat(output, metal + "_dust", Ingredient.of(itemTag("dusts/" + metal)), metal, 144,
                    "dusts/" + metal);
            meltingCompat(output, metal + "_nugget", Ingredient.of(itemTag("nuggets/" + metal)), metal, 16,
                    "nuggets/" + metal);
            meltingCompat(output, metal + "_block", Ingredient.of(itemTag("storage_blocks/" + metal)), metal, 1296,
                    "storage_blocks/" + metal);
        }
    }

    private static void melting(RecipeOutput output, String name, Ingredient input, String metal, int amount) {
        var recipe = new MeltingRecipe(input, new MoltaFluidStack(ModFluids.sourceFor(metal).get(), amount), 80);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "melting/" + name), recipe, null);
    }

    private static void meltingFluid(RecipeOutput output, String name, Ingredient input, Fluid fluid, int amount) {
        var recipe = new MeltingRecipe(input, new MoltaFluidStack(fluid, amount), 80);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "melting/" + name), recipe, null);
    }

    private static void meltingCompat(RecipeOutput output, String name, Ingredient input, String metal,
            int amount, String guardPath) {
        var recipe = new MeltingRecipe(input, new MoltaFluidStack(ModFluids.sourceFor(metal).get(), amount), 80);
        var guard = new NotCondition(new TagEmptyCondition(
                ResourceLocation.fromNamespaceAndPath("c", guardPath)));
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "melting/" + name), recipe, null, guard);
    }

    private static void buildAlloyingRecipes(RecipeOutput output) {
        alloying(output, "bronze", fluidTag("molten_copper"), 108, fluidTag("molten_tin"), 36,
                ModFluids.sourceFor("bronze").get(), 144);
        alloying(output, "cinder_gold", fluidTag("molten_copper"), 72, fluidTag("molten_gold"), 72,
                ModFluids.sourceFor("cinder_gold").get(), 144);
        // W4-1b alloys: inputs come from external molten-metal tags, so the
        // recipe only loads while the matching ingot tag is non-empty.
        alloyingCompat(output, "brass", fluidTag("molten_copper"), 72, fluidTag("molten_zinc"), 72,
                ModFluids.sourceFor("brass").get(), 144, "ingots/brass");
        alloyingCompat(output, "electrum", fluidTag("molten_gold"), 72, fluidTag("molten_silver"), 72,
                ModFluids.sourceFor("electrum").get(), 144, "ingots/electrum");
        alloyingCompat(output, "invar", fluidTag("molten_iron"), 96, fluidTag("molten_nickel"), 48,
                ModFluids.sourceFor("invar").get(), 144, "ingots/invar");
        alloyingCompat(output, "constantan", fluidTag("molten_copper"), 72, fluidTag("molten_nickel"), 72,
                ModFluids.sourceFor("constantan").get(), 144, "ingots/constantan");
        alloyingCompat(output, "steel", fluidTag("molten_iron"), 144, fluidTag("molten_cast_iron"), 144,
                ModFluids.sourceFor("steel").get(), 288, "ingots/steel");
    }

    private static void alloying(RecipeOutput output, String name, TagKey<Fluid> inputA, int amountA,
            TagKey<Fluid> inputB, int amountB, Fluid result, int resultAmount) {
        var recipe = new AlloyingRecipe(inputA, amountA, inputB, amountB,
                new MoltaFluidStack(result, resultAmount), 60);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloying/" + name), recipe, null);
    }

    private static void alloyingCompat(RecipeOutput output, String name, TagKey<Fluid> inputA, int amountA,
            TagKey<Fluid> inputB, int amountB, Fluid result, int resultAmount, String guardPath) {
        var recipe = new AlloyingRecipe(inputA, amountA, inputB, amountB,
                new MoltaFluidStack(result, resultAmount), 60);
        var guard = new NotCondition(new TagEmptyCondition(
                ResourceLocation.fromNamespaceAndPath("c", guardPath)));
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloying/" + name), recipe, null, guard);
    }

    private static void buildCastingRecipes(RecipeOutput output) {
        // Core metals: ingot/plate 144, nugget 16, gear 576 (except gold).
        casting(output, "iron_ingot", "iron", 144, ModItems.INGOT_CAST.get(), Items.IRON_INGOT);
        casting(output, "iron_plate", "iron", 144, ModItems.PLATE_CAST.get(), ModItems.IRON_PLATE.get());
        casting(output, "iron_nugget", "iron", 16, ModItems.NUGGET_CAST.get(), Items.IRON_NUGGET);
        casting(output, "iron_gear", "iron", 576, ModItems.GEAR_CAST.get(), ModItems.IRON_GEAR.get());

        casting(output, "copper_ingot", "copper", 144, ModItems.INGOT_CAST.get(), Items.COPPER_INGOT);
        casting(output, "copper_plate", "copper", 144, ModItems.PLATE_CAST.get(), ModItems.COPPER_PLATE.get());
        casting(output, "copper_nugget", "copper", 16, ModItems.NUGGET_CAST.get(), ModItems.COPPER_NUGGET.get());
        casting(output, "copper_gear", "copper", 576, ModItems.GEAR_CAST.get(), ModItems.COPPER_GEAR.get());

        casting(output, "gold_ingot", "gold", 144, ModItems.INGOT_CAST.get(), Items.GOLD_INGOT);
        casting(output, "gold_plate", "gold", 144, ModItems.PLATE_CAST.get(), ModItems.GOLD_PLATE.get());
        casting(output, "gold_nugget", "gold", 16, ModItems.NUGGET_CAST.get(), Items.GOLD_NUGGET);

        casting(output, "tin_ingot", "tin", 144, ModItems.INGOT_CAST.get(), ModItems.TIN_INGOT.get());
        casting(output, "tin_plate", "tin", 144, ModItems.PLATE_CAST.get(), ModItems.TIN_PLATE.get());
        casting(output, "tin_nugget", "tin", 16, ModItems.NUGGET_CAST.get(), ModItems.TIN_NUGGET.get());
        casting(output, "tin_gear", "tin", 576, ModItems.GEAR_CAST.get(), ModItems.TIN_GEAR.get());

        casting(output, "lead_ingot", "lead", 144, ModItems.INGOT_CAST.get(), ModItems.LEAD_INGOT.get());
        casting(output, "lead_plate", "lead", 144, ModItems.PLATE_CAST.get(), ModItems.LEAD_PLATE.get());
        casting(output, "lead_nugget", "lead", 16, ModItems.NUGGET_CAST.get(), ModItems.LEAD_NUGGET.get());
        casting(output, "lead_gear", "lead", 576, ModItems.GEAR_CAST.get(), ModItems.LEAD_GEAR.get());

        casting(output, "cast_iron_ingot", "cast_iron", 144, ModItems.INGOT_CAST.get(), ModItems.CAST_IRON_INGOT.get());
        casting(output, "cast_iron_plate", "cast_iron", 144, ModItems.PLATE_CAST.get(), ModItems.CAST_IRON_PLATE.get());
        casting(output, "cast_iron_nugget", "cast_iron", 16, ModItems.NUGGET_CAST.get(), ModItems.CAST_IRON_NUGGET.get());
        casting(output, "cast_iron_gear", "cast_iron", 576, ModItems.GEAR_CAST.get(), ModItems.CAST_IRON_GEAR.get());

        casting(output, "bronze_ingot", "bronze", 144, ModItems.INGOT_CAST.get(), ModItems.BRONZE_INGOT.get());
        casting(output, "bronze_plate", "bronze", 144, ModItems.PLATE_CAST.get(), ModItems.BRONZE_PLATE.get());
        casting(output, "bronze_nugget", "bronze", 16, ModItems.NUGGET_CAST.get(), ModItems.BRONZE_NUGGET.get());
        casting(output, "bronze_gear", "bronze", 576, ModItems.GEAR_CAST.get(), ModItems.BRONZE_GEAR.get());

        casting(output, "cinder_gold_ingot", "cinder_gold", 144, ModItems.INGOT_CAST.get(), ModItems.CINDER_GOLD_INGOT.get());
        casting(output, "cinder_gold_plate", "cinder_gold", 144, ModItems.PLATE_CAST.get(), ModItems.CINDER_GOLD_PLATE.get());
        casting(output, "cinder_gold_nugget", "cinder_gold", 16, ModItems.NUGGET_CAST.get(), ModItems.CINDER_GOLD_NUGGET.get());
        casting(output, "cinder_gold_gear", "cinder_gold", 576, ModItems.GEAR_CAST.get(), ModItems.CINDER_GOLD_GEAR.get());

        casting(output, "tantalum_ingot", "tantalum", 144, ModItems.INGOT_CAST.get(), ModItems.TANTALUM_INGOT.get());
        casting(output, "tantalum_plate", "tantalum", 144, ModItems.PLATE_CAST.get(), ModItems.TANTALUM_PLATE.get());
        casting(output, "tantalum_nugget", "tantalum", 16, ModItems.NUGGET_CAST.get(), ModItems.TANTALUM_NUGGET.get());
        casting(output, "tantalum_gear", "tantalum", 576, ModItems.GEAR_CAST.get(), ModItems.TANTALUM_GEAR.get());

        casting(output, "palladium_ingot", "palladium", 144, ModItems.INGOT_CAST.get(), ModItems.PALLADIUM_INGOT.get());
        casting(output, "palladium_plate", "palladium", 144, ModItems.PLATE_CAST.get(), ModItems.PALLADIUM_PLATE.get());
        casting(output, "palladium_nugget", "palladium", 16, ModItems.NUGGET_CAST.get(), ModItems.PALLADIUM_NUGGET.get());
        casting(output, "palladium_gear", "palladium", 576, ModItems.GEAR_CAST.get(), ModItems.PALLADIUM_GEAR.get());

        casting(output, "moltanium_ingot", "moltanium", 144, ModItems.INGOT_CAST.get(), ModItems.MOLTANIUM_INGOT.get());
        casting(output, "moltanium_plate", "moltanium", 144, ModItems.PLATE_CAST.get(), ModItems.MOLTANIUM_PLATE.get());
        casting(output, "moltanium_nugget", "moltanium", 16, ModItems.NUGGET_CAST.get(), ModItems.MOLTANIUM_NUGGET.get());
        casting(output, "moltanium_gear", "moltanium", 576, ModItems.GEAR_CAST.get(), ModItems.MOLTANIUM_GEAR.get());

        // Compat metals: ingot, plate, and nugget resolved from common tags.
        for (String metal : List.of("zinc", "silver", "nickel", "aluminum", "osmium")) {
            castingTag(output, metal + "_ingot", metal, 144, ModItems.INGOT_CAST.get(), "ingots/" + metal);
            castingTag(output, metal + "_plate", metal, 144, ModItems.PLATE_CAST.get(), "plates/" + metal);
            castingTag(output, metal + "_nugget", metal, 16, ModItems.NUGGET_CAST.get(), "nuggets/" + metal);
        }

        // W4-1b alloys: ingot/plate/gear resolved from common tags at runtime, only while the tag is non-empty.
        for (String metal : List.of("brass", "electrum", "invar", "constantan", "steel")) {
            castingTag(output, metal + "_ingot", metal, 144, ModItems.INGOT_CAST.get(), "ingots/" + metal);
            castingTag(output, metal + "_plate", metal, 144, ModItems.PLATE_CAST.get(), "plates/" + metal);
            castingTag(output, metal + "_gear", metal, 576, ModItems.GEAR_CAST.get(), "gears/" + metal);
        }

        // Pillar 2 molten coating: consume_cast recipes spray molten metal onto a base item.
        castingCoating(output, "cast_iron_casing", "cast_iron", 432,
                Items.POLISHED_DEEPSLATE, ModBlocks.CAST_IRON_CASING.get(), 1, 100);
        castingCoating(output, "bronze_casing", "bronze", 576,
                ModBlocks.CAST_IRON_CASING.get(), ModBlocks.BRONZE_CASING.get(), 1, 120);
        castingCoating(output, "copper_trimmed_deepslate_bricks", "copper", 144,
                Items.DEEPSLATE_BRICKS, ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get(), 2, 80);
        castingCoating(output, "bronze_fluid_pipe", "bronze", 36,
                ModBlocks.CAST_IRON_FLUID_PIPE.get(), ModBlocks.BRONZE_FLUID_PIPE.get(), 1, 40);
        castingCoating(output, "bronze_item_pipe", "bronze", 24,
                ModBlocks.CAST_IRON_ITEM_PIPE.get(), ModBlocks.BRONZE_ITEM_PIPE.get(), 1, 40);
        castingCoating(output, "cinder_gold_fluid_pipe", "cinder_gold", 36,
                ModBlocks.BRONZE_FLUID_PIPE.get(), ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), 1, 50);
        castingCoating(output, "tantalum_casing_from_tantalum", "tantalum", 432,
                ModBlocks.CAST_IRON_CASING.get(), ModBlocks.TANTALUM_CASING.get(), 1, 120);
        castingCoating(output, "tantalum_casing_from_palladium", "palladium", 432,
                ModBlocks.CAST_IRON_CASING.get(), ModBlocks.TANTALUM_CASING.get(), 1, 120);
        castingCoating(output, "moltanium_tiles", "moltanium", 288,
                Items.POLISHED_BLACKSTONE, ModBlocks.MOLTANIUM_TILES.get(), 4, 100);
        castingCoating(output, "moltanium_core_pillar", "moltanium", 144,
                ModItems.CINDER_GOLD_INGOT.get(), ModBlocks.MOLTANIUM_CORE_PILLAR.get(), 2, 100);
        // Vanilla food and copper coatings (consume_cast=true).
        castingCoating(output, "golden_apple_coating", "gold", 576,
                Items.APPLE, Items.GOLDEN_APPLE, 1, 100);
        castingCoating(output, "golden_carrot_coating", "gold", 96,
                Items.CARROT, Items.GOLDEN_CARROT, 1, 80);
        castingCoating(output, "glistering_melon_coating", "gold", 96,
                Items.MELON_SLICE, Items.GLISTERING_MELON_SLICE, 1, 80);
        castingCoating(output, "lightning_rod_coating", "copper", 144,
                Items.COPPER_INGOT, Items.LIGHTNING_ROD, 1, 80);
    }

    private static void castingTag(RecipeOutput output, String name, String metal, int amount,
            ItemLike cast, String resultTagPath) {
        var recipe = new CastingRecipe(fluidTag("molten_" + metal), amount,
                Ingredient.of(cast), ItemStack.EMPTY,
                Optional.of(itemTag(resultTagPath)), 80, 1,
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES);
        var guard = new NotCondition(new TagEmptyCondition(
                ResourceLocation.fromNamespaceAndPath("c", resultTagPath)));
        ((IRecipeOutputExtension) output).accept(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "casting/" + name),
                recipe, null, guard);
    }

    private static void casting(RecipeOutput output, String name, String metal, int amount,
            ItemLike cast, ItemLike result) {
        var recipe = new CastingRecipe(fluidTag("molten_" + metal), amount,
                Ingredient.of(cast), new ItemStack(result), 80);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "casting/" + name), recipe, null);
    }

    private static void castingCoating(RecipeOutput output, String name, String metal, int amount,
            ItemLike cast, ItemLike result, int resultCount, int ticks) {
        var recipe = new CastingRecipe(fluidTag("molten_" + metal), amount,
                Ingredient.of(cast), new ItemStack(result, resultCount),
                Optional.empty(), ticks, resultCount, List.of(), true);
        output.accept(ResourceLocation.fromNamespaceAndPath(Molta.MODID, "casting/" + name), recipe, null);
    }
}
