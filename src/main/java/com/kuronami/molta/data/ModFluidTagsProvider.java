package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModBlocks;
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

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        this.tag(cTag("steam")).add(ModFluids.STEAM.get());
        this.tag(cTag("gaseous")).add(ModFluids.STEAM.get(), ModFluids.SUPERHEATED_STEAM.get(),
                ModFluids.EXHAUST_STEAM.get());
        // Exhaust steam is spent steam: gaseous, but deliberately never in c:steam
        // so no live-steam consumer (processing machines, engines) will take it.
        this.tag(TagKey.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath("molta", "exhaust_steam")))
                .add(ModFluids.EXHAUST_STEAM.get());
        // Boiler feed water: plain water and preheated condensate are interchangeable.
        this.tag(TagKey.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath("molta", "boiler_water")))
                .add(net.minecraft.world.level.material.Fluids.WATER,
                        net.minecraft.world.level.material.Fluids.FLOWING_WATER,
                        ModFluids.CONDENSATE_WATER.get(), ModFluids.CONDENSATE_WATER_FLOWING.get());
        this.tag(TagKey.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath("molta", "superheated_steam")))
                .add(ModFluids.SUPERHEATED_STEAM.get());
        for (String metal : ModBlocks.METALS) {
            this.tag(cTag("molten_" + metal)).add(ModFluids.sourceFor(metal).get(),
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
