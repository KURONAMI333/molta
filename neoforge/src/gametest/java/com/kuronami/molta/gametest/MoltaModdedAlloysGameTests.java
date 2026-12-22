package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaModdedAlloysGameTests {

    private static final List<String> NEW_METALS = List.of("brass", "electrum", "invar", "constantan", "steel");

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void allFiveModdedMoltenAlloysRegister(GameTestHelper helper) {
        var troughFluids = TagKey.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "trough_fluids"));
        var fluidRegistry = helper.getLevel().registryAccess().registryOrThrow(Registries.FLUID);
        var troughHolders = fluidRegistry.getTag(troughFluids);
        helper.assertTrue(troughHolders.isPresent(), "molta:trough_fluids tag is missing");
        for (String metal : NEW_METALS) {
            Fluid source = ModFluids.sourceFor(metal).get();
            Fluid flowing = ModFluids.flowingFor(metal).get();
            helper.assertTrue(source != null && flowing != null, "molten " + metal + " not registered");
            helper.assertTrue(!source.getFluidType().canConvertToSource(
                            com.kuronami.molta.neoforge.adapter.NeoFluidConverters.toNeo(new MoltaFluidStack(source, 1))),
                    "molten " + metal + " can convert to source");
            helper.assertTrue(com.kuronami.molta.transfer.MoltaTransfer.get()
                            .getFluidTemperature(new MoltaFluidStack(source, 1)) > 1000,
                    "molten " + metal + " temperature too low");
            boolean inTrough = troughHolders.get().stream().anyMatch(h -> h.value() == source);
            helper.assertTrue(inTrough, "molten " + metal + " missing from molta:trough_fluids");
            helper.assertTrue(ModBlocks.moltenBlock(metal) != null, "molten " + metal + " block missing");
            helper.assertTrue(ModItems.moltenBucket(metal) != null, "molten " + metal + " bucket missing");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void alloyingRecipeResourcesCarryTagEmptyConditions(GameTestHelper helper) {
        var resourceManager = helper.getLevel().getServer().getResourceManager();
        for (String metal : NEW_METALS) {
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                    "recipe/alloying/" + metal + ".json");
            var resource = resourceManager.getResource(file);
            helper.assertTrue(resource.isPresent(), "missing generated recipe resource: " + file);
            try (var reader = resource.get().openAsReader()) {
                String json = reader.lines().collect(java.util.stream.Collectors.joining("\n"));
                helper.assertTrue(json.contains("neoforge:conditions"),
                        file + " has no neoforge:conditions: " + json);
                helper.assertTrue(json.contains("neoforge:not"),
                        file + " has no neoforge:not: " + json);
                helper.assertTrue(json.contains("neoforge:tag_empty"),
                        file + " has no neoforge:tag_empty: " + json);
            } catch (java.io.IOException e) {
                helper.assertTrue(false, "could not read " + file + ": " + e);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void tagResolvedCastingOutputResolvesRealTag(GameTestHelper helper) {
        var ironRecipe = tagRecipe("ingots/iron");
        var ironResult = ironRecipe.resolveResult(helper.getLevel());
        helper.assertTrue(!ironResult.isEmpty(), "c:ingots/iron resolved empty");
        helper.assertTrue(ironResult.is(TagKey.create(Registries.ITEM,
                        ResourceLocation.fromNamespaceAndPath("c", "ingots/iron"))),
                "resolved iron result is not in c:ingots/iron: " + ironResult);

        var bronzeRecipe = tagRecipe("ingots/bronze");
        var bronzeResult = bronzeRecipe.resolveResult(helper.getLevel());
        helper.assertTrue(!bronzeResult.isEmpty(), "c:ingots/bronze resolved empty");
        helper.assertTrue(bronzeResult.is(TagKey.create(Registries.ITEM,
                        ResourceLocation.fromNamespaceAndPath("c", "ingots/bronze"))),
                "resolved bronze result is not in c:ingots/bronze: " + bronzeResult);

        var missingRecipe = tagRecipe("ingots/molta_nonexistent_xyz");
        helper.assertTrue(missingRecipe.resolveResult(helper.getLevel()).isEmpty(),
                "empty tag must resolve to ItemStack.EMPTY");
        helper.succeed();
    }

    private static CastingRecipe tagRecipe(String itemTagPath) {
        TagKey<Fluid> fluid = TagKey.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath("c", "molten_brass"));
        TagKey<Item> resultTag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", itemTagPath));
        return new CastingRecipe(fluid, 144, Ingredient.of(ModItems.INGOT_CAST.get()),
                net.minecraft.world.item.ItemStack.EMPTY, Optional.of(resultTag), 80, 1, List.of());
    }
}
