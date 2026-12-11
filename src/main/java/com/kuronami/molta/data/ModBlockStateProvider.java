package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronFluidPipeBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.CamoPistonPanelBlock;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import com.kuronami.molta.registry.block.SteamLiftCallButtonBlock;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.Set;

public class ModBlockStateProvider extends BlockStateProvider {
    public ModBlockStateProvider(PackOutput output, String modid, ExistingFileHelper existingFileHelper) {
        super(output, modid, existingFileHelper);
    }

    private static ResourceLocation modBlockTex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/" + name);
    }

    /** Empty elementless model for GeckoLib-rendered blocks: particle texture only. */
    private ModelFile emptyMachineModel(String name) {
        return models().getBuilder(name).texture("particle", modBlockTex("cast_iron_casing"));
    }

    @Override
    protected void registerStatesAndModels() {
        simpleBlock(ModBlocks.TIN_ORE.get());
        simpleBlock(ModBlocks.DEEPSLATE_TIN_ORE.get());
        simpleBlock(ModBlocks.LEAD_ORE.get());
        simpleBlock(ModBlocks.DEEPSLATE_LEAD_ORE.get());
        simpleBlock(ModBlocks.RAW_TIN_BLOCK.get());
        simpleBlock(ModBlocks.RAW_LEAD_BLOCK.get());
        simpleBlock(ModBlocks.CAST_IRON_BLOCK.get());
        simpleBlock(ModBlocks.TIN_BLOCK.get());
        simpleBlock(ModBlocks.LEAD_BLOCK.get());
        simpleBlock(ModBlocks.CAST_IRON_CASING.get());
        simpleBlock(ModBlocks.BRONZE_BLOCK.get());
        simpleBlock(ModBlocks.BRONZE_CASING.get());
        simpleBlock(ModBlocks.CINDER_GOLD_BLOCK.get());
        simpleBlock(ModBlocks.TEMPERED_BLACKSTEEL_BLOCK.get());
        simpleBlock(ModBlocks.BLACKSTEEL_CASING.get());
        for (String distilled : ModFluids.DISTILLED) {
            var distilledModel = models().getBuilder(distilled + "_block")
                    .texture("particle", modBlockTex("distilled_fluid_still"));
            simpleBlock(ModBlocks.distilledBlock(distilled).get(), distilledModel);
        }
        for (String metal : ModBlocks.METALS) {
            var fluidModel = models().getBuilder("molten_" + metal + "_block")
                    .texture("particle", modBlockTex("molten_metal_still"));
            simpleBlock(ModBlocks.moltenBlock(metal).get(), fluidModel);
        }
        simpleBlock(ModBlocks.RIVETED_CAST_IRON_PLATE.get());

        var grateModel = models().cubeAll("cast_iron_grate", modBlockTex("cast_iron_grate")).renderType("cutout");
        simpleBlock(ModBlocks.CAST_IRON_GRATE.get(), grateModel);

        var glassModel = models().cubeAll("forged_glass", modBlockTex("forged_glass")).renderType("cutout");
        simpleBlock(ModBlocks.FORGED_GLASS.get(), glassModel);

        stairsBlock(ModBlocks.RIVETED_CAST_IRON_PLATE_STAIRS.get(), modBlockTex("riveted_cast_iron_plate"));
        slabBlock(ModBlocks.RIVETED_CAST_IRON_PLATE_SLAB.get(), modBlockTex("riveted_cast_iron_plate"),
                modBlockTex("riveted_cast_iron_plate"));
        wallBlock(ModBlocks.RIVETED_CAST_IRON_PLATE_WALL.get(), modBlockTex("riveted_cast_iron_plate"));
        models().wallInventory("riveted_cast_iron_plate_wall_inventory", modBlockTex("riveted_cast_iron_plate"));

        simpleBlock(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
        stairsBlock(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get(),
                modBlockTex("copper_trimmed_deepslate_bricks"));
        slabBlock(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get(),
                modBlockTex("copper_trimmed_deepslate_bricks"), modBlockTex("copper_trimmed_deepslate_bricks"));
        wallBlock(ModBlocks.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get(),
                modBlockTex("copper_trimmed_deepslate_bricks"));
        models().wallInventory("copper_trimmed_deepslate_bricks_wall_inventory",
                modBlockTex("copper_trimmed_deepslate_bricks"));

        var chimneyModel = models().cubeColumn("decorative_chimney",
                modBlockTex("decorative_chimney_side"), modBlockTex("decorative_chimney_top"));
        simpleBlock(ModBlocks.DECORATIVE_CHIMNEY.get(), chimneyModel);

        var lanternTexture = modBlockTex("steam_lantern");
        var lanternModel = models().withExistingParent("steam_lantern",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/template_lantern"))
                .texture("lantern", lanternTexture);
        var hangingLanternModel = models().withExistingParent("steam_lantern_hanging",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/template_hanging_lantern"))
                .texture("lantern", lanternTexture);
        getVariantBuilder(ModBlocks.STEAM_LANTERN.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(state.getValue(LanternBlock.HANGING) ? hangingLanternModel : lanternModel)
                        .build());

        var intakeModel = models().cubeColumn("water_intake",
                modBlockTex("water_intake_side"), modBlockTex("water_intake_top"));
        simpleBlock(ModBlocks.WATER_INTAKE.get(), intakeModel);

        var valveModel = models().getBuilder("copper_valve")
                .renderType("cutout")
                .texture("particle", modBlockTex("cast_iron_fluid_pipe"))
                .texture("pipe", modBlockTex("cast_iron_fluid_pipe"))
                .texture("wheel", modBlockTex("copper_valve"))
                .element().from(5, 5, 0).to(11, 11, 16)
                .allFaces((dir, fb) -> fb.texture("#pipe")).end()
                .element().from(4, 11, 4).to(12, 13, 12)
                .allFaces((dir, fb) -> fb.texture("#wheel")).end();
        getVariantBuilder(ModBlocks.COPPER_VALVE.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(valveModel)
                        .rotationY((int) state.getValue(CopperValveBlock.FACING).toYRot())
                        .build());

        var gaugeModel = models().getBuilder("pressure_gauge")
                .renderType("cutout")
                .texture("particle", modBlockTex("cast_iron_fluid_pipe"))
                .texture("pipe", modBlockTex("cast_iron_fluid_pipe"))
                .texture("dial", modBlockTex("pressure_gauge"))
                .element().from(5, 0, 5).to(11, 5, 11)
                .allFaces((dir, fb) -> fb.texture("#pipe")).end()
                .element().from(4, 5, 6).to(12, 13, 10)
                .allFaces((dir, fb) -> fb.texture("#dial")).end();
        getVariantBuilder(ModBlocks.PRESSURE_GAUGE.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(gaugeModel)
                        .rotationY((int) state.getValue(PressureGaugeBlock.FACING).toYRot())
                        .build());

        var tankWindowModel = models().cubeColumn("cast_iron_tank",
                        modBlockTex("cast_iron_tank_side"), modBlockTex("cast_iron_tank_top"))
                .renderType("cutout");
        var tankClosedModel = models().cubeColumn("cast_iron_tank_closed",
                        modBlockTex("cast_iron_tank_side_closed"), modBlockTex("cast_iron_tank_top"))
                .renderType("cutout");
        getVariantBuilder(ModBlocks.CAST_IRON_TANK.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(state.getValue(CastIronTankBlock.WINDOW) ? tankWindowModel : tankClosedModel)
                        .build());

        simpleBlock(ModBlocks.STEAM_BOILER.get(), emptyMachineModel("steam_boiler"));
        simpleBlock(ModBlocks.STEAM_CRUSHER.get(), emptyMachineModel("steam_crusher"));
        simpleBlock(ModBlocks.STEAM_FURNACE.get(), emptyMachineModel("steam_furnace"));
        simpleBlock(ModBlocks.STEAM_ROLLER.get(), emptyMachineModel("steam_roller"));
        simpleBlock(ModBlocks.ANCHOR_CORE.get(), emptyMachineModel("anchor_core"));
        simpleBlock(ModBlocks.SUBTERRANEAN_RELAY.get(), emptyMachineModel("subterranean_relay"));
        simpleBlock(ModBlocks.GREAT_FORGE_PRESS.get(), emptyMachineModel("great_forge_press"));
        simpleBlock(ModBlocks.HEAVY_BLAST_DOOR.get(), emptyMachineModel("heavy_blast_door"));
        simpleBlock(ModBlocks.MACHINE_PART.get(), emptyMachineModel("machine_part"));
        simpleBlock(ModBlocks.BLAST_DOOR_PART.get(), emptyMachineModel("blast_door_part"));
        simpleBlock(ModBlocks.COPPER_BELLOWS.get(), emptyMachineModel("copper_bellows"));
        simpleBlock(ModBlocks.GAUGE_DIAL.get(), emptyMachineModel("gauge_dial"));
        simpleBlock(ModBlocks.CRUCIBLE_MELTER.get(), emptyMachineModel("crucible_melter"));
        simpleBlock(ModBlocks.ALLOY_MIXER.get(), emptyMachineModel("alloy_mixer"));
        simpleBlock(ModBlocks.CASTING_STAMPER.get(), emptyMachineModel("casting_stamper"));
        simpleBlock(ModBlocks.STEAM_ASSEMBLER.get(), emptyMachineModel("steam_assembler"));
        simpleBlock(ModBlocks.ORE_WASHER.get(), emptyMachineModel("ore_washer"));
        simpleBlock(ModBlocks.STEAM_SAW.get(), emptyMachineModel("steam_saw"));
        simpleBlock(ModBlocks.STEAM_PUMP.get(), emptyMachineModel("steam_pump"));

        pipeBlock(ModBlocks.CAST_IRON_FLUID_PIPE.get(), "cast_iron_fluid_pipe",
                modBlockTex("cast_iron_fluid_pipe"), modBlockTex("cast_iron_fluid_pipe_extract"),
                modBlockTex("cast_iron_fluid_pipe_flange"), modBlockTex("cast_iron_fluid_pipe_window"));
        pipeBlock(ModBlocks.CAST_IRON_ITEM_PIPE.get(), "cast_iron_item_pipe",
                modBlockTex("cast_iron_item_pipe"), modBlockTex("cast_iron_item_pipe_extract"),
                modBlockTex("cast_iron_item_pipe_flange"), null);
        simpleBlock(ModBlocks.MAGMA_BOILER.get(), emptyMachineModel("magma_boiler"));
        simpleBlock(ModBlocks.WASTE_HEAT_BOILER.get(), emptyMachineModel("waste_heat_boiler"));
        simpleBlock(ModBlocks.STEAM_CHARGING_STAND.get(), emptyMachineModel("steam_charging_stand"));
        simpleBlock(ModBlocks.AUXILIARY_BURNER.get(), emptyMachineModel("auxiliary_burner"));
        simpleBlock(ModBlocks.SIDE_PORT.get(), emptyMachineModel("side_port"));
        simpleBlock(ModBlocks.STEAM_LIFT_CONTROLLER.get(), emptyMachineModel("steam_lift_controller"));
        simpleBlock(ModBlocks.STEAM_WHISTLE.get(), emptyMachineModel("steam_whistle"));
        simpleBlock(ModBlocks.COPPER_PIPE_NOZZLE.get(), emptyMachineModel("copper_pipe_nozzle"));
        simpleBlock(ModBlocks.DISTILLATION_ALEMBIC.get(), emptyMachineModel("distillation_alembic"));
        simpleBlock(ModBlocks.QUENCHING_BATH.get(), emptyMachineModel("quenching_bath"));
        simpleBlock(ModBlocks.METAL_CRYSTAL_GROWER.get(), emptyMachineModel("metal_crystal_grower"));
        simpleBlock(ModBlocks.COOLING_JACKET.get(), emptyMachineModel("cooling_jacket"));
        simpleBlock(ModBlocks.SUBTERRANEAN_BORE.get(), emptyMachineModel("subterranean_bore"));
        simpleBlock(ModBlocks.STEAM_DYNAMO.get(), emptyMachineModel("steam_dynamo"));
        var vaultModel = models().cubeAll("cast_iron_vault", modBlockTex("cast_iron_vault"));
        simpleBlock(ModBlocks.CAST_IRON_VAULT.get(), vaultModel);
        var hpControllerModel = models().cubeAll("high_pressure_boiler_controller",
                modBlockTex("high_pressure_boiler_controller"));
        getVariantBuilder(ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(hpControllerModel)
                        .rotationY((int) state.getValue(
                                com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock.FACING).toYRot())
                        .build());
        var hpVentModel = models().cubeAll("high_pressure_boiler_vent",
                modBlockTex("high_pressure_boiler_vent"));
        getVariantBuilder(ModBlocks.HIGH_PRESSURE_BOILER_VENT.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(hpVentModel)
                        .rotationY((int) state.getValue(
                                com.kuronami.molta.registry.block.HighPressureBoilerVentBlock.FACING).toYRot())
                        .build());
        var coreControllerModel = models().cubeAll("magma_core_controller",
                modBlockTex("magma_core_controller"));
        getVariantBuilder(ModBlocks.MAGMA_CORE_CONTROLLER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(coreControllerModel)
                        .rotationY((int) state.getValue(
                                com.kuronami.molta.registry.block.MagmaCoreControllerBlock.FACING).toYRot())
                        .build());
        for (String portName : java.util.List.of("magma_core_steam_port", "magma_core_fluid_port", "magma_core_forge_port")) {
            var portModel = models().cubeAll(portName, modBlockTex(portName));
            var portBlock = switch (portName) {
                case "magma_core_steam_port" -> ModBlocks.MAGMA_CORE_STEAM_PORT.get();
                case "magma_core_fluid_port" -> ModBlocks.MAGMA_CORE_FLUID_PORT.get();
                default -> ModBlocks.MAGMA_CORE_FORGE_PORT.get();
            };
            getVariantBuilder(portBlock)
                    .forAllStates(state -> ConfiguredModel.builder()
                            .modelFile(portModel)
                            .rotationY((int) state.getValue(
                                    com.kuronami.molta.registry.block.MagmaCorePortBlock.FACING).toYRot())
                            .build());
        }
        for (String cellName : java.util.List.of("core_rod", "core_reflector", "core_heat_pipe",
                "core_exchanger", "core_coolant_duct", "core_catalyst_injector")) {
            var cellModel = models().cubeAll(cellName, modBlockTex(cellName));
            var cellBlock = switch (cellName) {
                case "core_rod" -> ModBlocks.CORE_ROD.get();
                case "core_reflector" -> ModBlocks.CORE_REFLECTOR.get();
                case "core_heat_pipe" -> ModBlocks.CORE_HEAT_PIPE.get();
                case "core_exchanger" -> ModBlocks.CORE_EXCHANGER.get();
                case "core_coolant_duct" -> ModBlocks.CORE_COOLANT_DUCT.get();
                default -> ModBlocks.CORE_CATALYST_INJECTOR.get();
            };
            simpleBlock(cellBlock, cellModel);
        }
        var coreAlloyBlockModel = models().cubeAll("core_alloy_block", modBlockTex("core_alloy_block"));
        simpleBlock(ModBlocks.CORE_ALLOY_BLOCK.get(), coreAlloyBlockModel);

        var railModel = models().getBuilder("steam_lift_rail")
                .renderType("cutout")
                .texture("particle", modBlockTex("steam_lift_rail"))
                .texture("rail", modBlockTex("steam_lift_rail"))
                .element().from(6, 0, 6).to(10, 16, 10)
                .allFaces((dir, fb) -> fb.texture("#rail")).end();
        simpleBlock(ModBlocks.STEAM_LIFT_RAIL.get(), railModel);

        var callButtonModel = models().cubeAll("steam_lift_call_button",
                modBlockTex("steam_lift_call_button"));
        getVariantBuilder(ModBlocks.STEAM_LIFT_CALL_BUTTON.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(callButtonModel)
                        .rotationY((int) state.getValue(SteamLiftCallButtonBlock.FACING).toYRot())
                        .build());

        var camoExtendedModel = models().cubeAll("camo_piston_panel",
                modBlockTex("camo_piston_panel"));
        var camoRetractedModel = models().getBuilder("camo_piston_panel_retracted")
                .texture("particle", modBlockTex("camo_piston_panel"));
        getVariantBuilder(ModBlocks.CAMO_PISTON_PANEL.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(state.getValue(CamoPistonPanelBlock.RETRACTED)
                                ? camoRetractedModel : camoExtendedModel)
                        .build());
        pipeBlock(ModBlocks.BRONZE_FLUID_PIPE.get(), "bronze_fluid_pipe",
                modBlockTex("bronze_fluid_pipe"), modBlockTex("bronze_fluid_pipe_extract"),
                modBlockTex("bronze_fluid_pipe_flange"), modBlockTex("bronze_fluid_pipe_window"));
        pipeBlock(ModBlocks.BRONZE_ITEM_PIPE.get(), "bronze_item_pipe",
                modBlockTex("bronze_item_pipe"), modBlockTex("bronze_item_pipe_extract"),
                modBlockTex("bronze_item_pipe_flange"), null);
        pipeBlock(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), "cinder_gold_fluid_pipe",
                modBlockTex("cinder_gold_fluid_pipe"), modBlockTex("cinder_gold_fluid_pipe_extract"),
                modBlockTex("cinder_gold_fluid_pipe_flange"), modBlockTex("cinder_gold_fluid_pipe_window"));
        var itemFilterModel = models().cubeAll("item_filter", modBlockTex("item_filter"));
        getVariantBuilder(ModBlocks.ITEM_FILTER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(itemFilterModel)
                        .rotationY((int) state.getValue(ItemFilterBlock.FACING).toYRot())
                        .build());
        var fluidFilterModel = models().cubeAll("fluid_filter", modBlockTex("fluid_filter"));
        getVariantBuilder(ModBlocks.FLUID_FILTER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(fluidFilterModel)
                        .rotationY((int) state.getValue(FluidFilterBlock.FACING).toYRot())
                        .build());
    }

    private void pipeBlock(Block block, String name, ResourceLocation normalTexture,
            ResourceLocation extractTexture, ResourceLocation flangeTexture,
            ResourceLocation windowTexture) {
        var coreModel = models().withExistingParent(name + "_core",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", normalTexture)
                .texture("pipe", normalTexture);
        coreModel.element()
                .from(4, 4, 4).to(12, 12, 12)
                .allFaces((dir, face) -> face.texture("#pipe").uvs(0, 0, 16, 16));

        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);
        if (windowTexture != null) {
            var windowCoreModel = models().withExistingParent(name + "_window_core",
                            ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                    .renderType("cutout")
                    .texture("particle", normalTexture)
                    .texture("pipe", windowTexture);
            windowCoreModel.element()
                    .from(4, 4, 4).to(12, 12, 12)
                    .allFaces((dir, face) -> face.texture("#pipe").uvs(0, 0, 16, 16));
            builder.part().modelFile(windowCoreModel).addModel()
                    .condition(CastIronFluidPipeBlock.WINDOWED, true).end();
            builder.part().modelFile(coreModel).addModel()
                    .condition(CastIronFluidPipeBlock.WINDOWED, false).end();
        } else {
            builder.part().modelFile(coreModel).addModel().end();
        }
        for (Direction dir : Direction.values()) {
            var normalArm = armModel(name + "_arm_" + dir.getSerializedName(), normalTexture,
                    flangeTexture, dir);
            var extractArm = armModel(name + "_arm_extract_" + dir.getSerializedName(), normalTexture,
                    extractTexture, dir);
            builder.part().modelFile(normalArm).addModel()
                    .condition(AbstractPipeBlock.property(dir), PipeConnection.NORMAL).end();
            builder.part().modelFile(extractArm).addModel()
                    .condition(AbstractPipeBlock.property(dir), PipeConnection.EXTRACT).end();
        }
    }

    private ModelFile armModel(String modelName, ResourceLocation shaftTexture,
            ResourceLocation flangeTexture, Direction dir) {
        float[] shaftFrom = shaftFrom(dir);
        float[] shaftTo = shaftTo(dir);
        float[] flangeFrom = flangeFrom(dir);
        float[] flangeTo = flangeTo(dir);
        var model = models().withExistingParent(modelName,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", shaftTexture)
                .texture("pipe", shaftTexture)
                .texture("flange", flangeTexture);
        model.element()
                .from(shaftFrom[0], shaftFrom[1], shaftFrom[2]).to(shaftTo[0], shaftTo[1], shaftTo[2])
                .allFacesExcept((faceDir, face) -> face.texture("#pipe"), Set.of(dir.getOpposite()));
        model.element()
                .from(flangeFrom[0], flangeFrom[1], flangeFrom[2]).to(flangeTo[0], flangeTo[1], flangeTo[2])
                .allFaces((faceDir, face) -> face.texture("#flange"));
        return model;
    }

    private static float[] shaftFrom(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {4.2F, 4.2F, 0.02F};
            case SOUTH -> new float[] {4.2F, 4.2F, 12.0F};
            case WEST -> new float[] {0.02F, 4.2F, 4.2F};
            case EAST -> new float[] {12.0F, 4.2F, 4.2F};
            case DOWN -> new float[] {4.2F, 0.02F, 4.2F};
            case UP -> new float[] {4.2F, 12.0F, 4.2F};
        };
    }

    private static float[] shaftTo(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {11.8F, 11.8F, 4.0F};
            case SOUTH -> new float[] {11.8F, 11.8F, 15.98F};
            case WEST -> new float[] {4.0F, 11.8F, 11.8F};
            case EAST -> new float[] {15.98F, 11.8F, 11.8F};
            case DOWN -> new float[] {11.8F, 4.0F, 11.8F};
            case UP -> new float[] {11.8F, 15.98F, 11.8F};
        };
    }

    private static float[] flangeFrom(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {3.25F, 3.25F, 0.0F};
            case SOUTH -> new float[] {3.25F, 3.25F, 14.5F};
            case WEST -> new float[] {0.0F, 3.25F, 3.25F};
            case EAST -> new float[] {14.5F, 3.25F, 3.25F};
            case DOWN -> new float[] {3.25F, 0.0F, 3.25F};
            case UP -> new float[] {3.25F, 14.5F, 3.25F};
        };
    }

    private static float[] flangeTo(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {12.75F, 12.75F, 1.5F};
            case SOUTH -> new float[] {12.75F, 12.75F, 16.0F};
            case WEST -> new float[] {1.5F, 12.75F, 12.75F};
            case EAST -> new float[] {16.0F, 12.75F, 12.75F};
            case DOWN -> new float[] {12.75F, 1.5F, 12.75F};
            case UP -> new float[] {12.75F, 16.0F, 12.75F};
        };
    }
}
