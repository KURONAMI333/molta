package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.client.renderer.block.model.BlockModel;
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
        simpleBlockItem(ModBlocks.TEMPERED_BLACKSTEEL_BLOCK.get());
        simpleBlockItem(ModBlocks.BLACKSTEEL_CASING.get());
        simpleBlockItem(ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get());
        simpleBlockItem(ModBlocks.HIGH_PRESSURE_BOILER_VENT.get());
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
        simpleBlockItem(ModBlocks.FORGED_PILLAR.get());
        simpleBlockItem(ModBlocks.EMBER_GRATE.get());
        simpleBlockItem(ModBlocks.GILDED_FORGE_TILES.get());
        simpleBlockItem(ModBlocks.GILDED_FORGE_TILES_STAIRS.get());
        simpleBlockItem(ModBlocks.GILDED_FORGE_TILES_SLAB.get());
        simpleBlockItem(ModBlocks.BRASS_SCONCE.get());
        simpleBlockItem(ModBlocks.STEAM_VENT_GRATE.get());
        simpleBlockItem(ModBlocks.CARVED_DWARVEN_KEYSTONE.get());
        simpleBlockItem(ModBlocks.FORGED_GLASS.get());

        withExistingParent("steam_lantern",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(Molta.MODID, "item/steam_lantern"));

        simpleBlockItem(ModBlocks.WATER_INTAKE.get());
        pipeItem("cast_iron_fluid_pipe");
        pipeItem("cast_iron_item_pipe");
        withExistingParent("copper_valve", ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/copper_valve_open"));
        simpleBlockItem(ModBlocks.PRESSURE_GAUGE.get());
        withExistingParent("pressure_regulator", ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/pressure_regulator"));
        simpleBlockItem(ModBlocks.STEAM_CONDENSER.get());
        withExistingParent("cast_iron_tank",
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/cast_iron_tank_item"));
        geoMachineItem("steam_boiler", 0.84F);
        geoMachineItem("steam_crusher", 0.72F);
        geoMachineItem("steam_furnace", 0.72F);
        geoMachineItem("steam_roller", 0.72F);
        geoMachineItem("heavy_blast_door", 0.72F);
        geoMachineItem("copper_bellows", 0.66F);
        geoMachineItem("gauge_dial", 0.66F);
        geoMachineItem("crucible_melter", 0.84F);
        geoMachineItem("alloy_mixer", 0.72F);
        geoMachineItem("casting_stamper", 0.84F);
        geoMachineItem("steam_assembler", 0.66F);
        geoMachineItem("ore_washer", 0.72F);
        geoMachineItem("steam_saw", 0.72F);
        geoMachineItem("steam_pump", 0.84F);
        geoMachineItem("magma_boiler", 0.72F);
        geoMachineItem("waste_heat_boiler", 0.66F);
        geoMachineItem("steam_charging_stand", 0.66F);
        geoMachineItem("auxiliary_burner", 0.66F);
        geoMachineItem("side_port", 0.66F);
        geoMachineItem("steam_lift_controller", 0.66F);
        geoMachineItem("steam_whistle", 0.66F);
        geoMachineItem("copper_pipe_nozzle", 0.66F);
        geoMachineItem("distillation_alembic", 0.72F);
        geoMachineItem("quenching_bath", 0.72F);
        geoMachineItem("metal_crystal_grower", 0.84F);
        geoMachineItem("cooling_jacket", 0.66F);
        geoMachineItem("subterranean_bore", 0.66F);
        geoMachineItem("steam_dynamo", 0.72F);
        geoMachineItem("anchor_core", 0.66F);
        geoMachineItem("subterranean_relay", 0.72F);
        geoMachineItem("great_forge_press", 0.66F);
        geoMachineItem("pressure_drum", 0.66F);
        geoMachineItem("safety_relief_valve", 0.72F);
        simpleBlockItem(ModBlocks.CAST_IRON_VAULT.get());
        simpleBlockItem(ModBlocks.STEAM_LIFT_RAIL.get());
        simpleBlockItem(ModBlocks.STEAM_LIFT_CALL_BUTTON.get());
        simpleBlockItem(ModBlocks.CAMO_PISTON_PANEL.get());
        pipeItem("bronze_fluid_pipe");
        pipeItem("bronze_item_pipe");
        pipeItem("cinder_gold_fluid_pipe");
        simpleBlockItem(ModBlocks.ITEM_FILTER.get());
        simpleBlockItem(ModBlocks.FLUID_FILTER.get());

        basicItem(ModItems.STEAM_BUCKET.get());
        basicItem(ModItems.SUPERHEATED_STEAM_BUCKET.get());
        basicItem(ModItems.EXHAUST_STEAM_BUCKET.get());
        basicItem(ModItems.CONDENSATE_WATER_BUCKET.get());
        basicItem(ModItems.HOT_STEEL_INGOT.get());
        basicItem(ModItems.TEMPERED_BLACKSTEEL_INGOT.get());
        basicItem(ModItems.QUENCHED_PILE_HEAD.get());
        basicItem(ModItems.QUENCHED_ARMOR_PLATE.get());
        basicItem(ModItems.QUENCHED_DRILL_BIT.get());
        basicItem(ModItems.TEMPERED_BLACKSTEEL_NUGGET.get());
        basicItem(ModItems.TEMPERED_BLACKSTEEL_PLATE.get());
        basicItem(ModItems.TEMPERED_BLACKSTEEL_GEAR.get());
        basicItem(ModItems.CORE_ALLOY_INGOT.get());
        basicItem(ModItems.CORE_ALLOY_PLATE.get());
        simpleBlockItem(ModBlocks.CORE_ALLOY_BLOCK.get());
        simpleBlockItem(ModBlocks.MAGMA_CORE_CONTROLLER.get());
        simpleBlockItem(ModBlocks.MAGMA_CORE_STEAM_PORT.get());
        simpleBlockItem(ModBlocks.MAGMA_CORE_FLUID_PORT.get());
        simpleBlockItem(ModBlocks.MAGMA_CORE_FORGE_PORT.get());
        simpleBlockItem(ModBlocks.CORE_ROD.get());
        simpleBlockItem(ModBlocks.CORE_REFLECTOR.get());
        simpleBlockItem(ModBlocks.CORE_HEAT_PIPE.get());
        simpleBlockItem(ModBlocks.CORE_EXCHANGER.get());
        simpleBlockItem(ModBlocks.CORE_COOLANT_DUCT.get());
        simpleBlockItem(ModBlocks.CORE_CATALYST_INJECTOR.get());
        for (String distilled : com.kuronami.molta.registry.ModFluids.DISTILLED) {
            basicItem(ModItems.distilledBucket(distilled).get());
        }
        basicItem(ModItems.STEAM_BACKTANK.get());
        basicItem(ModItems.STEAM_BUGGY.get());
        basicItem(ModItems.STEAM_AUTOMATON_CORE.get());
        basicItem(ModItems.AUTOMATON_STOKER_SHOVEL.get());
        basicItem(ModItems.AUTOMATON_PORTER_HARNESS.get());
        basicItem(ModItems.AUTOMATON_DRILL_ARM.get());
        basicItem(ModItems.AUTOMATON_BRASS_BUCKLER.get());
        basicItem(ModItems.DWARVEN_GOGGLES_HELMET.get());
        basicItem(ModItems.DWARVEN_GREAVES.get());
        basicItem(ModItems.DWARVEN_BOOTS.get());
        basicItem(ModItems.OVERPRESSURE_GOGGLES_HELMET.get());
        basicItem(ModItems.OVERPRESSURE_CHESTPLATE.get());
        basicItem(ModItems.OVERPRESSURE_LEGGINGS.get());
        basicItem(ModItems.OVERPRESSURE_BOOTS.get());
        basicItem(ModItems.CORE_AUTOMATON_UPGRADE.get());
        handheldItem(ModItems.STEAM_GRAPPLE.get());
        handheldItem(ModItems.HIGH_PRESSURE_GRAPPLE.get());
        handheldItem(ModItems.HANDHELD_NOZZLE.get());
        handheldItem(ModItems.SEISMIC_SONAR_HAMMER.get());
        handheldItem(ModItems.STEAM_PILE_HAMMER.get());

        basicItem(ModItems.ENGINEERS_MANUAL.get());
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
        basicItem(ModItems.PARALLEL_CHAMBER.get());
        basicItem(ModItems.BUGGY_SUPERCHARGER.get());
        basicItem(ModItems.BUGGY_DRILL_MODULE.get());
        basicItem(ModItems.BUGGY_TANK_MODULE.get());
        basicItem(ModItems.BUGGY_SONAR_TOWER.get());
        basicItem(ModItems.BRONZE_INGOT.get());
        basicItem(ModItems.BRONZE_NUGGET.get());
        basicItem(ModItems.BRONZE_DUST.get());
        basicItem(ModItems.BRONZE_PLATE.get());
        basicItem(ModItems.BRONZE_GEAR.get());
        basicItem(ModItems.PRECISION_REGULATOR.get());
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
    private void geoMachineItem(String name, float guiScale) {
        var builder = getBuilder(name)
                .parent(new ModelFile.UncheckedModelFile("minecraft:builtin/entity"))
                .guiLight(BlockModel.GuiLight.FRONT);
        builder.transforms().transform(ItemDisplayContext.GUI)
                .rotation(30F, 140F, 0F).translation(0F, 0F, 0F).scale(guiScale).end();
        builder.transforms().transform(ItemDisplayContext.GROUND)
                .rotation(0F, 0F, 0F).translation(0F, 3F, 0F).scale(0.25F, 0.25F, 0.25F).end();
        builder.transforms().transform(ItemDisplayContext.FIXED)
                .rotation(0F, 180F, 0F).translation(0F, 0F, 0F).scale(0.50F, 0.50F, 0.50F).end();
        builder.transforms().transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                .rotation(75F, 45F, 0F).translation(0F, 2.5F, 0F).scale(0.375F, 0.375F, 0.375F).end();
        builder.transforms().transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                .rotation(75F, 45F, 0F).translation(0F, 2.5F, 0F).scale(0.375F, 0.375F, 0.375F).end();
        builder.transforms().transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                .rotation(0F, 135F, 0F).scale(0.40F, 0.40F, 0.40F).end();
        builder.transforms().transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                .rotation(0F, 135F, 0F).scale(0.40F, 0.40F, 0.40F).end();
    }

    /** Create-style 1:1 texel-density pipe item model: [4..12] barrel with [3..13] hollow-bore end flanges. */
    private void pipeItem(String name) {
        boolean isFluid = name.endsWith("_fluid_pipe");
        var barrel = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/" + name);
        var rim = ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                "block/" + (isFluid ? name + "_tube" : name + "_extract"));
        var builder = withExistingParent(name,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", barrel)
                .texture("barrel", barrel)
                .texture("rim", rim);
        // Center barrel (strictly between the two end flanges -> zero z-fighting)
        var body = builder.element().from(4, 4, 2).to(12, 12, 14);
        body.face(net.minecraft.core.Direction.EAST).texture("#barrel").uvs(4, 2, 12, 14)
                .rotation(net.neoforged.neoforge.client.model.generators.ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        body.face(net.minecraft.core.Direction.WEST).texture("#barrel").uvs(4, 2, 12, 14)
                .rotation(net.neoforged.neoforge.client.model.generators.ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        body.face(net.minecraft.core.Direction.UP).texture("#barrel").uvs(4, 2, 12, 14).end();
        body.face(net.minecraft.core.Direction.DOWN).texture("#barrel").uvs(4, 2, 12, 14).end();
        // Front & back proud [3..13] flanges with hollow dark bore
        for (int z0 : new int[] {0, 14}) {
            var flange = builder.element().from(3, 3, z0).to(13, 13, z0 + 2);
            flange.face(net.minecraft.core.Direction.NORTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(net.minecraft.core.Direction.SOUTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(net.minecraft.core.Direction.EAST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(net.minecraft.core.Direction.WEST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(net.minecraft.core.Direction.UP).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(net.neoforged.neoforge.client.model.generators.ModelBuilder.FaceRotation.CLOCKWISE_90).end();
            flange.face(net.minecraft.core.Direction.DOWN).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(net.neoforged.neoforge.client.model.generators.ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        }
    }
}
