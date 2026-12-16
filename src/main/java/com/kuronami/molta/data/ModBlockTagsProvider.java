package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class ModBlockTagsProvider extends BlockTagsProvider {
    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
            String modId, ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, modId, existingFileHelper);
    }

    private static TagKey<Block> cTag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        var pickaxe = this.tag(BlockTags.MINEABLE_WITH_PICKAXE);
        pickaxe.add(ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get());
        pickaxe.add(ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get());
        pickaxe.add(ModBlocks.RAW_TIN_BLOCK.get(), ModBlocks.RAW_LEAD_BLOCK.get());
        pickaxe.add(ModBlocks.CAST_IRON_BLOCK.get(), ModBlocks.TIN_BLOCK.get(), ModBlocks.LEAD_BLOCK.get());
        pickaxe.add(ModBlocks.CAST_IRON_CASING.get());
        pickaxe.add(ModBlocks.RIVETED_CAST_IRON_PLATE.get(), ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get());
        pickaxe.add(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get(), ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get());
        pickaxe.add(ModBlocks.CAST_IRON_GRATE.get());
        pickaxe.add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
        pickaxe.add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
        pickaxe.add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get());
        pickaxe.add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get());
        pickaxe.add(ModBlocks.DECORATIVE_CHIMNEY.get());
        pickaxe.add(ModBlocks.STEAM_LANTERN.get());
        pickaxe.add(ModBlocks.FORGED_PILLAR.get(), ModBlocks.EMBER_GRATE.get(),
                ModBlocks.GILDED_FORGE_TILES.get(), ModBlocks.GILDED_FORGE_TILES_STAIRS.get(),
                ModBlocks.GILDED_FORGE_TILES_SLAB.get(), ModBlocks.BRASS_SCONCE.get(),
                ModBlocks.STEAM_VENT_GRATE.get(), ModBlocks.CARVED_DWARVEN_KEYSTONE.get());
        pickaxe.add(ModBlocks.WATER_INTAKE.get(), ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                ModBlocks.CAST_IRON_ITEM_PIPE.get(), ModBlocks.COPPER_VALVE.get(), ModBlocks.PRESSURE_GAUGE.get(),
                ModBlocks.PRESSURE_REGULATOR.get(), ModBlocks.PRESSURE_DRUM.get(), ModBlocks.SAFETY_RELIEF_VALVE.get(),
                ModBlocks.STEAM_CONDENSER.get());
        pickaxe.add(ModBlocks.CAST_IRON_TANK.get());
        pickaxe.add(ModBlocks.STEAM_BOILER.get(), ModBlocks.COPPER_BELLOWS.get(), ModBlocks.GAUGE_DIAL.get(),
                ModBlocks.MACHINE_PART.get());
        pickaxe.add(ModBlocks.STEAM_CRUSHER.get(), ModBlocks.STEAM_FURNACE.get());
        pickaxe.add(ModBlocks.STEAM_ROLLER.get(), ModBlocks.HEAVY_BLAST_DOOR.get(),
                ModBlocks.BLAST_DOOR_PART.get(), ModBlocks.ANCHOR_CORE.get(), ModBlocks.SUBTERRANEAN_RELAY.get(),
                ModBlocks.GREAT_FORGE_PRESS.get());
        pickaxe.add(ModBlocks.BRONZE_BLOCK.get(), ModBlocks.BRONZE_CASING.get(),
                ModBlocks.CINDER_GOLD_BLOCK.get());
        pickaxe.add(ModBlocks.CRUCIBLE_MELTER.get(), ModBlocks.ALLOY_MIXER.get(),
                ModBlocks.CASTING_STAMPER.get());
        pickaxe.add(ModBlocks.STEAM_ASSEMBLER.get(), ModBlocks.ORE_WASHER.get(),
                ModBlocks.STEAM_SAW.get(), ModBlocks.STEAM_PUMP.get());
        pickaxe.add(ModBlocks.MAGMA_BOILER.get(), ModBlocks.WASTE_HEAT_BOILER.get(),
                ModBlocks.AUXILIARY_BURNER.get(), ModBlocks.SIDE_PORT.get());
        pickaxe.add(ModBlocks.STEAM_CHARGING_STAND.get());
        pickaxe.add(ModBlocks.STEAM_LIFT_CONTROLLER.get(), ModBlocks.STEAM_LIFT_RAIL.get(),
                ModBlocks.STEAM_LIFT_CALL_BUTTON.get(), ModBlocks.CAMO_PISTON_PANEL.get(),
                ModBlocks.STEAM_WHISTLE.get(), ModBlocks.COPPER_PIPE_NOZZLE.get());
        pickaxe.add(ModBlocks.BRONZE_FLUID_PIPE.get(), ModBlocks.BRONZE_ITEM_PIPE.get(),
                ModBlocks.ITEM_FILTER.get(), ModBlocks.FLUID_FILTER.get());
        pickaxe.add(ModBlocks.TEMPERED_BLACKSTEEL_BLOCK.get(), ModBlocks.BLACKSTEEL_CASING.get());
        pickaxe.add(ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get(), ModBlocks.HIGH_PRESSURE_BOILER_VENT.get(),
                ModBlocks.HP_BOILER_PART.get());
        pickaxe.add(ModBlocks.CORE_ALLOY_BLOCK.get());
        pickaxe.add(ModBlocks.MAGMA_CORE_CONTROLLER.get(), ModBlocks.MAGMA_CORE_STEAM_PORT.get(),
                ModBlocks.MAGMA_CORE_FLUID_PORT.get(), ModBlocks.MAGMA_CORE_FORGE_PORT.get());
        pickaxe.add(ModBlocks.CORE_ROD.get(), ModBlocks.CORE_REFLECTOR.get(), ModBlocks.CORE_HEAT_PIPE.get(),
                ModBlocks.CORE_EXCHANGER.get(), ModBlocks.CORE_COOLANT_DUCT.get(), ModBlocks.CORE_CATALYST_INJECTOR.get());
        pickaxe.add(ModBlocks.DISTILLATION_ALEMBIC.get(), ModBlocks.QUENCHING_BATH.get());
        pickaxe.add(ModBlocks.METAL_CRYSTAL_GROWER.get(), ModBlocks.COOLING_JACKET.get(),
                ModBlocks.SUBTERRANEAN_BORE.get(), ModBlocks.STEAM_DYNAMO.get(),
                ModBlocks.CAST_IRON_VAULT.get(), ModBlocks.CINDER_GOLD_FLUID_PIPE.get());
        for (String metal : ModBlocks.METALS) {
            pickaxe.add(ModBlocks.moltenBlock(metal).get());
        }

        pickaxe.add(ModBlocks.MOLTEN_TROUGH.get(), ModBlocks.MOLTEN_SPOUT.get());

        this.tag(ModBlocks.PIPE_CONNECTABLE).add(ModBlocks.MOLTEN_TROUGH.get(), ModBlocks.MOLTEN_SPOUT.get());
        this.tag(ModBlocks.PIPE_CONNECTABLE).add(ModBlocks.WATER_INTAKE.get(),
                ModBlocks.CAST_IRON_FLUID_PIPE.get(), ModBlocks.CAST_IRON_ITEM_PIPE.get(),
                ModBlocks.COPPER_VALVE.get(), ModBlocks.PRESSURE_GAUGE.get(), ModBlocks.PRESSURE_REGULATOR.get(),
                ModBlocks.PRESSURE_DRUM.get(), ModBlocks.SAFETY_RELIEF_VALVE.get(),
                ModBlocks.STEAM_CONDENSER.get(), ModBlocks.CAST_IRON_TANK.get(),
                ModBlocks.STEAM_BOILER.get(), ModBlocks.COPPER_BELLOWS.get(), ModBlocks.GAUGE_DIAL.get(),
                ModBlocks.STEAM_CRUSHER.get(), ModBlocks.STEAM_FURNACE.get(), ModBlocks.STEAM_ROLLER.get(),
                ModBlocks.CRUCIBLE_MELTER.get(), ModBlocks.ALLOY_MIXER.get(), ModBlocks.CASTING_STAMPER.get(),
                ModBlocks.STEAM_ASSEMBLER.get(), ModBlocks.ORE_WASHER.get(),
                ModBlocks.STEAM_SAW.get(), ModBlocks.STEAM_PUMP.get(),
                ModBlocks.MAGMA_BOILER.get(), ModBlocks.WASTE_HEAT_BOILER.get(), ModBlocks.AUXILIARY_BURNER.get(),
                ModBlocks.SIDE_PORT.get(), ModBlocks.BRONZE_FLUID_PIPE.get(), ModBlocks.BRONZE_ITEM_PIPE.get(),
                ModBlocks.ITEM_FILTER.get(), ModBlocks.FLUID_FILTER.get(), ModBlocks.STEAM_CHARGING_STAND.get(),
                ModBlocks.STEAM_LIFT_CONTROLLER.get(), ModBlocks.STEAM_WHISTLE.get(),
                ModBlocks.COPPER_PIPE_NOZZLE.get(),
                ModBlocks.DISTILLATION_ALEMBIC.get(), ModBlocks.QUENCHING_BATH.get(),
                ModBlocks.METAL_CRYSTAL_GROWER.get(), ModBlocks.COOLING_JACKET.get(),
                ModBlocks.SUBTERRANEAN_BORE.get(), ModBlocks.STEAM_DYNAMO.get(),
                ModBlocks.CINDER_GOLD_FLUID_PIPE.get());

        this.tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get());
        this.tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
        this.tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
        this.tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get());
        this.tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get());
        this.tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.DECORATIVE_CHIMNEY.get());

        var needsIron = this.tag(BlockTags.NEEDS_IRON_TOOL);
        needsIron.add(ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get());
        needsIron.add(ModBlocks.RAW_TIN_BLOCK.get(), ModBlocks.RAW_LEAD_BLOCK.get());
        needsIron.add(ModBlocks.CAST_IRON_BLOCK.get(), ModBlocks.TIN_BLOCK.get(), ModBlocks.LEAD_BLOCK.get());
        needsIron.add(ModBlocks.CAST_IRON_CASING.get());
        needsIron.add(ModBlocks.RIVETED_CAST_IRON_PLATE.get(), ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get());
        needsIron.add(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get(), ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get());
        needsIron.add(ModBlocks.CAST_IRON_GRATE.get());
        needsIron.add(ModBlocks.STEAM_BOILER.get(), ModBlocks.COPPER_BELLOWS.get(), ModBlocks.GAUGE_DIAL.get(),
                ModBlocks.MACHINE_PART.get());
        needsIron.add(ModBlocks.PRESSURE_REGULATOR.get(), ModBlocks.PRESSURE_DRUM.get(),
                ModBlocks.SAFETY_RELIEF_VALVE.get(), ModBlocks.STEAM_CONDENSER.get());
        needsIron.add(ModBlocks.STEAM_CRUSHER.get(), ModBlocks.STEAM_FURNACE.get());
        needsIron.add(ModBlocks.STEAM_ROLLER.get(), ModBlocks.HEAVY_BLAST_DOOR.get(),
                ModBlocks.BLAST_DOOR_PART.get(), ModBlocks.ANCHOR_CORE.get(), ModBlocks.SUBTERRANEAN_RELAY.get(),
                ModBlocks.GREAT_FORGE_PRESS.get());
        needsIron.add(ModBlocks.BRONZE_BLOCK.get(), ModBlocks.BRONZE_CASING.get(),
                ModBlocks.CINDER_GOLD_BLOCK.get());
        needsIron.add(ModBlocks.CRUCIBLE_MELTER.get(), ModBlocks.ALLOY_MIXER.get(),
                ModBlocks.CASTING_STAMPER.get());
        needsIron.add(ModBlocks.STEAM_ASSEMBLER.get(), ModBlocks.ORE_WASHER.get(),
                ModBlocks.STEAM_SAW.get(), ModBlocks.STEAM_PUMP.get());
        needsIron.add(ModBlocks.MAGMA_BOILER.get(), ModBlocks.WASTE_HEAT_BOILER.get(),
                ModBlocks.AUXILIARY_BURNER.get(), ModBlocks.SIDE_PORT.get());
        needsIron.add(ModBlocks.STEAM_CHARGING_STAND.get());
        needsIron.add(ModBlocks.BRONZE_FLUID_PIPE.get(), ModBlocks.BRONZE_ITEM_PIPE.get(),
                ModBlocks.ITEM_FILTER.get(), ModBlocks.FLUID_FILTER.get());
        needsIron.add(ModBlocks.STEAM_LIFT_CONTROLLER.get(), ModBlocks.STEAM_LIFT_RAIL.get(),
                ModBlocks.STEAM_LIFT_CALL_BUTTON.get(), ModBlocks.CAMO_PISTON_PANEL.get(),
                ModBlocks.STEAM_WHISTLE.get(), ModBlocks.COPPER_PIPE_NOZZLE.get());
        needsIron.add(ModBlocks.TEMPERED_BLACKSTEEL_BLOCK.get(), ModBlocks.BLACKSTEEL_CASING.get());
        needsIron.add(ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get(), ModBlocks.HIGH_PRESSURE_BOILER_VENT.get(),
                ModBlocks.HP_BOILER_PART.get());
        needsIron.add(ModBlocks.CORE_ALLOY_BLOCK.get());
        needsIron.add(ModBlocks.MAGMA_CORE_CONTROLLER.get(), ModBlocks.MAGMA_CORE_STEAM_PORT.get(),
                ModBlocks.MAGMA_CORE_FLUID_PORT.get(), ModBlocks.MAGMA_CORE_FORGE_PORT.get());
        needsIron.add(ModBlocks.CORE_ROD.get(), ModBlocks.CORE_REFLECTOR.get(), ModBlocks.CORE_HEAT_PIPE.get(),
                ModBlocks.CORE_EXCHANGER.get(), ModBlocks.CORE_COOLANT_DUCT.get(), ModBlocks.CORE_CATALYST_INJECTOR.get());
        needsIron.add(ModBlocks.DISTILLATION_ALEMBIC.get(), ModBlocks.QUENCHING_BATH.get());
        needsIron.add(ModBlocks.METAL_CRYSTAL_GROWER.get(), ModBlocks.COOLING_JACKET.get(),
                ModBlocks.SUBTERRANEAN_BORE.get(), ModBlocks.STEAM_DYNAMO.get(),
                ModBlocks.CAST_IRON_VAULT.get(), ModBlocks.CINDER_GOLD_FLUID_PIPE.get());

        this.tag(cTag("ores")).add(ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get());
        this.tag(cTag("ores")).add(ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get());
        this.tag(cTag("ores/tin")).add(ModBlocks.TIN_ORE.get(), ModBlocks.DEEPSLATE_TIN_ORE.get());
        this.tag(cTag("ores/lead")).add(ModBlocks.LEAD_ORE.get(), ModBlocks.DEEPSLATE_LEAD_ORE.get());
        this.tag(cTag("ores_in_ground/stone")).add(ModBlocks.TIN_ORE.get(), ModBlocks.LEAD_ORE.get());
        this.tag(cTag("ores_in_ground/deepslate")).add(ModBlocks.DEEPSLATE_TIN_ORE.get(),
                ModBlocks.DEEPSLATE_LEAD_ORE.get());

        var storage = this.tag(cTag("storage_blocks"));
        storage.add(ModBlocks.RAW_TIN_BLOCK.get(), ModBlocks.RAW_LEAD_BLOCK.get());
        storage.add(ModBlocks.CAST_IRON_BLOCK.get(), ModBlocks.TIN_BLOCK.get(), ModBlocks.LEAD_BLOCK.get());
        this.tag(cTag("storage_blocks/raw_tin")).add(ModBlocks.RAW_TIN_BLOCK.get());
        this.tag(cTag("storage_blocks/raw_lead")).add(ModBlocks.RAW_LEAD_BLOCK.get());
        this.tag(cTag("storage_blocks/cast_iron")).add(ModBlocks.CAST_IRON_BLOCK.get());
        this.tag(cTag("storage_blocks/tin")).add(ModBlocks.TIN_BLOCK.get());
        this.tag(cTag("storage_blocks/lead")).add(ModBlocks.LEAD_BLOCK.get());
        storage.add(ModBlocks.BRONZE_BLOCK.get(), ModBlocks.CINDER_GOLD_BLOCK.get());
        this.tag(cTag("storage_blocks/bronze")).add(ModBlocks.BRONZE_BLOCK.get());
        this.tag(cTag("storage_blocks/cinder_gold")).add(ModBlocks.CINDER_GOLD_BLOCK.get());
        storage.add(ModBlocks.TEMPERED_BLACKSTEEL_BLOCK.get());
        this.tag(cTag("storage_blocks/tempered_blacksteel")).add(ModBlocks.TEMPERED_BLACKSTEEL_BLOCK.get());
        storage.add(ModBlocks.CORE_ALLOY_BLOCK.get());
        this.tag(cTag("storage_blocks/core_alloy")).add(ModBlocks.CORE_ALLOY_BLOCK.get());
        this.tag(TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath("create", "non_movable")))
                .add(ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get(), ModBlocks.HIGH_PRESSURE_BOILER_VENT.get(),
                        ModBlocks.HP_BOILER_PART.get(),
                        ModBlocks.SUBTERRANEAN_BORE.get(), ModBlocks.MAGMA_CORE_CONTROLLER.get(),
                        ModBlocks.MAGMA_CORE_STEAM_PORT.get(), ModBlocks.MAGMA_CORE_FLUID_PORT.get(),
                        ModBlocks.MAGMA_CORE_FORGE_PORT.get(), ModBlocks.GREAT_FORGE_PRESS.get(),
                        ModBlocks.PRESSURE_DRUM.get());
        this.tag(TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "magma_core_shell")))
                .add(ModBlocks.MAGMA_CORE_CONTROLLER.get(), ModBlocks.MAGMA_CORE_STEAM_PORT.get(),
                        ModBlocks.MAGMA_CORE_FLUID_PORT.get(), ModBlocks.MAGMA_CORE_FORGE_PORT.get(),
                        ModBlocks.BLACKSTEEL_CASING.get(), ModBlocks.FORGED_GLASS.get());
        this.tag(TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "magma_core_interior")))
                .add(ModBlocks.CORE_ROD.get(), ModBlocks.CORE_REFLECTOR.get(), ModBlocks.CORE_HEAT_PIPE.get(),
                        ModBlocks.CORE_EXCHANGER.get(), ModBlocks.CORE_COOLANT_DUCT.get(),
                        ModBlocks.CORE_CATALYST_INJECTOR.get());

        this.tag(TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "waste_heat_sources")))
                .add(ModBlocks.STEAM_CRUSHER.get(), ModBlocks.STEAM_FURNACE.get(), ModBlocks.STEAM_ROLLER.get(),
                        ModBlocks.CRUCIBLE_MELTER.get(), ModBlocks.ALLOY_MIXER.get(),
                        ModBlocks.CASTING_STAMPER.get(), ModBlocks.STEAM_ASSEMBLER.get(),
                        ModBlocks.ORE_WASHER.get(), ModBlocks.STEAM_SAW.get(), ModBlocks.STEAM_PUMP.get(),
                        ModBlocks.DISTILLATION_ALEMBIC.get(), ModBlocks.QUENCHING_BATH.get(),
                        ModBlocks.METAL_CRYSTAL_GROWER.get(), ModBlocks.SUBTERRANEAN_BORE.get());

        this.tag(BlockTags.STAIRS).add(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get());
        this.tag(BlockTags.STAIRS).add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
        this.tag(BlockTags.STAIRS).add(ModBlocks.GILDED_FORGE_TILES_STAIRS.get());
        this.tag(BlockTags.SLABS).add(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get());
        this.tag(BlockTags.SLABS).add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get());
        this.tag(BlockTags.SLABS).add(ModBlocks.GILDED_FORGE_TILES_SLAB.get());
        this.tag(BlockTags.WALLS).add(ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get());
        this.tag(BlockTags.WALLS).add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get());

        this.tag(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS).add(ModBlocks.FORGED_GLASS.get());
        this.tag(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS_COLORLESS)
                .add(ModBlocks.FORGED_GLASS.get());
        this.tag(BlockTags.IMPERMEABLE).add(ModBlocks.FORGED_GLASS.get());

        // Drill arm refusal list: unbreakable, bed-like and container blocks the miner never touches.
        this.tag(TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "drill_blacklist")))
                .add(net.minecraft.world.level.block.Blocks.OBSIDIAN,
                        net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN,
                        net.minecraft.world.level.block.Blocks.REINFORCED_DEEPSLATE,
                        net.minecraft.world.level.block.Blocks.SPAWNER,
                        net.minecraft.world.level.block.Blocks.TRIAL_SPAWNER,
                        net.minecraft.world.level.block.Blocks.VAULT,
                        net.minecraft.world.level.block.Blocks.BUDDING_AMETHYST,
                        net.minecraft.world.level.block.Blocks.BEDROCK,
                        net.minecraft.world.level.block.Blocks.END_PORTAL_FRAME,
                        net.minecraft.world.level.block.Blocks.COMMAND_BLOCK,
                        net.minecraft.world.level.block.Blocks.CHAIN_COMMAND_BLOCK,
                        net.minecraft.world.level.block.Blocks.REPEATING_COMMAND_BLOCK,
                        net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK,
                        net.minecraft.world.level.block.Blocks.JIGSAW);
    }
}
