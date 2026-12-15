package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.worldgen.ConfigOreTogglePlacementModifier;
import com.kuronami.molta.worldgen.DwarvenSteamOutpostStructure;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Map;

public final class MoltaBootstrap {
    public static final ResourceKey<ConfiguredFeature<?, ?>> TIN_ORE_CONFIGURED = configuredKey("tin_ore");
    public static final ResourceKey<ConfiguredFeature<?, ?>> LEAD_ORE_CONFIGURED = configuredKey("lead_ore");
    public static final ResourceKey<PlacedFeature> TIN_ORE_PLACED = placedKey("tin_ore");
    public static final ResourceKey<PlacedFeature> LEAD_ORE_PLACED = placedKey("lead_ore");
    public static final ResourceKey<BiomeModifier> TIN_ORE_BIOME_MODIFIER = biomeModifierKey("tin_ore");
    public static final ResourceKey<BiomeModifier> LEAD_ORE_BIOME_MODIFIER = biomeModifierKey("lead_ore");
    public static final ResourceKey<Structure> DWARVEN_STEAM_OUTPOST_STRUCTURE = ResourceKey.create(
            Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Molta.MODID, "dwarven_steam_outpost"));
    public static final ResourceKey<StructureSet> DWARVEN_STEAM_OUTPOST_SET = ResourceKey.create(
            Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath(Molta.MODID, "dwarven_steam_outpost"));

    private MoltaBootstrap() {
    }

    public static RegistrySetBuilder builder() {
        return new RegistrySetBuilder()
                .add(Registries.CONFIGURED_FEATURE, MoltaBootstrap::bootstrapConfigured)
                .add(Registries.PLACED_FEATURE, MoltaBootstrap::bootstrapPlaced)
                .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, MoltaBootstrap::bootstrapBiomeModifiers)
                .add(Registries.STRUCTURE, MoltaBootstrap::bootstrapStructures)
                .add(Registries.STRUCTURE_SET, MoltaBootstrap::bootstrapStructureSets);
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> configuredKey(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, name));
    }

    private static ResourceKey<PlacedFeature> placedKey(String name) {
        return ResourceKey.create(Registries.PLACED_FEATURE,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, name));
    }

    private static ResourceKey<BiomeModifier> biomeModifierKey(String name) {
        return ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, name));
    }

    private static void bootstrapConfigured(BootstrapContext<ConfiguredFeature<?, ?>> registry) {
        registry.register(TIN_ORE_CONFIGURED, new ConfiguredFeature<>(Feature.ORE,
                new OreConfiguration(List.of(
                        OreConfiguration.target(
                                new BlockMatchTest(Blocks.STONE),
                                ModBlocks.TIN_ORE.get().defaultBlockState()),
                        OreConfiguration.target(
                                new BlockMatchTest(Blocks.DEEPSLATE),
                                ModBlocks.DEEPSLATE_TIN_ORE.get().defaultBlockState())),
                        9, 0.0F)));
        registry.register(LEAD_ORE_CONFIGURED, new ConfiguredFeature<>(Feature.ORE,
                new OreConfiguration(List.of(
                        OreConfiguration.target(
                                new BlockMatchTest(Blocks.STONE),
                                ModBlocks.LEAD_ORE.get().defaultBlockState()),
                        OreConfiguration.target(
                                new BlockMatchTest(Blocks.DEEPSLATE),
                                ModBlocks.DEEPSLATE_LEAD_ORE.get().defaultBlockState())),
                        8, 0.0F)));
    }

    private static void bootstrapPlaced(BootstrapContext<PlacedFeature> registry) {
        var configured = registry.lookup(Registries.CONFIGURED_FEATURE);
        registerPlaced(registry, TIN_ORE_PLACED, configured.getOrThrow(TIN_ORE_CONFIGURED), 5, -16, 72,
                ConfigOreTogglePlacementModifier.TIN);
        registerPlaced(registry, LEAD_ORE_PLACED, configured.getOrThrow(LEAD_ORE_CONFIGURED), 4, -48, 32,
                ConfigOreTogglePlacementModifier.LEAD);
    }

    private static void registerPlaced(BootstrapContext<PlacedFeature> registry,
            ResourceKey<PlacedFeature> key, Holder<ConfiguredFeature<?, ?>> configured, int count, int minY, int maxY,
            String ore) {
        var placed = new PlacedFeature(configured, List.of(
                new ConfigOreTogglePlacementModifier(ore),
                CountPlacement.of(count),
                InSquarePlacement.spread(),
                HeightRangePlacement.triangle(VerticalAnchor.absolute(minY), VerticalAnchor.absolute(maxY)),
                BiomeFilter.biome()));
        registry.register(key, placed);
    }

    private static void bootstrapStructures(BootstrapContext<Structure> registry) {
        var biomes = registry.lookup(Registries.BIOME);
        HolderSet<Biome> validBiomes = biomes.getOrThrow(ModBiomeTagsProvider.HAS_DWARVEN_STEAM_OUTPOST);
        var settings = new Structure.StructureSettings(validBiomes, Map.of(),
                GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.BEARD_THIN);
        registry.register(DWARVEN_STEAM_OUTPOST_STRUCTURE, new DwarvenSteamOutpostStructure(settings));
    }

    private static void bootstrapStructureSets(BootstrapContext<StructureSet> registry) {
        var structures = registry.lookup(Registries.STRUCTURE);
        registry.register(DWARVEN_STEAM_OUTPOST_SET, new StructureSet(
                structures.getOrThrow(DWARVEN_STEAM_OUTPOST_STRUCTURE),
                new RandomSpreadStructurePlacement(28, 10, RandomSpreadType.LINEAR, 18304217)));
    }

    private static void bootstrapBiomeModifiers(BootstrapContext<BiomeModifier> registry) {
        var biomes = registry.lookup(Registries.BIOME);
        var placed = registry.lookup(Registries.PLACED_FEATURE);
        HolderSet<Biome> overworld = biomes.getOrThrow(TagKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("minecraft", "is_overworld")));
        registry.register(TIN_ORE_BIOME_MODIFIER, new BiomeModifiers.AddFeaturesBiomeModifier(overworld,
                HolderSet.direct(placed.getOrThrow(TIN_ORE_PLACED)), GenerationStep.Decoration.UNDERGROUND_ORES));
        registry.register(LEAD_ORE_BIOME_MODIFIER, new BiomeModifiers.AddFeaturesBiomeModifier(overworld,
                HolderSet.direct(placed.getOrThrow(LEAD_ORE_PLACED)), GenerationStep.Decoration.UNDERGROUND_ORES));
    }
}
