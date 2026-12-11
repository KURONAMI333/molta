package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModLanguageProviderEn extends LanguageProvider {
    public ModLanguageProviderEn(PackOutput output, String modid, String locale) {
        super(output, modid, locale);
    }

    @Override
    protected void addTranslations() {
        add("itemGroup.molta.main", "Molta");
        add("subtitles.molta.hammer_strike", "Hammer strikes");
        add("subtitles.molta.valve_turn", "Valve turns");
        add("subtitles.molta.steam_puff", "Steam puffs");
        add("subtitles.molta.boiler_burn_loop", "Boiler burns");
        add("subtitles.molta.steam_machine_loop", "Steam machine works");
        add("subtitles.molta.blast_door_slide", "Blast door slides");
        add("message.molta.machine_placement_blocked", "No room to place here");
        add("fluid.molta.steam", "Steam");

        add(ModItems.SMITHING_HAMMER.get(), "Smithing Hammer");
        add(ModItems.RAW_TIN.get(), "Raw Tin");
        add(ModItems.RAW_LEAD.get(), "Raw Lead");
        add(ModItems.CAST_IRON_INGOT.get(), "Cast Iron Ingot");
        add(ModItems.TIN_INGOT.get(), "Tin Ingot");
        add(ModItems.LEAD_INGOT.get(), "Lead Ingot");
        add(ModItems.CAST_IRON_NUGGET.get(), "Cast Iron Nugget");
        add(ModItems.TIN_NUGGET.get(), "Tin Nugget");
        add(ModItems.LEAD_NUGGET.get(), "Lead Nugget");
        add(ModItems.COPPER_NUGGET.get(), "Copper Nugget");
        add(ModItems.CAST_IRON_DUST.get(), "Cast Iron Dust");
        add(ModItems.TIN_DUST.get(), "Tin Dust");
        add(ModItems.LEAD_DUST.get(), "Lead Dust");
        add(ModItems.IRON_DUST.get(), "Iron Dust");
        add(ModItems.COPPER_DUST.get(), "Copper Dust");
        add(ModItems.GOLD_DUST.get(), "Gold Dust");
        add(ModItems.COAL_DUST.get(), "Coal Dust");
        add(ModItems.CAST_IRON_PLATE.get(), "Cast Iron Plate");
        add(ModItems.TIN_PLATE.get(), "Tin Plate");
        add(ModItems.LEAD_PLATE.get(), "Lead Plate");
        add(ModItems.IRON_PLATE.get(), "Iron Plate");
        add(ModItems.COPPER_PLATE.get(), "Copper Plate");
        add(ModItems.GOLD_PLATE.get(), "Gold Plate");
        add(ModItems.CAST_IRON_GEAR.get(), "Cast Iron Gear");
        add(ModItems.TIN_GEAR.get(), "Tin Gear");
        add(ModItems.LEAD_GEAR.get(), "Lead Gear");
        add(ModItems.IRON_GEAR.get(), "Iron Gear");
        add(ModItems.COPPER_GEAR.get(), "Copper Gear");
        add(ModItems.STEAM_BUCKET.get(), "Steam Bucket");
        add(ModItems.STEAM_SAVER_VALVE.get(), "Steam Saver Valve");
        add(ModItems.AUTO_EJECT_GEAR.get(), "Auto Eject Gear");

        add(ModBlocks.TIN_ORE.get(), "Tin Ore");
        add(ModBlocks.DEEPSLATE_TIN_ORE.get(), "Deepslate Tin Ore");
        add(ModBlocks.LEAD_ORE.get(), "Lead Ore");
        add(ModBlocks.DEEPSLATE_LEAD_ORE.get(), "Deepslate Lead Ore");
        add(ModBlocks.RAW_TIN_BLOCK.get(), "Block of Raw Tin");
        add(ModBlocks.RAW_LEAD_BLOCK.get(), "Block of Raw Lead");
        add(ModBlocks.CAST_IRON_BLOCK.get(), "Block of Cast Iron");
        add(ModBlocks.TIN_BLOCK.get(), "Block of Tin");
        add(ModBlocks.LEAD_BLOCK.get(), "Block of Lead");
        add(ModBlocks.CAST_IRON_CASING.get(), "Cast Iron Casing");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE.get(), "Riveted Cast Iron Plate");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get(), "Riveted Cast Iron Plate Stairs");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get(), "Riveted Cast Iron Plate Slab");
        add(ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get(), "Riveted Cast Iron Plate Wall");
        add(ModBlocks.CAST_IRON_GRATE.get(), "Cast Iron Grate");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get(), "Copper-Trimmed Deepslate Bricks");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get(), "Copper-Trimmed Deepslate Bricks Stairs");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get(), "Copper-Trimmed Deepslate Bricks Slab");
        add(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get(), "Copper-Trimmed Deepslate Bricks Wall");
        add(ModBlocks.DECORATIVE_CHIMNEY.get(), "Decorative Chimney");
        add(ModBlocks.FORGED_GLASS.get(), "Forged Glass");
        add(ModBlocks.STEAM_LANTERN.get(), "Steam Lantern");
        add(ModBlocks.WATER_INTAKE.get(), "Water Intake");
        add(ModBlocks.CAST_IRON_FLUID_PIPE.get(), "Cast Iron Fluid Pipe");
        add(ModBlocks.CAST_IRON_ITEM_PIPE.get(), "Cast Iron Item Pipe");
        add(ModBlocks.COPPER_VALVE.get(), "Copper Valve");
        add(ModBlocks.PRESSURE_GAUGE.get(), "Pressure Gauge");
        add(ModBlocks.CAST_IRON_TANK.get(), "Cast Iron Tank");
        add(ModBlocks.STEAM_BOILER.get(), "Steam Boiler");
        add(ModBlocks.STEAM_CRUSHER.get(), "Steam Crusher");
        add(ModBlocks.STEAM_FURNACE.get(), "Steam Furnace");
        add(ModBlocks.STEAM_ROLLER.get(), "Steam Roller");
        add(ModBlocks.HEAVY_BLAST_DOOR.get(), "Heavy Blast Door");
        add(ModBlocks.MACHINE_PART.get(), "Steam Machine");
        add(ModBlocks.BLAST_DOOR_PART.get(), "Heavy Blast Door");
        add(ModBlocks.COPPER_BELLOWS.get(), "Copper Bellows");
        add(ModBlocks.GAUGE_DIAL.get(), "Gauge Dial");

        add("jei.molta.crushing", "Crushing");
        add("jei.molta.steam_smelting", "Steam Smelting");
        add("jei.molta.rolling", "Rolling");

        add("config.jade.plugin_molta", "Molta");
        add("config.jade.plugin_molta.title", "Molta");
        add("tooltip.molta.water", "Water: %s / %s");
        add("tooltip.molta.steam", "Steam: %s / %s");
        add("tooltip.molta.bellows", "Bellows: %s");
        add("tooltip.molta.progress", "Progress: %s");
        add("tooltip.molta.size", "Size: %s x %s");
        add("tooltip.molta.fluid", "Fluid: %s / %s");
        add("tooltip.molta.door", "%s / %s");
        add("tooltip.molta.open", "Open");
        add("tooltip.molta.closed", "Closed");
        add("tooltip.molta.auto", "Auto");
        add("tooltip.molta.manual", "Manual");

        add("advancements.molta.root.title", "Molta");
        add("advancements.molta.root.description", "Cast iron and steam");
        add("advancements.molta.cast_iron.title", "Cast Iron Ingot");
        add("advancements.molta.cast_iron.description", "Iron and coal");
        add("advancements.molta.tin_and_lead.title", "Tin and Lead");
        add("advancements.molta.tin_and_lead.description", "Raw tin and raw lead");
        add("advancements.molta.water_and_pipes.title", "Water Intake");
        add("advancements.molta.water_and_pipes.description", "Water and pipes");
        add("advancements.molta.variable_tank.title", "Cast Iron Tank");
        add("advancements.molta.variable_tank.description", "Variable tank");
        add("advancements.molta.first_boiler.title", "Steam Boiler");
        add("advancements.molta.first_boiler.description", "First steam");
        add("advancements.molta.steam_crusher.title", "Steam Crusher");
        add("advancements.molta.steam_crusher.description", "Crushing");
        add("advancements.molta.steam_furnace.title", "Steam Furnace");
        add("advancements.molta.steam_furnace.description", "Steam smelting");
        add("advancements.molta.steam_roller.title", "Steam Roller");
        add("advancements.molta.steam_roller.description", "Rolling");
        add("advancements.molta.heavy_blast_door.title", "Heavy Blast Door");
        add("advancements.molta.heavy_blast_door.description", "Blast door");
    }
}
