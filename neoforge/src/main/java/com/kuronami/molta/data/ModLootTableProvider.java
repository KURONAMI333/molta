package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.HashSet;
import java.util.Set;

public class ModLootTableProvider extends BlockLootSubProvider {
    public ModLootTableProvider(HolderLookup.Provider registries) {
        super(explosionResistantItems(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    private static Set<net.minecraft.world.item.Item> explosionResistantItems() {
        Set<net.minecraft.world.item.Item> items = new HashSet<>();
        items.add(ModItems.TIN_ORE.get());
        items.add(ModItems.DEEPSLATE_TIN_ORE.get());
        items.add(ModItems.LEAD_ORE.get());
        items.add(ModItems.DEEPSLATE_LEAD_ORE.get());
        items.add(ModItems.RAW_TIN_BLOCK.get());
        items.add(ModItems.RAW_LEAD_BLOCK.get());
        items.add(ModItems.CAST_IRON_BLOCK.get());
        items.add(ModItems.TIN_BLOCK.get());
        items.add(ModItems.LEAD_BLOCK.get());
        items.add(ModItems.CAST_IRON_CASING.get());
        items.add(ModItems.RIVETED_CAST_IRON_PLATE.get());
        items.add(ModItems.RIVETED_CAST_IRON_PLATE_STAIRS.get());
        items.add(ModItems.RIVETED_CAST_IRON_PLATE_SLAB.get());
        items.add(ModItems.RIVETED_CAST_IRON_PLATE_WALL.get());
        items.add(ModItems.CAST_IRON_GRATE.get());
        items.add(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
        items.add(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
        items.add(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get());
        items.add(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get());
        items.add(ModItems.FORGED_GLASS.get());
        items.add(ModItems.STEAM_LANTERN.get());
        items.add(ModItems.FORGED_PILLAR.get());
        items.add(ModItems.EMBER_GRATE.get());
        items.add(ModItems.GILDED_FORGE_TILES.get());
        items.add(ModItems.GILDED_FORGE_TILES_STAIRS.get());
        items.add(ModItems.GILDED_FORGE_TILES_SLAB.get());
        items.add(ModItems.BRASS_SCONCE.get());
        items.add(ModItems.STEAM_VENT_GRATE.get());
        items.add(ModItems.CARVED_DWARVEN_KEYSTONE.get());
        items.add(ModItems.WATER_INTAKE.get());
        items.add(ModItems.CAST_IRON_FLUID_PIPE.get());
        items.add(ModItems.CAST_IRON_ITEM_PIPE.get());
        items.add(ModItems.COPPER_VALVE.get());
        items.add(ModItems.PRESSURE_GAUGE.get());
        items.add(ModItems.PRESSURE_REGULATOR.get());
        items.add(ModItems.PRESSURE_DRUM.get());
        items.add(ModItems.SAFETY_RELIEF_VALVE.get());
        items.add(ModItems.MAGMA_BOILER.get());
        items.add(ModItems.WASTE_HEAT_BOILER.get());
        items.add(ModItems.STEAM_CHARGING_STAND.get());
        items.add(ModItems.SIDE_PORT.get());
        items.add(ModItems.BRONZE_FLUID_PIPE.get());
        items.add(ModItems.BRONZE_ITEM_PIPE.get());
        items.add(ModItems.ITEM_FILTER.get());
        items.add(ModItems.FLUID_FILTER.get());
        items.add(ModItems.STEAM_CRAFTER.get());
        items.add(ModItems.STEAM_BREAKER.get());
        items.add(ModItems.FLUID_BOTTLER.get());
        items.add(ModItems.STEAM_SCAVENGER_DOCK.get());
        items.add(ModItems.STEAM_HARVESTER_DOCK.get());
        items.add(ModItems.STEAM_DRONE_PORT.get());
        return items;
    }

    @Override
    protected void generate() {
        add(ModBlocks.TIN_ORE.get(), block -> createOreDrop(ModBlocks.TIN_ORE.get(), ModItems.RAW_TIN.get()));
        add(ModBlocks.DEEPSLATE_TIN_ORE.get(),
                block -> createOreDrop(ModBlocks.DEEPSLATE_TIN_ORE.get(), ModItems.RAW_TIN.get()));
        add(ModBlocks.LEAD_ORE.get(), block -> createOreDrop(ModBlocks.LEAD_ORE.get(), ModItems.RAW_LEAD.get()));
        add(ModBlocks.DEEPSLATE_LEAD_ORE.get(),
                block -> createOreDrop(ModBlocks.DEEPSLATE_LEAD_ORE.get(), ModItems.RAW_LEAD.get()));

        add(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get(),
                block -> createSlabItemTable(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get()));
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get(),
                block -> createSlabItemTable(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get()));
        add(ModBlocks.GILDED_FORGE_TILES_SLAB.get(),
                block -> createSlabItemTable(ModBlocks.GILDED_FORGE_TILES_SLAB.get()));

        dropSelf(ModBlocks.RAW_TIN_BLOCK.get());
        dropSelf(ModBlocks.RAW_LEAD_BLOCK.get());
        dropSelf(ModBlocks.CAST_IRON_BLOCK.get());
        dropSelf(ModBlocks.TIN_BLOCK.get());
        dropSelf(ModBlocks.LEAD_BLOCK.get());
        dropSelf(ModBlocks.CAST_IRON_CASING.get());
        dropSelf(ModBlocks.RIVETED_CAST_IRON_PLATE.get());
        dropSelf(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get());
        dropSelf(ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get());
        dropSelf(ModBlocks.CAST_IRON_GRATE.get());
        dropSelf(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
        dropSelf(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
        dropSelf(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get());
        dropSelf(ModBlocks.GRAND_SMOKESTACK.get());
        dropSelf(ModBlocks.FORGED_GLASS.get());
        dropSelf(ModBlocks.STEAM_LANTERN.get());
        dropSelf(ModBlocks.FORGED_PILLAR.get());
        dropSelf(ModBlocks.EMBER_GRATE.get());
        dropSelf(ModBlocks.GILDED_FORGE_TILES.get());
        dropSelf(ModBlocks.GILDED_FORGE_TILES_STAIRS.get());
        dropSelf(ModBlocks.BRASS_SCONCE.get());
        dropSelf(ModBlocks.STEAM_VENT_GRATE.get());
        dropSelf(ModBlocks.CARVED_DWARVEN_KEYSTONE.get());
        dropSelf(ModBlocks.WATER_INTAKE.get());
        dropSelf(ModBlocks.CAST_IRON_FLUID_PIPE.get());
        dropSelf(ModBlocks.CAST_IRON_ITEM_PIPE.get());
        dropSelf(ModBlocks.COPPER_VALVE.get());
        dropSelf(ModBlocks.PRESSURE_GAUGE.get());
        dropSelf(ModBlocks.PRESSURE_REGULATOR.get());
        dropSelf(ModBlocks.PRESSURE_DRUM.get());
        dropSelf(ModBlocks.SAFETY_RELIEF_VALVE.get());
        dropSelf(ModBlocks.STEAM_BOILER.get());
        dropSelf(ModBlocks.STEAM_CRUSHER.get());
        dropSelf(ModBlocks.STEAM_FURNACE.get());
        dropSelf(ModBlocks.STEAM_ROLLER.get());
        dropSelf(ModBlocks.ANCHOR_CORE.get());
        dropSelf(ModBlocks.SUBTERRANEAN_RELAY.get());
        dropSelf(ModBlocks.GREAT_FORGE_PRESS.get());
        dropSelf(ModBlocks.HEAVY_BLAST_DOOR.get());
        dropSelf(ModBlocks.COPPER_BELLOWS.get());
        dropSelf(ModBlocks.BRONZE_BLOCK.get());
        dropSelf(ModBlocks.BRONZE_CASING.get());
        dropSelf(ModBlocks.CINDER_GOLD_BLOCK.get());
        dropSelf(ModBlocks.CRUCIBLE_MELTER.get());
        dropSelf(ModBlocks.ALLOY_MIXER.get());
        dropSelf(ModBlocks.CASTING_STAMPER.get());
        dropSelf(ModBlocks.MOLTEN_TROUGH.get());
        dropSelf(ModBlocks.MOLTEN_SPOUT.get());
        dropSelf(ModBlocks.ORE_WASHER.get());
        dropSelf(ModBlocks.STEAM_SAW.get());
        dropSelf(ModBlocks.STEAM_PUMP.get());
        dropSelf(ModBlocks.MAGMA_BOILER.get());
        dropSelf(ModBlocks.WASTE_HEAT_BOILER.get());
        dropSelf(ModBlocks.STEAM_CHARGING_STAND.get());
        dropSelf(ModBlocks.SIDE_PORT.get());
        dropSelf(ModBlocks.BRONZE_FLUID_PIPE.get());
        dropSelf(ModBlocks.BRONZE_ITEM_PIPE.get());
        dropSelf(ModBlocks.ITEM_FILTER.get());
        dropSelf(ModBlocks.FLUID_FILTER.get());
        dropSelf(ModBlocks.STEAM_WHISTLE.get());
        dropSelf(ModBlocks.COPPER_PIPE_NOZZLE.get());
        dropSelf(ModBlocks.TANTALUM_BLOCK.get());
        dropSelf(ModBlocks.TANTALUM_CASING.get());
        dropSelf(ModBlocks.PALLADIUM_BLOCK.get());
        dropSelf(ModBlocks.MOLTANIUM_BLOCK.get());
        dropSelf(ModBlocks.MOLTANIUM_TILES.get());
        dropSelf(ModBlocks.MOLTANIUM_TILES_STAIRS.get());
        dropSelf(ModBlocks.MOLTANIUM_TILES_SLAB.get());
        dropSelf(ModBlocks.MOLTANIUM_CORE_PILLAR.get());
        dropSelf(ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get());
        dropSelf(ModBlocks.HIGH_PRESSURE_BOILER_VENT.get());
        // Placeholder cells drop their original block via HpBoilerPartBlock.onRemove.
        add(ModBlocks.HP_BOILER_PART.get(), noDrop());
        dropSelf(ModBlocks.DISTILLATION_ALEMBIC.get());
        dropSelf(ModBlocks.STEAM_DIGESTER.get());
        dropSelf(ModBlocks.QUENCHING_BATH.get());
        dropSelf(ModBlocks.COOLING_JACKET.get());
        dropSelf(ModBlocks.SUBTERRANEAN_BORE.get());
        dropSelf(ModBlocks.CINDER_GOLD_FLUID_PIPE.get());
        dropSelf(ModBlocks.MAGMA_CORE_CONTROLLER.get());
        // Molten fluid blocks use noLootTable() and need no generated table.
        // Machine parts drop nothing (the controller drops the machine).
        add(ModBlocks.MACHINE_PART.get(), block -> LootTable.lootTable());
        // Blast door proxies drop nothing (the controller drops the door).
        add(ModBlocks.BLAST_DOOR_PART.get(), block -> LootTable.lootTable());
        // Tank & crate drops are spawned by the block itself (preserving fluid/inventory data).
        add(ModBlocks.CAST_IRON_TANK.get(), block -> LootTable.lootTable());
        add(ModBlocks.LARGE_BRONZE_TANK.get(), block -> LootTable.lootTable());
        add(ModBlocks.CAST_IRON_CRATE.get(), block -> LootTable.lootTable());
        add(ModBlocks.BRONZE_CRATE.get(), block -> LootTable.lootTable());
        dropSelf(ModBlocks.LARGE_BRONZE_VAULT.get());
        dropSelf(ModBlocks.STEAM_CRAFTER.get());
        dropSelf(ModBlocks.STEAM_BREAKER.get());
        dropSelf(ModBlocks.STEAM_PLACER.get());
        dropSelf(ModBlocks.FLUID_BOTTLER.get());
        dropSelf(ModBlocks.SLAG_DRAIN.get());
        dropSelf(ModBlocks.STEAM_SCAVENGER_DOCK.get());
        dropSelf(ModBlocks.STEAM_HARVESTER_DOCK.get());
        dropSelf(ModBlocks.STEAM_DRONE_PORT.get());
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(holder -> (Block) holder.get()).toList();
    }
}
