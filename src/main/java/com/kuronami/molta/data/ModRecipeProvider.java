package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider {
    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        // Cast iron: iron ingot + coal (provisional smelt path).
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.CAST_IRON_INGOT.get())
                .requires(Items.IRON_INGOT)
                .requires(ItemTags.COALS)
                .unlockedBy(getHasName(Items.IRON_INGOT), has(Items.IRON_INGOT))
                .save(output);

        // Smelting / blasting.
        oreSmelting(output, List.of(ModItems.RAW_TIN.get(), ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get()),
                RecipeCategory.MISC, ModItems.TIN_INGOT.get(), 0.7F, 200, "tin");
        oreBlasting(output, List.of(ModItems.RAW_TIN.get(), ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get()),
                RecipeCategory.MISC, ModItems.TIN_INGOT.get(), 0.7F, 100, "tin");
        oreSmelting(output, List.of(ModItems.RAW_LEAD.get(), ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get()),
                RecipeCategory.MISC, ModItems.LEAD_INGOT.get(), 0.7F, 200, "lead");
        oreBlasting(output, List.of(ModItems.RAW_LEAD.get(), ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get()),
                RecipeCategory.MISC, ModItems.LEAD_INGOT.get(), 0.7F, 100, "lead");

        oreSmelting(output, List.of(ModItems.CAST_IRON_DUST.get()),
                RecipeCategory.MISC, ModItems.CAST_IRON_INGOT.get(), 0.1F, 200, "cast_iron_dust");
        oreSmelting(output, List.of(ModItems.TIN_DUST.get()),
                RecipeCategory.MISC, ModItems.TIN_INGOT.get(), 0.1F, 200, "tin_dust");
        oreSmelting(output, List.of(ModItems.LEAD_DUST.get()),
                RecipeCategory.MISC, ModItems.LEAD_INGOT.get(), 0.1F, 200, "lead_dust");
        oreSmelting(output, List.of(ModItems.IRON_DUST.get()),
                RecipeCategory.MISC, Items.IRON_INGOT, 0.1F, 200, "iron_dust");
        oreSmelting(output, List.of(ModItems.COPPER_DUST.get()),
                RecipeCategory.MISC, Items.COPPER_INGOT, 0.1F, 200, "copper_dust");
        oreSmelting(output, List.of(ModItems.GOLD_DUST.get()),
                RecipeCategory.MISC, Items.GOLD_INGOT, 0.1F, 200, "gold_dust");

        // 9 <-> block storage.
        nineBlockStorageRecipes(output, RecipeCategory.MISC, ModBlocks.CAST_IRON_BLOCK.get(),
                RecipeCategory.MISC, ModItems.CAST_IRON_INGOT.get());
        nineBlockStorageRecipes(output, RecipeCategory.MISC, ModBlocks.TIN_BLOCK.get(),
                RecipeCategory.MISC, ModItems.TIN_INGOT.get());
        nineBlockStorageRecipes(output, RecipeCategory.MISC, ModBlocks.LEAD_BLOCK.get(),
                RecipeCategory.MISC, ModItems.LEAD_INGOT.get());
        nineBlockStorageRecipes(output, RecipeCategory.MISC, ModBlocks.RAW_TIN_BLOCK.get(),
                RecipeCategory.MISC, ModItems.RAW_TIN.get());
        nineBlockStorageRecipes(output, RecipeCategory.MISC, ModBlocks.RAW_LEAD_BLOCK.get(),
                RecipeCategory.MISC, ModItems.RAW_LEAD.get());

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
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.CAST_IRON_CASING.get())
                .define('#', ModItems.CAST_IRON_PLATE.get())
                .pattern("###")
                .pattern("###")
                .pattern("###")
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

        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.DECORATIVE_CHIMNEY.get())
                .define('#', Items.STONE_BRICKS)
                .pattern("# #")
                .pattern("# #")
                .pattern("###")
                .unlockedBy(getHasName(Items.STONE_BRICKS), has(Items.STONE_BRICKS))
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

        // Logistics: one plate-and-tin-nugget batch makes eight pipes, no glass.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CAST_IRON_FLUID_PIPE.get(), 8)
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('T', ModItems.TIN_NUGGET.get())
                .pattern("PPP")
                .pattern(" T ")
                .pattern("PPP")
                .unlockedBy(getHasName(ModItems.CAST_IRON_PLATE.get()), has(ModItems.CAST_IRON_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CAST_IRON_ITEM_PIPE.get(), 8)
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('T', ModItems.TIN_NUGGET.get())
                .pattern("P P")
                .pattern(" T ")
                .pattern("P P")
                .unlockedBy(getHasName(ModItems.CAST_IRON_PLATE.get()), has(ModItems.CAST_IRON_PLATE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.WATER_INTAKE.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('C', ModBlocks.CAST_IRON_CASING.get())
                .define('B', Items.IRON_BARS)
                .pattern("PPP")
                .pattern("BCB")
                .pattern("P P")
                .unlockedBy(getHasName(ModBlocks.CAST_IRON_CASING.get()), has(ModBlocks.CAST_IRON_CASING.get()))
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

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CAST_IRON_TANK.get())
                .define('I', ModItems.CAST_IRON_PLATE.get())
                .define('L', ModItems.LEAD_PLATE.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .pattern("III")
                .pattern("LGL")
                .pattern("LLL")
                .unlockedBy(getHasName(ModBlocks.FORGED_GLASS.get()), has(ModBlocks.FORGED_GLASS.get()))
                .save(output);

        // Steam boiler: forged glass window over a cast-iron casing body.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.STEAM_BOILER.get())
                .define('#', ModBlocks.CAST_IRON_CASING.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('C', ModItems.COPPER_PLATE.get())
                .pattern("###")
                .pattern("GCG")
                .pattern("###")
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

        // Gauge dial: forged glass over a cast-iron plate.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.GAUGE_DIAL.get())
                .define('G', ModBlocks.FORGED_GLASS.get())
                .define('P', ModItems.CAST_IRON_PLATE.get())
                .define('N', ModItems.CAST_IRON_NUGGET.get())
                .pattern(" G ")
                .pattern("GNG")
                .pattern("PPP")
                .unlockedBy(getHasName(ModBlocks.FORGED_GLASS.get()), has(ModBlocks.FORGED_GLASS.get()))
                .save(output);
    }

    private static void nuggetRecipes(RecipeOutput output, ItemLike nugget, ItemLike ingot) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ingot)
                .requires(nugget, 9)
                .unlockedBy(getHasName(nugget), has(nugget))
                .save(output, getSimpleRecipeName(ingot) + "_from_nuggets");
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, nugget, 9)
                .requires(ingot)
                .unlockedBy(getHasName(ingot), has(ingot))
                .save(output, getSimpleRecipeName(nugget) + "_from_ingot");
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
}
