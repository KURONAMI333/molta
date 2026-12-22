package com.kuronami.molta.compat;

import com.kuronami.molta.recipe.AlloyingRecipe;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared JEI/EMI visibility rules: a compat metal that no other mod provides
 * (no {@code c:ingots/<metal>}) hides its molten bucket, its molten fluid and
 * the melting/alloying recipes that output it.
 */
public final class CompatMetalVisibility {
    private CompatMetalVisibility() {
    }

    /** Molten bucket items and molten fluids of absent compat metals. */
    public static List<Item> hiddenBucketItems() {
        List<Item> items = new ArrayList<>();
        for (String metal : ModBlocks.COMPAT_METALS) {
            if (!ModBlocks.isMetalPresent(metal)) {
                items.add(ModItems.moltenBucket(metal).get());
            }
        }
        return items;
    }

    /** Molten fluids (source and flowing) of absent compat metals. */
    public static List<Fluid> hiddenFluids() {
        List<Fluid> fluids = new ArrayList<>();
        for (String metal : ModBlocks.COMPAT_METALS) {
            if (!ModBlocks.isMetalPresent(metal)) {
                fluids.add(ModFluids.sourceFor(metal).get());
                fluids.add(ModFluids.flowingFor(metal).get());
            }
        }
        return fluids;
    }

    public static boolean isHiddenFluid(Fluid fluid) {
        if (fluid == null) {
            return false;
        }
        for (String metal : ModBlocks.COMPAT_METALS) {
            if ((ModFluids.sourceFor(metal).get() == fluid || ModFluids.flowingFor(metal).get() == fluid)
                    && !ModBlocks.isMetalPresent(metal)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isHiddenOutput(MoltaFluidStack stack) {
        return stack != null && !stack.isEmpty() && isHiddenFluid(stack.getFluid());
    }

    public static boolean isMeltingVisible(MeltingRecipe recipe) {
        return !recipe.getInput().isEmpty() && !isHiddenOutput(recipe.getOutput());
    }

    public static boolean isAlloyingVisible(AlloyingRecipe recipe) {
        return !isHiddenOutput(recipe.getOutput());
    }
}
