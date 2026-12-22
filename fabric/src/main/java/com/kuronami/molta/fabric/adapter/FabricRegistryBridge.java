package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.MoltaBootstrap;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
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

import java.util.List;
import java.util.function.Supplier;

/**
 * Immediate {@link Registry#registerForHolder} bridge for {@link MoltaBootstrap}
 * on Fabric 1.21.1, preserving the fixed cross-loader registration order.
 */
public final class FabricRegistryBridge implements MoltaBootstrap.RegistrationContext {

    private FabricRegistryBridge() {
    }

    public static void bootstrap() {
        MoltaBootstrap.registerAll(new FabricRegistryBridge());
    }

    private static <R> MoltaRegistrar<R> wrap(Registry<R> registry) {
        return new MoltaRegistrar<>() {
            @Override
            public <T extends R> void register(ResourceLocation id, Supplier<T> factory, MoltaReg<T> target) {
                T value = factory.get();
                Holder.Reference<R> holder = Registry.registerForHolder(registry, id, value);
                target.bindHolder(holder, () -> value);
            }
        };
    }

    @Override
    public void registerFluids(List<MoltaFluidDef> defs) {
        FabricFluidRegistrar.register(defs);
    }

    @Override
    public MoltaRegistrar<Block> blocks() {
        return wrap(BuiltInRegistries.BLOCK);
    }

    @Override
    public MoltaRegistrar<Item> items() {
        return wrap(BuiltInRegistries.ITEM);
    }

    @Override
    public MoltaRegistrar<BlockEntityType<?>> blockEntities() {
        return wrap(BuiltInRegistries.BLOCK_ENTITY_TYPE);
    }

    @Override
    public MoltaRegistrar<EntityType<?>> entities() {
        return wrap(BuiltInRegistries.ENTITY_TYPE);
    }

    @Override
    public MoltaRegistrar<SoundEvent> sounds() {
        return wrap(BuiltInRegistries.SOUND_EVENT);
    }

    @Override
    public MoltaRegistrar<ParticleType<?>> particles() {
        return wrap(BuiltInRegistries.PARTICLE_TYPE);
    }

    @Override
    public MoltaRegistrar<MenuType<?>> menus() {
        return wrap(BuiltInRegistries.MENU);
    }

    @Override
    public MoltaRegistrar<DataComponentType<?>> dataComponents() {
        return wrap(BuiltInRegistries.DATA_COMPONENT_TYPE);
    }

    @Override
    public MoltaRegistrar<ArmorMaterial> armorMaterials() {
        return wrap(BuiltInRegistries.ARMOR_MATERIAL);
    }

    @Override
    public MoltaRegistrar<RecipeType<?>> recipeTypes() {
        return wrap(BuiltInRegistries.RECIPE_TYPE);
    }

    @Override
    public MoltaRegistrar<RecipeSerializer<?>> recipeSerializers() {
        return wrap(BuiltInRegistries.RECIPE_SERIALIZER);
    }

    @Override
    public MoltaRegistrar<StructureType<?>> structureTypes() {
        return wrap(BuiltInRegistries.STRUCTURE_TYPE);
    }

    @Override
    public MoltaRegistrar<StructurePieceType> structurePieces() {
        return wrap(BuiltInRegistries.STRUCTURE_PIECE);
    }

    @Override
    public MoltaRegistrar<PlacementModifierType<?>> placementModifiers() {
        return wrap(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE);
    }

    @Override
    public MoltaRegistrar<CreativeModeTab> creativeTabs() {
        return wrap(BuiltInRegistries.CREATIVE_MODE_TAB);
    }
}
