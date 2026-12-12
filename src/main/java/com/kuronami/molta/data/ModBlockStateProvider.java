package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.PipeVisual;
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
import net.neoforged.neoforge.client.model.generators.ModelBuilder;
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

        var tankSingle = buildTankModel("cast_iron_tank", true, true, true);
        var tankTop = buildTankModel("cast_iron_tank_top", true, false, true);
        var tankMiddle = buildTankModel("cast_iron_tank_middle", false, false, true);
        var tankBottom = buildTankModel("cast_iron_tank_bottom", false, true, true);
        var tankSingleClosed = buildTankModel("cast_iron_tank_closed", true, true, false);
        var tankTopClosed = buildTankModel("cast_iron_tank_top_closed", true, false, false);
        var tankMiddleClosed = buildTankModel("cast_iron_tank_middle_closed", false, false, false);
        var tankBottomClosed = buildTankModel("cast_iron_tank_bottom_closed", false, true, false);
        getVariantBuilder(ModBlocks.CAST_IRON_TANK.get())
                .forAllStates(state -> {
                    boolean win = state.getValue(CastIronTankBlock.WINDOW);
                    boolean top = state.getValue(CastIronTankBlock.TOP);
                    boolean bot = state.getValue(CastIronTankBlock.BOTTOM);
                    ModelFile model;
                    if (top && bot) {
                        model = win ? tankSingle : tankSingleClosed;
                    } else if (top) {
                        model = win ? tankTop : tankTopClosed;
                    } else if (bot) {
                        model = win ? tankBottom : tankBottomClosed;
                    } else {
                        model = win ? tankMiddle : tankMiddleClosed;
                    }
                    return ConfiguredModel.builder().modelFile(model).build();
                });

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
                modBlockTex("cast_iron_fluid_pipe"), modBlockTex("cast_iron_fluid_pipe_flange"),
                modBlockTex("cast_iron_fluid_pipe_extract"));
        pipeBlock(ModBlocks.CAST_IRON_ITEM_PIPE.get(), "cast_iron_item_pipe",
                modBlockTex("cast_iron_item_pipe"), modBlockTex("cast_iron_item_pipe_flange"),
                modBlockTex("cast_iron_item_pipe_extract"));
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
                modBlockTex("bronze_fluid_pipe"), modBlockTex("bronze_fluid_pipe_flange"),
                modBlockTex("bronze_fluid_pipe_extract"));
        pipeBlock(ModBlocks.BRONZE_ITEM_PIPE.get(), "bronze_item_pipe",
                modBlockTex("bronze_item_pipe"), modBlockTex("bronze_item_pipe_flange"),
                modBlockTex("bronze_item_pipe_extract"));
        pipeBlock(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), "cinder_gold_fluid_pipe",
                modBlockTex("cinder_gold_fluid_pipe"), modBlockTex("cinder_gold_fluid_pipe_flange"),
                modBlockTex("cinder_gold_fluid_pipe_extract"));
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

    /**
     * Create-style 1:1 texel-density pipe:
     * - Straight runs: unbroken [4..12] x [0..16] cylinder (exact 8x16 texels, zero dividers)
     * - Elbows / tees / crosses / dead-ends: 1px proud [3..13] bolted forged fitting (10x10 texels)
     *   plus flush [13..16] x [4..12] arms connecting seamlessly into neighbouring straight runs
     * - EXTRACT faces: proud [3..13] x 2px collared flange with distinct copper/verdigris accent
     */
    private void pipeBlock(Block block, String name, ResourceLocation barrelTexture,
            ResourceLocation fittingTexture, ResourceLocation extractTexture) {
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);

        // 1. Unbroken 1:1 texel-density straight runs (zero block-boundary seams).
        var straightX = straightTubeModel(name + "_straight_x", barrelTexture, Direction.Axis.X);
        var straightY = straightTubeModel(name + "_straight_y", barrelTexture, Direction.Axis.Y);
        var straightZ = straightTubeModel(name + "_straight_z", barrelTexture, Direction.Axis.Z);
        builder.part().modelFile(straightX).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_X).end();
        builder.part().modelFile(straightY).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_Y).end();
        builder.part().modelFile(straightZ).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_Z).end();

        // 2. Proud [3..13] bolted forged fitting cube at corners, tees, crosses, and ends.
        var jointFitting = models().withExistingParent(name + "_joint",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", barrelTexture)
                .texture("fitting", fittingTexture);
        jointFitting.element().from(3, 3, 3).to(13, 13, 13)
                .allFaces((dir, face) -> face.texture("#fitting").uvs(3, 3, 13, 13));
        builder.part().modelFile(jointFitting).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.JOINT).end();

        // 3. Flush [13..16] x [4..12] arms emerging from the proud joint fitting + extract collars.
        for (Direction dir : Direction.values()) {
            var arm = seamlessArmModel(name + "_arm_" + dir.getSerializedName(), barrelTexture, dir);
            builder.part().modelFile(arm).addModel()
                    .condition(AbstractPipeBlock.SHAPE, PipeVisual.JOINT)
                    .condition(AbstractPipeBlock.property(dir), PipeConnection.NORMAL, PipeConnection.EXTRACT).end();

            var extractCollar = extractCollarModel(name + "_extract_collar_" + dir.getSerializedName(),
                    barrelTexture, extractTexture, dir);
            builder.part().modelFile(extractCollar).addModel()
                    .condition(AbstractPipeBlock.property(dir), PipeConnection.EXTRACT).end();
        }
    }

    private ModelFile straightTubeModel(String modelName, ResourceLocation barrelTexture, Direction.Axis axis) {
        var model = models().withExistingParent(modelName,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", barrelTexture)
                .texture("barrel", barrelTexture);
        switch (axis) {
            case X -> {
                var el = model.element().from(0, 4, 4).to(16, 12, 12);
                el.face(Direction.NORTH).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
                el.face(Direction.SOUTH).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
                el.face(Direction.UP).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
                el.face(Direction.DOWN).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
            }
            case Z -> {
                var el = model.element().from(4, 4, 0).to(12, 12, 16);
                el.face(Direction.EAST).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
                el.face(Direction.WEST).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
                el.face(Direction.UP).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.DOWN).texture("#barrel").uvs(4, 0, 12, 16).end();
            }
            case Y -> {
                var el = model.element().from(4, 0, 4).to(12, 16, 12);
                el.face(Direction.NORTH).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.SOUTH).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.EAST).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.WEST).texture("#barrel").uvs(4, 0, 12, 16).end();
            }
        }
        return model;
    }

    private ModelFile seamlessArmModel(String modelName, ResourceLocation barrelTexture, Direction dir) {
        float[] from = shaftFrom(dir);
        float[] to = shaftTo(dir);
        var model = models().withExistingParent(modelName,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", barrelTexture)
                .texture("barrel", barrelTexture);
        var el = model.element().from(from[0], from[1], from[2]).to(to[0], to[1], to[2]);
        for (Direction faceDir : Direction.values()) {
            if (faceDir == dir || faceDir == dir.getOpposite()) {
                continue;
            }
            var fb = el.face(faceDir).texture("#barrel").uvs(4, 0, 12, 3);
            boolean rotate90 = (dir.getAxis() == Direction.Axis.X)
                    || (dir.getAxis() == Direction.Axis.Z && faceDir.getAxis() == Direction.Axis.X);
            if (rotate90) {
                fb.rotation(ModelBuilder.FaceRotation.CLOCKWISE_90);
            }
            fb.end();
        }
        return model;
    }

    private ModelFile extractCollarModel(String modelName, ResourceLocation particleTexture,
            ResourceLocation extractTexture, Direction dir) {
        float[] flangeFrom = flangeFrom(dir);
        float[] flangeTo = flangeTo(dir);
        var model = models().withExistingParent(modelName,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", particleTexture)
                .texture("flange", extractTexture);
        var el = model.element()
                .from(flangeFrom[0], flangeFrom[1], flangeFrom[2]).to(flangeTo[0], flangeTo[1], flangeTo[2]);
        for (Direction faceDir : Direction.values()) {
            if (faceDir.getAxis() == dir.getAxis()) {
                el.face(faceDir).texture("#flange").uvs(3, 3, 13, 13).end();
            } else {
                var fb = el.face(faceDir).texture("#flange").uvs(0, 3, 2, 13);
                if (dir.getAxis() == Direction.Axis.Y
                        || (dir.getAxis() == Direction.Axis.Z && faceDir.getAxis() == Direction.Axis.Y)) {
                    fb.rotation(ModelBuilder.FaceRotation.CLOCKWISE_90);
                }
                fb.end();
            }
        }
        return model;
    }

    /**
     * Forged cast-iron multiblock tank with stepped 3D depth:
     * - Heavy beveled crown (y=13..16 on top blocks) & copper-ported base (y=0..4 on bottom blocks)
     * - 2x2 vertical cast-iron corner piers
     * - Recessed (0.5px inset) continuous glass panes with ice-blue bevel & stepped corner gussets
     */
    private ModelFile buildTankModel(String modelName, boolean hasTop, boolean hasBottom, boolean windowed) {
        String glassTexName = (hasTop && hasBottom) ? "cast_iron_tank_glass_single"
                : hasTop ? "cast_iron_tank_glass_top"
                : hasBottom ? "cast_iron_tank_glass_bottom"
                : "cast_iron_tank_glass_middle";
        var model = models().withExistingParent(modelName,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", modBlockTex("cast_iron_tank_side"))
                .texture("frame", modBlockTex("cast_iron_tank_side"))
                .texture("base", modBlockTex("cast_iron_tank_base"))
                .texture("top", modBlockTex("cast_iron_tank_top"))
                .texture("pane", modBlockTex(windowed ? glassTexName : "cast_iron_tank_side_closed"));
        if (windowed) {
            model.renderType("cutout");
        }
        int yMin = hasBottom ? 4 : 0;
        int yMax = hasTop ? 13 : 16;

        if (hasTop) {
            var crown = model.element().from(0, 13, 0).to(16, 16, 16);
            crown.face(Direction.UP).texture("#top").uvs(0, 0, 16, 16).end();
            crown.face(Direction.DOWN).texture("#frame").uvs(0, 0, 16, 16).end();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                crown.face(d).texture("#frame").uvs(0, 0, 16, 3).end();
            }
        }
        if (hasBottom) {
            var base = model.element().from(0, 0, 0).to(16, 4, 16);
            base.face(Direction.DOWN).texture("#top").uvs(0, 0, 16, 16).end();
            base.face(Direction.UP).texture("#frame").uvs(0, 0, 16, 16).end();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                base.face(d).texture("#base").uvs(0, 12, 16, 16).end();
            }
        }

        // 4 sturdy 2x2 cast-iron corner piers (exact 1:1 UV)
        int[][] corners = {{0, 0}, {14, 0}, {0, 14}, {14, 14}};
        for (int[] c : corners) {
            var pier = model.element().from(c[0], yMin, c[1]).to(c[0] + 2, yMax, c[1] + 2);
            int v0 = 16 - yMax;
            int v1 = 16 - yMin;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                pier.face(d).texture("#frame").uvs(0, v0, 2, v1).end();
            }
            if (!hasTop) {
                pier.face(Direction.UP).texture("#frame").uvs(0, 0, 2, 2).end();
            }
            if (!hasBottom) {
                pier.face(Direction.DOWN).texture("#frame").uvs(0, 0, 2, 2).end();
            }
        }

        // 4 recessed wall panes (0.5px inset inside the corner piers; zero coplanar overlap!)
        int v0 = 16 - yMax;
        int v1 = 16 - yMin;
        var northPane = model.element().from(2, yMin, 0.5F).to(14, yMax, 1.0F);
        northPane.face(Direction.NORTH).texture("#pane").uvs(2, v0, 14, v1).end();
        northPane.face(Direction.SOUTH).texture("#pane").uvs(2, v0, 14, v1).end();

        var southPane = model.element().from(2, yMin, 15.0F).to(14, yMax, 15.5F);
        southPane.face(Direction.SOUTH).texture("#pane").uvs(2, v0, 14, v1).end();
        southPane.face(Direction.NORTH).texture("#pane").uvs(2, v0, 14, v1).end();

        var westPane = model.element().from(0.5F, yMin, 2).to(1.0F, yMax, 14);
        westPane.face(Direction.WEST).texture("#pane").uvs(2, v0, 14, v1).end();
        westPane.face(Direction.EAST).texture("#pane").uvs(2, v0, 14, v1).end();

        var eastPane = model.element().from(15.0F, yMin, 2).to(15.5F, yMax, 14);
        eastPane.face(Direction.EAST).texture("#pane").uvs(2, v0, 14, v1).end();
        eastPane.face(Direction.WEST).texture("#pane").uvs(2, v0, 14, v1).end();

        return model;
    }

    private static float[] shaftFrom(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {4.0F, 4.0F, 0.0F};
            case SOUTH -> new float[] {4.0F, 4.0F, 13.0F};
            case WEST -> new float[] {0.0F, 4.0F, 4.0F};
            case EAST -> new float[] {13.0F, 4.0F, 4.0F};
            case DOWN -> new float[] {4.0F, 0.0F, 4.0F};
            case UP -> new float[] {4.0F, 13.0F, 4.0F};
        };
    }

    private static float[] shaftTo(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {12.0F, 12.0F, 3.0F};
            case SOUTH -> new float[] {12.0F, 12.0F, 16.0F};
            case WEST -> new float[] {3.0F, 12.0F, 12.0F};
            case EAST -> new float[] {16.0F, 12.0F, 12.0F};
            case DOWN -> new float[] {12.0F, 3.0F, 12.0F};
            case UP -> new float[] {12.0F, 16.0F, 12.0F};
        };
    }

    private static float[] flangeFrom(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {3.0F, 3.0F, 0.0F};
            case SOUTH -> new float[] {3.0F, 3.0F, 14.0F};
            case WEST -> new float[] {0.0F, 3.0F, 3.0F};
            case EAST -> new float[] {14.0F, 3.0F, 3.0F};
            case DOWN -> new float[] {3.0F, 0.0F, 3.0F};
            case UP -> new float[] {3.0F, 14.0F, 3.0F};
        };
    }

    private static float[] flangeTo(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {13.0F, 13.0F, 2.0F};
            case SOUTH -> new float[] {13.0F, 13.0F, 16.0F};
            case WEST -> new float[] {2.0F, 13.0F, 13.0F};
            case EAST -> new float[] {16.0F, 13.0F, 13.0F};
            case DOWN -> new float[] {13.0F, 2.0F, 13.0F};
            case UP -> new float[] {13.0F, 16.0F, 13.0F};
        };
    }
}
