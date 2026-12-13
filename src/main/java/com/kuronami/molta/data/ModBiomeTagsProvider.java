package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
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
        tag(HAS_DWARVEN_STEAM_OUTPOST)
                .addTag(BiomeTags.IS_MOUNTAIN)
                .addTag(BiomeTags.IS_HILL)
                .addTag(BiomeTags.IS_TAIGA)
                .add(biome("plains"))
                .add(biome("meadow"))
                .add(biome("stony_peaks"))
                .add(biome("windswept_hills"))
                .add(biome("windswept_gravelly_hills"));
    }

    private static ResourceKey<Biome> biome(String name) {
        return ResourceKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("minecraft", name));
    }
}
