package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaModdedAlloysGameTests {

    private static final List<String> NEW_METALS = List.of("brass", "electrum", "invar", "constantan", "steel");

    private static void placeMixer(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.ALLOY_MIXER.get().defaultBlockState()
                .setValue(AlloyMixerBlock.FACING, facing));
        for (Vec3i offset : AlloyMixerBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void allFiveModdedMoltenAlloysRegisterAndMixInAlloyMixer(GameTestHelper helper) {
        var troughFluids = TagKey.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "trough_fluids"));
        var fluidRegistry = helper.getLevel().registryAccess().registryOrThrow(Registries.FLUID);
        var troughHolders = fluidRegistry.getTag(troughFluids);
        helper.assertTrue(troughHolders.isPresent(), "molta:trough_fluids tag is missing");
        for (String metal : NEW_METALS) {
            Fluid source = ModFluids.sourceFor(metal).get();
            Fluid flowing = ModFluids.flowingFor(metal).get();
            helper.assertTrue(source != null && flowing != null, "molten " + metal + " not registered");
            helper.assertTrue(!source.getFluidType().canConvertToSource(new FluidStack(source, 1)),
                    "molten " + metal + " can convert to source");
            helper.assertTrue(source.getFluidType().getTemperature(new FluidStack(source, 1)) > 1000,
                    "molten " + metal + " temperature too low");
            boolean inTrough = troughHolders.get().stream().anyMatch(h -> h.value() == source);
            helper.assertTrue(inTrough, "molten " + metal + " missing from molta:trough_fluids");
            helper.assertTrue(ModBlocks.moltenBlock(metal) != null, "molten " + metal + " block missing");
            helper.assertTrue(ModItems.moltenBucket(metal) != null, "molten " + metal + " bucket missing");
        }

        BlockPos mixerPos = new BlockPos(2, 2, 2);
        placeMixer(helper, mixerPos);
        AlloyMixerBlockEntity mixer = helper.getBlockEntity(mixerPos);
        mixer.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 8000), IFluidHandler.FluidAction.EXECUTE);
        mixer.getInputA().fill(new FluidStack(ModFluids.sourceFor("copper").get(), 72),
                IFluidHandler.FluidAction.EXECUTE);
        mixer.getInputB().fill(new FluidStack(ModFluids.sourceFor("zinc").get(), 72),
                IFluidHandler.FluidAction.EXECUTE);
        AtomicBoolean steelPhase = new AtomicBoolean();
        helper.succeedWhen(() -> {
            if (!steelPhase.get()) {
                helper.assertTrue(mixer.getOutputAmount() >= 144
                                && mixer.getOutputTank().getFluid().is(ModFluids.sourceFor("brass").get()),
                        "mixer produced no molten brass");
                mixer.getOutputTank().drain(144, IFluidHandler.FluidAction.EXECUTE);
                mixer.getInputA().fill(new FluidStack(ModFluids.sourceFor("iron").get(), 144),
                        IFluidHandler.FluidAction.EXECUTE);
                mixer.getInputB().fill(new FluidStack(ModFluids.sourceFor("cast_iron").get(), 144),
                        IFluidHandler.FluidAction.EXECUTE);
                steelPhase.set(true);
            }
            helper.assertTrue(mixer.getOutputAmount() >= 288
                            && mixer.getOutputTank().getFluid().is(ModFluids.sourceFor("steel").get()),
                    "mixer produced no molten steel");
        });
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
