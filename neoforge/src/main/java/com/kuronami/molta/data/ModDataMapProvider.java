package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.datamaps.builtin.FurnaceFuel;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.util.concurrent.CompletableFuture;

public class ModDataMapProvider extends DataMapProvider {
    public ModDataMapProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(packOutput, lookupProvider);
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        var fuels = builder(NeoForgeDataMaps.FURNACE_FUELS);
        fuels.add(ModItems.SAWDUST.get().builtInRegistryHolder(), new FurnaceFuel(100), false);
        fuels.add(ModItems.SAWDUST_BRIQUETTE.get().builtInRegistryHolder(), new FurnaceFuel(1600), false);
        var compostables = builder(NeoForgeDataMaps.COMPOSTABLES);
        compostables.add(ModItems.SAWDUST.get().builtInRegistryHolder(),
                new net.neoforged.neoforge.registries.datamaps.builtin.Compostable(0.5F), false);
    }
}
