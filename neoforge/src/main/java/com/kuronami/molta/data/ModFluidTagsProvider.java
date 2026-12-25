package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluidTags;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.FluidTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class ModFluidTagsProvider extends FluidTagsProvider {
    public ModFluidTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
            String modId, ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, modId, existingFileHelper);
    }

    private static TagKey<Fluid> cTag(String path) {
        return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    private static TagKey<Fluid> moltaTag(String path) {
        return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("molta", path));
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        this.tag(cTag("steam")).add(ModFluids.STEAM.get());
        this.tag(cTag("gaseous")).add(ModFluids.STEAM.get(), ModFluids.SUPERHEATED_STEAM.get());
        this.tag(cTag("plantoil")).add(ModFluids.PLANT_OIL.get(), ModFluids.PLANT_OIL_FLOWING.get());
        this.tag(ModFluidTags.BOILER_WATER)
                .add(net.minecraft.world.level.material.Fluids.WATER,
                        net.minecraft.world.level.material.Fluids.FLOWING_WATER);
        this.tag(moltaTag("superheated_steam"))
                .add(ModFluids.SUPERHEATED_STEAM.get());
        // Keep Molta's 144 mB molten metals in a dedicated molta:molten_* tag so
        // 90 mB smeltery mods (e.g. Tinkers' Construct) cannot form a 144 -> 90 mB
        // infinite metal duplication loop over shared c:/forge: molten tags.
        for (String metal : ModBlocks.METALS) {
            this.tag(moltaTag("molten_" + metal)).add(ModFluids.sourceFor(metal).get(),
                    ModFluids.flowingFor(metal).get());
        }
        var troughFluids = this.tag(TagKey.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath("molta", "trough_fluids")));
        troughFluids.add(net.minecraft.world.level.material.Fluids.LAVA,
                net.minecraft.world.level.material.Fluids.FLOWING_LAVA);
        for (String metal : ModBlocks.METALS) {
            troughFluids.add(ModFluids.sourceFor(metal).get(), ModFluids.flowingFor(metal).get());
        }
    }
}
