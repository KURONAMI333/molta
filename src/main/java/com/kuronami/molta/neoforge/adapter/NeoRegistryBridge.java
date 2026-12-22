package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.MoltaBootstrap;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/**
 * Bridges {@link MoltaBootstrap} common registries onto NeoForge's
 * {@link DeferredRegister} instances and attaches them to the mod event bus.
 */
public final class NeoRegistryBridge implements MoltaBootstrap.RegistrationContext {

    private final IEventBus modEventBus;

    private final DeferredRegister<Block> blocks;
    private final DeferredRegister<Item> items;
    private final DeferredRegister<BlockEntityType<?>> blockEntities;
    private final DeferredRegister<EntityType<?>> entities;
    private final DeferredRegister<SoundEvent> sounds;
    private final DeferredRegister<ParticleType<?>> particles;
    private final DeferredRegister<MenuType<?>> menus;
    private final DeferredRegister<DataComponentType<?>> dataComponents;
    private final DeferredRegister<ArmorMaterial> armorMaterials;
    private final DeferredRegister<RecipeType<?>> recipeTypes;
    private final DeferredRegister<RecipeSerializer<?>> recipeSerializers;
    private final DeferredRegister<StructureType<?>> structureTypes;
    private final DeferredRegister<StructurePieceType> structurePieces;
    private final DeferredRegister<PlacementModifierType<?>> placementModifiers;
    private final DeferredRegister<CreativeModeTab> creativeTabs;

    private NeoRegistryBridge(IEventBus modEventBus) {
        this.modEventBus = modEventBus;
        this.blocks = DeferredRegister.create(Registries.BLOCK, Molta.MODID);
        this.items = DeferredRegister.create(Registries.ITEM, Molta.MODID);
        this.blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Molta.MODID);
        this.entities = DeferredRegister.create(Registries.ENTITY_TYPE, Molta.MODID);
        this.sounds = DeferredRegister.create(Registries.SOUND_EVENT, Molta.MODID);
        this.particles = DeferredRegister.create(Registries.PARTICLE_TYPE, Molta.MODID);
        this.menus = DeferredRegister.create(Registries.MENU, Molta.MODID);
        this.dataComponents = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Molta.MODID);
        this.armorMaterials = DeferredRegister.create(Registries.ARMOR_MATERIAL, Molta.MODID);
        this.recipeTypes = DeferredRegister.create(Registries.RECIPE_TYPE, Molta.MODID);
        this.recipeSerializers = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Molta.MODID);
        this.structureTypes = DeferredRegister.create(Registries.STRUCTURE_TYPE, Molta.MODID);
        this.structurePieces = DeferredRegister.create(Registries.STRUCTURE_PIECE, Molta.MODID);
        this.placementModifiers = DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Molta.MODID);
        this.creativeTabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Molta.MODID);
    }

    /** Executes {@link MoltaBootstrap#registerAll} and attaches all DeferredRegisters to {@code modEventBus}. */
    public static void bootstrap(IEventBus modEventBus) {
        NeoRegistryBridge bridge = new NeoRegistryBridge(modEventBus);
        MoltaBootstrap.registerAll(bridge);
        bridge.attach();
    }

    private void attach() {
        blocks.register(modEventBus);
        items.register(modEventBus);
        blockEntities.register(modEventBus);
        entities.register(modEventBus);
        sounds.register(modEventBus);
        particles.register(modEventBus);
        menus.register(modEventBus);
        dataComponents.register(modEventBus);
        armorMaterials.register(modEventBus);
        recipeTypes.register(modEventBus);
        recipeSerializers.register(modEventBus);
        structureTypes.register(modEventBus);
        structurePieces.register(modEventBus);
        placementModifiers.register(modEventBus);
        creativeTabs.register(modEventBus);
    }

    private static <R> MoltaRegistrar<R> wrap(DeferredRegister<R> dr) {
        return new MoltaRegistrar<R>() {
            @Override
            public <T extends R> void register(ResourceLocation id, Supplier<T> factory, MoltaReg<T> target) {
                DeferredHolder<R, T> holder = dr.register(id.getPath(), factory);
                target.bindHolder(holder, holder);
            }

            @Override
            public void addAlias(ResourceLocation from, ResourceLocation to) {
                dr.addAlias(from, to);
            }
        };
    }

    @Override
    public void registerFluids(List<MoltaFluidDef> defs) {
        NeoFluidRegistrar.register(defs, modEventBus);
    }

    @Override
    public MoltaRegistrar<Block> blocks() {
        return wrap(blocks);
    }

    @Override
    public MoltaRegistrar<Item> items() {
        return wrap(items);
    }

    @Override
    public MoltaRegistrar<BlockEntityType<?>> blockEntities() {
        return wrap(blockEntities);
    }

    @Override
    public MoltaRegistrar<EntityType<?>> entities() {
        return wrap(entities);
    }

    @Override
    public MoltaRegistrar<SoundEvent> sounds() {
        return wrap(sounds);
    }

    @Override
    public MoltaRegistrar<ParticleType<?>> particles() {
        return wrap(particles);
    }

    @Override
    public MoltaRegistrar<MenuType<?>> menus() {
        return wrap(menus);
    }

    @Override
    public MoltaRegistrar<DataComponentType<?>> dataComponents() {
        return wrap(dataComponents);
    }

    @Override
    public MoltaRegistrar<ArmorMaterial> armorMaterials() {
        return wrap(armorMaterials);
    }

    @Override
    public MoltaRegistrar<RecipeType<?>> recipeTypes() {
        return wrap(recipeTypes);
    }

    @Override
    public MoltaRegistrar<RecipeSerializer<?>> recipeSerializers() {
        return wrap(recipeSerializers);
    }

    @Override
    public MoltaRegistrar<StructureType<?>> structureTypes() {
        return wrap(structureTypes);
    }

    @Override
    public MoltaRegistrar<StructurePieceType> structurePieces() {
        return wrap(structurePieces);
    }

    @Override
    public MoltaRegistrar<PlacementModifierType<?>> placementModifiers() {
        return wrap(placementModifiers);
    }

    @Override
    public MoltaRegistrar<CreativeModeTab> creativeTabs() {
        return wrap(creativeTabs);
    }
}
