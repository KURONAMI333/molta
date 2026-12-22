package com.kuronami.molta.registry.bridge;

import com.kuronami.molta.Molta;
import com.kuronami.molta.MoltaBootstrap;
import com.kuronami.molta.network.CameraShakePayload;
import com.kuronami.molta.network.GrappleLinePayload;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoltaRegistryBridgeTest {

    @BeforeAll
    static void bootstrap() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Bind MoltaComponents to direct holders for unit-testing MoltaItemData without NeoForge mod init.
        MoltaComponents.registerAll(new MoltaRegistrar<DataComponentType<?>>() {
            @Override
            public <T extends DataComponentType<?>> void register(
                    ResourceLocation id, Supplier<T> factory, MoltaReg<T> target) {
                T type = factory.get();
                target.bind(Holder.direct(type));
            }
        });
    }

    // ---- MoltaFluidDef 28-fluid single source of truth ----

    @Test
    void allDefsHas28UniqueFluidsAnd56Handles() {
        List<MoltaFluidDef> defs = ModFluids.ALL_DEFS;
        assertEquals(28, defs.size(), "Expected 2 steam + 5 distilled + 21 molten = 28 fluid definitions");

        Set<String> seenIds = new HashSet<>();
        Set<ResourceLocation> seenFluidHandles = new HashSet<>();
        int steamCount = 0;
        int distilledCount = 0;
        int moltenCount = 0;
        int placeableCount = 0;

        for (MoltaFluidDef def : defs) {
            assertTrue(seenIds.add(def.id()), "Duplicate fluid def id: " + def.id());
            assertSame(def, ModFluids.defFor(def.id()), "defFor lookup mismatch for " + def.id());
            assertTrue(seenFluidHandles.add(def.source().id()), "Duplicate source handle: " + def.source().id());
            assertTrue(seenFluidHandles.add(def.flowing().id()), "Duplicate flowing handle: " + def.flowing().id());
            assertEquals(Molta.MODID, def.source().id().getNamespace());
            assertEquals(def.id(), def.source().id().getPath());
            assertEquals(def.id() + "_flowing", def.flowing().id().getPath());
            assertNotNull(def.stillTex());
            assertNotNull(def.flowTex());
            assertNotNull(def.bucketSupplier(), "Every Molta fluid has a bucket: " + def.id());

            if (def.isPlaceable()) {
                placeableCount++;
            }
            switch (def.category()) {
                case STEAM -> {
                    steamCount++;
                    assertTrue(def.isLighterThanAir(), "Steam must have negative density: " + def.id());
                    assertFalse(def.isPlaceable(), "Steam must not have a LiquidBlock: " + def.id());
                    assertFalse(def.hasBucketSounds(), "Steam should not set bucket fill/empty sounds: " + def.id());
                }
                case DISTILLED -> {
                    distilledCount++;
                    assertTrue(def.isPlaceable(), "Distilled fluid must have a LiquidBlock: " + def.id());
                    assertTrue(def.hasBucketSounds());
                }
                case MOLTEN -> {
                    moltenCount++;
                    assertEquals(3000, def.density());
                    assertEquals(4000, def.viscosity());
                    assertEquals(12, def.lightLevel());
                    assertTrue(def.temperature() >= 1200);
                    assertTrue(def.isPlaceable(), "Molten fluid must have a LiquidBlock: " + def.id());
                    assertTrue(def.hasBucketSounds());
                }
            }
        }

        assertEquals(2, steamCount);
        assertEquals(5, distilledCount);
        assertEquals(21, moltenCount);
        assertEquals(26, placeableCount);
        assertEquals(56, seenFluidHandles.size());
    }

    @Test
    void moltenAndDistilledLookupsMatchAllDefs() {
        for (String metal : ModBlocks.METALS) {
            MoltaFluidDef def = ModFluids.defFor("molten_" + metal);
            assertNotNull(def, "Missing MoltaFluidDef for metal: " + metal);
            assertSame(def.source(), ModFluids.sourceFor(metal));
            assertSame(def.flowing(), ModFluids.flowingFor(metal));
        }
        for (String distilled : ModFluids.DISTILLED) {
            MoltaFluidDef def = ModFluids.defFor(distilled);
            assertNotNull(def, "Missing MoltaFluidDef for distilled fluid: " + distilled);
            assertSame(def.source(), ModFluids.sourceForDistilled(distilled));
            assertSame(def.flowing(), ModFluids.flowingForDistilled(distilled));
        }
    }

    // ---- MoltaReg ----

    @Test
    void unboundMoltaRegThrowsOnGetAndReportsUnbound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "unbound_test");
        MoltaReg<Item> reg = MoltaReg.deferred(id);

        assertEquals(id, reg.id());
        assertEquals(id, reg.getId());
        assertFalse(reg.isBound());
        assertTrue(reg.is(id));
        assertEquals(ResourceKey.create(Registries.ITEM, id), reg.key(Registries.ITEM));
        assertThrows(IllegalStateException.class, reg::get);
        assertThrows(IllegalStateException.class, reg::value);
    }

    @Test
    void boundMoltaRegDelegatesHolderSupplierAndItemLike() {
        ResourceLocation id = ResourceLocation.withDefaultNamespace("iron_ingot");
        Holder.Reference<Item> ref = BuiltInRegistries.ITEM.getHolderOrThrow(
                ResourceKey.create(Registries.ITEM, id));
        MoltaReg<Item> reg = MoltaReg.bound(id, ref);

        assertTrue(reg.isBound());
        assertSame(Items.IRON_INGOT, reg.get());
        assertSame(Items.IRON_INGOT, reg.value());
        assertSame(Items.IRON_INGOT, reg.asItem());
        assertSame(ref, reg.holder());
        assertEquals(ref.unwrapKey(), reg.unwrapKey());
        assertTrue(reg.is(id));
        assertTrue(reg.is(ResourceKey.create(Registries.ITEM, id)));
        assertEquals(reg, ref);

        ResourceLocation blockId = ResourceLocation.withDefaultNamespace("iron_block");
        Holder.Reference<Block> blockRef = BuiltInRegistries.BLOCK.getHolderOrThrow(
                ResourceKey.create(Registries.BLOCK, blockId));
        MoltaReg<Block> blockReg = MoltaReg.bound(blockId, blockRef);
        assertSame(Blocks.IRON_BLOCK, blockReg.get());
        assertSame(Items.IRON_BLOCK, blockReg.asItem());
    }

    @Test
    void moltaRegistryCollectsOrderAndReplaysAliases() {
        MoltaRegistry<String> registry = MoltaRegistry.create(Molta.MODID);
        MoltaReg<String> first = registry.register("alpha", () -> "A");
        MoltaReg<String> second = registry.register("beta", () -> "B");
        ResourceLocation aliasFrom = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "old_alpha");
        ResourceLocation aliasTo = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alpha");
        registry.addAlias(aliasFrom, aliasTo);

        assertEquals(2, registry.getEntries().size());
        assertSame(first, registry.getEntries().get(0));
        assertSame(second, registry.getEntries().get(1));

        List<String> registeredOrder = new ArrayList<>();
        List<String> aliases = new ArrayList<>();
        registry.registerAll(new MoltaRegistrar<String>() {
            @Override
            public <T extends String> void register(ResourceLocation id, Supplier<T> factory, MoltaReg<T> target) {
                registeredOrder.add(id.getPath());
                target.bind(Holder.direct(factory.get()));
            }

            @Override
            public void addAlias(ResourceLocation from, ResourceLocation to) {
                aliases.add(from + "->" + to);
            }
        });

        assertEquals(List.of("alpha", "beta"), registeredOrder);
        assertEquals(List.of(aliasFrom + "->" + aliasTo), aliases);
        assertEquals("A", first.get());
        assertEquals("B", second.get());
    }

    // ---- MoltaComponents / ModDataComponents / MoltaItemData ----

    @Test
    void modDataComponentsFacadeMatchesMoltaComponents() {
        assertSame(MoltaComponents.TANK_FLUID, ModDataComponents.TANK_FLUID);
        assertSame(MoltaComponents.STEAM_MB, ModDataComponents.STEAM_MB);
        assertSame(MoltaComponents.BUGGY_SUPERCHARGED, ModDataComponents.BUGGY_SUPERCHARGED);
        assertSame(MoltaComponents.GOGGLES_NIGHT_VISION, ModDataComponents.GOGGLES_NIGHT_VISION);
        assertSame(MoltaComponents.RELAY_STORED, ModDataComponents.RELAY_STORED);
        assertSame(MoltaComponents.NOZZLE_FLUID, ModDataComponents.NOZZLE_FLUID);
        assertSame(MoltaComponents.FORGE_TEMPERED, ModDataComponents.FORGE_TEMPERED);
        assertEquals(7, MoltaComponents.DATA_COMPONENTS.getEntries().size());
    }

    @Test
    void moltaItemDataRoundTripsAllSevenComponents() {
        ItemStack stack = new ItemStack(Items.IRON_INGOT);

        // STEAM_MB
        assertEquals(0, MoltaItemData.getSteamMb(stack));
        MoltaItemData.setSteamMb(stack, 1250);
        assertEquals(1250, MoltaItemData.getSteamMb(stack));

        // BUGGY_SUPERCHARGED
        assertFalse(MoltaItemData.isBuggySupercharged(stack));
        MoltaItemData.setBuggySupercharged(stack, true);
        assertTrue(MoltaItemData.isBuggySupercharged(stack));

        // GOGGLES_NIGHT_VISION (defaults to true when absent)
        assertTrue(MoltaItemData.isGogglesNightVisionEnabled(stack));
        MoltaItemData.setGogglesNightVisionEnabled(stack, false);
        assertFalse(MoltaItemData.isGogglesNightVisionEnabled(stack));
        MoltaItemData.setGogglesNightVisionEnabled(stack, true);
        assertTrue(MoltaItemData.isGogglesNightVisionEnabled(stack));

        // RELAY_STORED
        assertNull(MoltaItemData.getRelayStored(stack));
        MoltaItemData.setRelayStored(stack, "minecraft:overworld@10,64,-20");
        assertEquals("minecraft:overworld@10,64,-20", MoltaItemData.getRelayStored(stack));
        MoltaItemData.clearRelayStored(stack);
        assertNull(MoltaItemData.getRelayStored(stack));

        // FORGE_TEMPERED
        assertFalse(MoltaItemData.isForgeTempered(stack));
        MoltaItemData.setForgeTempered(stack, true);
        assertTrue(MoltaItemData.isForgeTempered(stack));
        MoltaItemData.setForgeTempered(stack, false);
        assertFalse(MoltaItemData.isForgeTempered(stack));

        // TANK_FLUID
        assertTrue(MoltaItemData.getTankFluid(stack).isEmpty());
        MoltaFluidStack water = new MoltaFluidStack(Fluids.WATER, 500);
        MoltaItemData.setTankFluid(stack, water);
        assertEquals(500, MoltaItemData.getTankFluid(stack).getAmount());
        assertSame(Fluids.WATER, MoltaItemData.getTankFluid(stack).getFluid());
        MoltaSimpleFluidContent content = MoltaItemData.getTankFluidContent(stack);
        assertNotNull(content);
        assertEquals(500, content.getAmount());
        MoltaItemData.setTankFluid(stack, MoltaFluidStack.EMPTY);
        assertNull(MoltaItemData.getTankFluidContent(stack));

        // NOZZLE_FLUID
        assertTrue(MoltaItemData.getNozzleFluid(stack).isEmpty());
        MoltaItemData.setNozzleFluid(stack, new MoltaFluidStack(Fluids.LAVA, 250));
        assertEquals(250, MoltaItemData.getNozzleFluid(stack).getAmount());
        assertSame(Fluids.LAVA, MoltaItemData.getNozzleFluid(stack).getFluid());
        MoltaItemData.setNozzleFluid(stack, MoltaFluidStack.EMPTY);
        assertTrue(MoltaItemData.getNozzleFluid(stack).isEmpty());
    }

    @Test
    void allTwelvePayloadIdsAreUniqueAndUnderMoltaNamespace() {
        List<ResourceLocation> ids = List.of(
                ModNetworking.SonarHighlightPayload.TYPE.id(),
                ModNetworking.ToggleGogglesPayload.TYPE.id(),
                ModNetworking.SteamDashPayload.TYPE.id(),
                ModNetworking.HoverInputPayload.TYPE.id(),
                ModNetworking.GogglesTelemetryPayload.TYPE.id(),
                ModNetworking.RequestGogglesTelemetryPayload.TYPE.id(),
                ModNetworking.BuggyHornPayload.TYPE.id(),
                ModNetworking.BuggyBoostInputPayload.TYPE.id(),
                ModNetworking.BuggyToggleDrillPayload.TYPE.id(),
                ModNetworking.TubeTransitPayload.TYPE.id(),
                GrappleLinePayload.TYPE.id(),
                CameraShakePayload.TYPE.id());
        assertEquals(12, ids.size());
        assertEquals(12, new HashSet<>(ids).size(), "Duplicate payload ids");
        for (ResourceLocation id : ids) {
            assertEquals(Molta.MODID, id.getNamespace());
        }
    }

    @Test
    void moltaBootstrapRegistersInFixedOrder() {
        List<String> order = new ArrayList<>();
        MoltaBootstrap.registerAll(new MoltaBootstrap.RegistrationContext() {
            private <R> MoltaRegistrar<R> recording(String phase) {
                order.add(phase);
                return new MoltaRegistrar<R>() {
                    @Override
                    public <T extends R> void register(
                            ResourceLocation id, Supplier<T> factory, MoltaReg<T> target) {
                        // Do not invoke factories or mutate handles; only record phase order.
                    }
                };
            }

            @Override
            public void registerFluids(List<MoltaFluidDef> defs) {
                assertEquals(28, defs.size());
                order.add("fluids");
            }

            @Override
            public MoltaRegistrar<Block> blocks() {
                return recording("blocks");
            }

            @Override
            public MoltaRegistrar<Item> items() {
                return recording("items");
            }

            @Override
            public MoltaRegistrar<BlockEntityType<?>> blockEntities() {
                return recording("block_entities");
            }

            @Override
            public MoltaRegistrar<EntityType<?>> entities() {
                return recording("entities");
            }

            @Override
            public MoltaRegistrar<SoundEvent> sounds() {
                return recording("sounds");
            }

            @Override
            public MoltaRegistrar<ParticleType<?>> particles() {
                return recording("particles");
            }

            @Override
            public MoltaRegistrar<MenuType<?>> menus() {
                return recording("menus");
            }

            @Override
            public MoltaRegistrar<DataComponentType<?>> dataComponents() {
                return recording("data_components");
            }

            @Override
            public MoltaRegistrar<ArmorMaterial> armorMaterials() {
                return recording("armor_materials");
            }

            @Override
            public MoltaRegistrar<RecipeType<?>> recipeTypes() {
                return recording("recipe_types");
            }

            @Override
            public MoltaRegistrar<RecipeSerializer<?>> recipeSerializers() {
                return recording("recipe_serializers");
            }

            @Override
            public MoltaRegistrar<StructureType<?>> structureTypes() {
                return recording("structure_types");
            }

            @Override
            public MoltaRegistrar<StructurePieceType> structurePieces() {
                return recording("structure_pieces");
            }

            @Override
            public MoltaRegistrar<PlacementModifierType<?>> placementModifiers() {
                return recording("worldgen");
            }

            @Override
            public MoltaRegistrar<CreativeModeTab> creativeTabs() {
                return recording("creative_tabs");
            }
        });

        assertEquals(List.of(
                "fluids",
                "blocks",
                "items",
                "block_entities",
                "entities",
                "sounds",
                "particles",
                "menus",
                "data_components",
                "armor_materials",
                "recipe_types",
                "recipe_serializers",
                "structure_types",
                "structure_pieces",
                "worldgen",
                "creative_tabs"), order);
    }
}
