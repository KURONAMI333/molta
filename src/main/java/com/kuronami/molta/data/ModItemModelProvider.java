package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModItemModelProvider extends ItemModelProvider {
    public ModItemModelProvider(PackOutput output, String modid, ExistingFileHelper existingFileHelper) {
        super(output, modid, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        simpleBlockItem(ModBlocks.TIN_ORE.get());
        simpleBlockItem(ModBlocks.DEEPSLATE_TIN_ORE.get());
        simpleBlockItem(ModBlocks.LEAD_ORE.get());
        simpleBlockItem(ModBlocks.DEEPSLATE_LEAD_ORE.get());
        simpleBlockItem(ModBlocks.RAW_TIN_BLOCK.get());
        simpleBlockItem(ModBlocks.RAW_LEAD_BLOCK.get());
        simpleBlockItem(ModBlocks.CAST_IRON_BLOCK.get());
        simpleBlockItem(ModBlocks.TIN_BLOCK.get());
        simpleBlockItem(ModBlocks.LEAD_BLOCK.get());
        simpleBlockItem(ModBlocks.CAST_IRON_CASING.get());
        simpleBlockItem(ModBlocks.BRONZE_BLOCK.get());
        simpleBlockItem(ModBlocks.BRONZE_CASING.get());
        simpleBlockItem(ModBlocks.CINDER_GOLD_BLOCK.get());
        simpleBlockItem(ModBlocks.RIVETED_CAST_IRON_PLATE.get());
        simpleBlockItem(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get());
        simpleBlockItem(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get());
        withExistingParent("riveted_cast_iron_plate_wall",
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/riveted_cast_iron_plate_wall_inventory"));
        simpleBlockItem(ModBlocks.CAST_IRON_GRATE.get());
        simpleBlockItem(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
        simpleBlockItem(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
        simpleBlockItem(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get());
        withExistingParent("copper_trimmed_deepslate_bricks_wall",
                ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                        "block/copper_trimmed_deepslate_bricks_wall_inventory"));
        simpleBlockItem(ModBlocks.DECORATIVE_CHIMNEY.get());
        simpleBlockItem(ModBlocks.FORGED_GLASS.get());

        withExistingParent("steam_lantern",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(Molta.MODID, "item/steam_lantern"));

        simpleBlockItem(ModBlocks.WATER_INTAKE.get());
        withExistingParent("cast_iron_fluid_pipe",
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/cast_iron_fluid_pipe_core"));
        withExistingParent("cast_iron_item_pipe",
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/cast_iron_item_pipe_core"));
        simpleBlockItem(ModBlocks.COPPER_VALVE.get());
        simpleBlockItem(ModBlocks.PRESSURE_GAUGE.get());
        simpleBlockItem(ModBlocks.CAST_IRON_TANK.get());
        geoMachineItem("steam_boiler", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_crusher", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_furnace", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_roller", 0.42F, -2.5F, -1F, 0F);
        geoMachineItem("heavy_blast_door", 0.26F, 0F, -3.5F, 0F);
        geoMachineItem("copper_bellows", 0.65F, 0F, 0F, 0F);
        geoMachineItem("gauge_dial", 0.65F, 0F, 0F, 0F);
        geoMachineItem("crucible_melter", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("alloy_mixer", 0.26F, 0F, -2.0F, 0F);
        geoMachineItem("casting_stamper", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_assembler", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("ore_washer", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_saw", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_pump", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("magma_boiler", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("waste_heat_boiler", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_charging_stand", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("auxiliary_burner", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("side_port", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_lift_controller", 0.42F, 0F, -2.5F, 0F);
        geoMachineItem("steam_whistle", 0.65F, 0F, 0F, 0F);
        simpleBlockItem(ModBlocks.STEAM_LIFT_RAIL.get());
        simpleBlockItem(ModBlocks.STEAM_LIFT_CALL_BUTTON.get());
        simpleBlockItem(ModBlocks.CAMO_PISTON_PANEL.get());
        withExistingParent("bronze_fluid_pipe",
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/bronze_fluid_pipe_core"));
        withExistingParent("bronze_item_pipe",
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/bronze_item_pipe_core"));
        simpleBlockItem(ModBlocks.ITEM_FILTER.get());
        simpleBlockItem(ModBlocks.FLUID_FILTER.get());

        basicItem(ModItems.STEAM_BUCKET.get());
        basicItem(ModItems.STEAM_BACKTANK.get());
        basicItem(ModItems.STEAM_BUGGY.get());
        basicItem(ModItems.DWARVEN_GOGGLES_HELMET.get());
        basicItem(ModItems.DWARVEN_GREAVES.get());
        basicItem(ModItems.DWARVEN_BOOTS.get());
        handheldItem(ModItems.STEAM_GRAPPLE.get());
        handheldItem(ModItems.SEISMIC_SONAR_HAMMER.get());

        handheldItem(ModItems.SMITHING_HAMMER.get());

        basicItem(ModItems.RAW_TIN.get());
        basicItem(ModItems.RAW_LEAD.get());
        basicItem(ModItems.CAST_IRON_INGOT.get());
        basicItem(ModItems.TIN_INGOT.get());
        basicItem(ModItems.LEAD_INGOT.get());
        basicItem(ModItems.CAST_IRON_NUGGET.get());
        basicItem(ModItems.TIN_NUGGET.get());
        basicItem(ModItems.LEAD_NUGGET.get());
        basicItem(ModItems.COPPER_NUGGET.get());
        basicItem(ModItems.CAST_IRON_DUST.get());
        basicItem(ModItems.TIN_DUST.get());
        basicItem(ModItems.LEAD_DUST.get());
        basicItem(ModItems.IRON_DUST.get());
        basicItem(ModItems.COPPER_DUST.get());
        basicItem(ModItems.GOLD_DUST.get());
        basicItem(ModItems.COAL_DUST.get());
        basicItem(ModItems.WASHED_IRON_DUST.get());
        basicItem(ModItems.WASHED_COPPER_DUST.get());
        basicItem(ModItems.WASHED_GOLD_DUST.get());
        basicItem(ModItems.WASHED_TIN_DUST.get());
        basicItem(ModItems.WASHED_LEAD_DUST.get());
        basicItem(ModItems.SAWDUST.get());
        basicItem(ModItems.CAST_IRON_PLATE.get());
        basicItem(ModItems.TIN_PLATE.get());
        basicItem(ModItems.LEAD_PLATE.get());
        basicItem(ModItems.IRON_PLATE.get());
        basicItem(ModItems.COPPER_PLATE.get());
        basicItem(ModItems.GOLD_PLATE.get());
        basicItem(ModItems.CAST_IRON_GEAR.get());
        basicItem(ModItems.TIN_GEAR.get());
        basicItem(ModItems.LEAD_GEAR.get());
        basicItem(ModItems.IRON_GEAR.get());
        basicItem(ModItems.COPPER_GEAR.get());
        basicItem(ModItems.STEAM_SAVER_VALVE.get());
        basicItem(ModItems.AUTO_EJECT_GEAR.get());
        basicItem(ModItems.BYPRODUCT_SIEVE.get());
        basicItem(ModItems.OVERPRESSURE_CORE.get());
        basicItem(ModItems.BRONZE_INGOT.get());
        basicItem(ModItems.BRONZE_NUGGET.get());
        basicItem(ModItems.BRONZE_DUST.get());
        basicItem(ModItems.BRONZE_PLATE.get());
        basicItem(ModItems.BRONZE_GEAR.get());
        basicItem(ModItems.CINDER_GOLD_INGOT.get());
        basicItem(ModItems.CINDER_GOLD_NUGGET.get());
        basicItem(ModItems.CINDER_GOLD_DUST.get());
        basicItem(ModItems.CINDER_GOLD_PLATE.get());
        basicItem(ModItems.CINDER_GOLD_GEAR.get());
        basicItem(ModItems.INGOT_CAST.get());
        basicItem(ModItems.PLATE_CAST.get());
        basicItem(ModItems.GEAR_CAST.get());
        basicItem(ModItems.ROD_CAST.get());
        basicItem(ModItems.NUGGET_CAST.get());
        for (String metal : ModBlocks.METALS) {
            basicItem(ModItems.moltenBucket(metal).get());
        }
    }

    /** builtin/entity item model for a GeckoLib machine, with the GUI display transform. */
    private void geoMachineItem(String name, float guiScale, float guiX, float guiY, float guiZ) {
        var builder = getBuilder(name)
                .parent(new ModelFile.UncheckedModelFile("minecraft:builtin/entity"));
        builder.transforms().transform(ItemDisplayContext.GUI)
                .scale(guiScale).translation(guiX, guiY, guiZ).end();
        builder.transforms().transform(ItemDisplayContext.GROUND)
                .scale(0.25f, 0.25f, 0.25f).translation(0f, 3f, 0f).end();
        float handScale = Math.min(guiScale, 0.5F);
        builder.transforms().transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).scale(handScale).end();
        builder.transforms().transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND).scale(handScale).end();
        builder.transforms().transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).scale(handScale).end();
        builder.transforms().transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND).scale(handScale).end();
    }
}
