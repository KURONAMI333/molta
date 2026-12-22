package com.kuronami.molta;

import com.kuronami.molta.registry.ModArmorMaterials;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModCreativeTabs;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.ModStructures;
import com.kuronami.molta.registry.bridge.MoltaComponents;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.menu.ModMenus;
import com.kuronami.molta.worldgen.ModWorldgen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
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

/**
 * Common registration bootstrap enforcing a single deterministic registration
 * order across all loaders (Fluids -> Blocks -> Items -> BlockEntities ->
 * Entities -> Sounds -> Particles -> Menus -> DataComponents -> ArmorMaterials
 * -> RecipeTypes -> RecipeSerializers -> Structures -> Worldgen -> CreativeTabs).
 */
public final class MoltaBootstrap {

    /** Loader-supplied registration sinks for every Molta registry. */
    public interface RegistrationContext {
        void registerFluids(List<MoltaFluidDef> defs);

        MoltaRegistrar<Block> blocks();

        MoltaRegistrar<Item> items();

        MoltaRegistrar<BlockEntityType<?>> blockEntities();

        MoltaRegistrar<EntityType<?>> entities();

        MoltaRegistrar<SoundEvent> sounds();

        MoltaRegistrar<ParticleType<?>> particles();

        MoltaRegistrar<MenuType<?>> menus();

        MoltaRegistrar<DataComponentType<?>> dataComponents();

        MoltaRegistrar<ArmorMaterial> armorMaterials();

        MoltaRegistrar<RecipeType<?>> recipeTypes();

        MoltaRegistrar<RecipeSerializer<?>> recipeSerializers();

        MoltaRegistrar<StructureType<?>> structureTypes();

        MoltaRegistrar<StructurePieceType> structurePieces();

        MoltaRegistrar<PlacementModifierType<?>> placementModifiers();

        MoltaRegistrar<CreativeModeTab> creativeTabs();
    }

    private MoltaBootstrap() {
    }

    /** Executes all common registrations in the fixed cross-loader order. */
    public static void registerAll(RegistrationContext ctx) {
        ctx.registerFluids(ModFluids.ALL_DEFS);
        ModBlocks.registerAll(ctx.blocks());
        ModItems.registerAll(ctx.items());
        ModBlockEntities.registerAll(ctx.blockEntities());
        ModEntities.registerAll(ctx.entities());
        ModSounds.registerAll(ctx.sounds());
        ModParticles.registerAll(ctx.particles());
        ModMenus.registerAll(ctx.menus());
        MoltaComponents.registerAll(ctx.dataComponents());
        ModArmorMaterials.registerAll(ctx.armorMaterials());
        ModRecipeTypes.registerAll(ctx.recipeTypes());
        ModRecipeSerializers.registerAll(ctx.recipeSerializers());
        ModStructures.registerAllTypes(ctx.structureTypes());
        ModStructures.registerAllPieces(ctx.structurePieces());
        ModWorldgen.registerAll(ctx.placementModifiers());
        ModCreativeTabs.registerAll(ctx.creativeTabs());
    }
}
