package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class ModBiomeTagsProvider extends BiomeTagsProvider {
    public static final TagKey<Biome> HAS_DWARVEN_STEAM_OUTPOST = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "has_structure/dwarven_steam_outpost"));

    public ModBiomeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries,
            String modId, ExistingFileHelper existingFileHelper) {
        super(output, registries, modId, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // Intentionally empty: the dwarven steam outpost no longer generates in new worlds.
        tag(HAS_DWARVEN_STEAM_OUTPOST);
    }
}
