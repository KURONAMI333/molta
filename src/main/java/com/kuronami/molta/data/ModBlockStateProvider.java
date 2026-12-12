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

        buildOrnateTankMultipart();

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
     * Ornate forged cast-iron & aged-copper multiblock tank (ref_02 + sculptural stepped crown & feet):
     * - Top: stepped forged crown, raised copper trim bands, proud 4-corner lug clamps, stepped lid & verdigris hatch
     * - Bottom: 4 standalone cast-iron feet with copper shoes (arched under-clearance), copper molding & 3D copper drain ports
     * - Body: 2px-recessed seamless glass (horizontal & vertical), forged pillars with copper flutes,
     *   3D corner arch gussets, and proud copper joint rings on vertical seams
     */
    private void buildOrnateTankMultipart() {
        MultiPartBlockStateBuilder builder = getMultipartBuilder(ModBlocks.CAST_IRON_TANK.get());

        // --- TOP PARTS (TOP=true) ---
        var topCore = tankPartBase("cast_iron_tank_top_core");
        box(topCore, 3, 12.75F, 3, 13, 14.5F, 13, "#frame");
        var topCoreCap = topCore.element().from(3, 14.5F, 3).to(13, 15.5F, 13);
        topCoreCap.face(Direction.UP).texture("#top").uvs(3, 3, 13, 13).end();
        builder.part().modelFile(topCore).addModel()
                .condition(CastIronTankBlock.TOP, true).end();

        var topBoss = tankPartBase("cast_iron_tank_top_boss");
        var bossEl = topBoss.element().from(4.0F, 15.5F, 4.0F).to(12.0F, 16.5F, 12.0F);
        bossEl.face(Direction.UP).texture("#top").uvs(4, 4, 12, 12).end();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            bossEl.face(d).texture("#copper").uvs(4, 0, 12, 2).end();
        }
        builder.part().modelFile(topBoss).addModel()
                .condition(CastIronTankBlock.TOP, true)
                .condition(CastIronTankBlock.NORTH, false)
                .condition(CastIronTankBlock.SOUTH, false)
                .condition(CastIronTankBlock.EAST, false)
                .condition(CastIronTankBlock.WEST, false).end();

        var topEdgeClosed = tankPartBase("cast_iron_tank_top_edge_closed");
        box(topEdgeClosed, 3, 12.0F, 1.25F, 13, 12.75F, 3, "#copper");
        box(topEdgeClosed, 3, 12.75F, 0.5F, 13, 14.5F, 3, "#frame");
        box(topEdgeClosed, 3.5F, 13.25F, 0.25F, 12.5F, 14.0F, 0.5F, "#copper");
        var topCapEdge = topEdgeClosed.element().from(3, 14.5F, 2.0F).to(13, 15.5F, 3);
        topCapEdge.face(Direction.UP).texture("#top").uvs(3, 2, 13, 3).end();
        topCapEdge.face(Direction.NORTH).texture("#copper").uvs(3, 0, 13, 2).end();
        topCapEdge.face(Direction.EAST).texture("#copper").uvs(0, 0, 2, 2).end();
        topCapEdge.face(Direction.WEST).texture("#copper").uvs(0, 0, 2, 2).end();

        var topEdgeOpen = tankPartBase("cast_iron_tank_top_edge_open");
        box(topEdgeOpen, 3, 12.75F, 0, 13, 14.5F, 3, "#frame");
        var topCapOpen = topEdgeOpen.element().from(3, 14.5F, 0).to(13, 15.5F, 3);
        topCapOpen.face(Direction.UP).texture("#top").uvs(3, 0, 13, 3).end();

        var topCornerOuter = tankPartBase("cast_iron_tank_top_corner_outer");
        box(topCornerOuter, 0.0F, 12.0F, 0.0F, 3.0F, 12.75F, 3.0F, "#copper");
        box(topCornerOuter, 0.25F, 12.75F, 0.25F, 3.0F, 14.75F, 3.0F, "#frame");
        box(topCornerOuter, 0.0F, 14.75F, 0.0F, 3.0F, 15.65F, 3.0F, "#copper");

        var topCornerD1Open = tankPartBase("cast_iron_tank_top_corner_d1_open");
        box(topCornerD1Open, 1.25F, 12.0F, 0, 3, 12.75F, 3, "#copper");
        box(topCornerD1Open, 0.5F, 12.75F, 0, 3, 14.5F, 3, "#frame");
        box(topCornerD1Open, 0.25F, 13.25F, 0, 0.5F, 14.0F, 3, "#copper");
        var topCapD1 = topCornerD1Open.element().from(2.0F, 14.5F, 0).to(3, 15.5F, 3);
        topCapD1.face(Direction.UP).texture("#top").uvs(2, 0, 3, 3).end();
        topCapD1.face(Direction.WEST).texture("#copper").uvs(0, 0, 3, 2).end();

        var topCornerD2Open = tankPartBase("cast_iron_tank_top_corner_d2_open");
        box(topCornerD2Open, 0, 12.0F, 1.25F, 3, 12.75F, 3, "#copper");
        box(topCornerD2Open, 0, 12.75F, 0.5F, 3, 14.5F, 3, "#frame");
        box(topCornerD2Open, 0, 13.25F, 0.25F, 3, 14.0F, 0.5F, "#copper");
        var topCapD2 = topCornerD2Open.element().from(0, 14.5F, 2.0F).to(3, 15.5F, 3);
        topCapD2.face(Direction.UP).texture("#top").uvs(0, 2, 3, 3).end();
        topCapD2.face(Direction.NORTH).texture("#copper").uvs(0, 0, 3, 2).end();

        var topCornerInner = tankPartBase("cast_iron_tank_top_corner_inner");
        box(topCornerInner, 0, 12.75F, 0, 3, 14.5F, 3, "#frame");
        var topCapIn = topCornerInner.element().from(0, 14.5F, 0).to(3, 15.5F, 3);
        topCapIn.face(Direction.UP).texture("#top").uvs(0, 0, 3, 3).end();

        // --- BOTTOM PARTS (BOTTOM=true) ---
        var botCore = tankPartBase("cast_iron_tank_bot_core");
        box(botCore, 3, 1.5F, 3, 13, 4.0F, 13, "#frame");
        builder.part().modelFile(botCore).addModel()
                .condition(CastIronTankBlock.BOTTOM, true).end();

        var botEdgeClosed = tankPartBase("cast_iron_tank_bot_edge_closed");
        box(botEdgeClosed, 3, 1.5F, 1.0F, 13, 3.25F, 3, "#frame");
        box(botEdgeClosed, 3, 3.25F, 0.75F, 13, 4.0F, 3, "#copper");
        // Signature ref_02 3D protruding aged-copper square drain port!
        var drainPort = botEdgeClosed.element().from(5.5F, 0.5F, 0.25F).to(10.5F, 3.25F, 1.0F);
        drainPort.face(Direction.NORTH).texture("#base").uvs(0, 0, 16, 16).end();
        drainPort.face(Direction.UP).texture("#copper").uvs(3, 0, 13, 2).end();
        drainPort.face(Direction.DOWN).texture("#copper").uvs(3, 14, 13, 16).end();
        drainPort.face(Direction.WEST).texture("#copper").uvs(0, 2, 2, 14).end();
        drainPort.face(Direction.EAST).texture("#copper").uvs(14, 2, 16, 14).end();

        var botEdgeOpen = tankPartBase("cast_iron_tank_bot_edge_open");
        box(botEdgeOpen, 3, 1.5F, 0, 13, 4.0F, 3, "#frame");

        var botCornerOuter = tankPartBase("cast_iron_tank_bot_corner_outer");
        box(botCornerOuter, 0.0F, 0.0F, 0.0F, 3.0F, 1.0F, 3.0F, "#copper");
        box(botCornerOuter, 0.25F, 1.0F, 0.25F, 3.0F, 3.25F, 3.0F, "#frame");
        box(botCornerOuter, 0.0F, 3.25F, 0.0F, 3.0F, 4.0F, 3.0F, "#copper");

        var botCornerD1Open = tankPartBase("cast_iron_tank_bot_corner_d1_open");
        box(botCornerD1Open, 1.0F, 1.5F, 0, 3, 3.25F, 3, "#frame");
        box(botCornerD1Open, 0.75F, 3.25F, 0, 3, 4.0F, 3, "#copper");

        var botCornerD2Open = tankPartBase("cast_iron_tank_bot_corner_d2_open");
        box(botCornerD2Open, 0, 1.5F, 1.0F, 3, 3.25F, 3, "#frame");
        box(botCornerD2Open, 0, 3.25F, 0.75F, 3, 4.0F, 3, "#copper");

        var botCornerInner = tankPartBase("cast_iron_tank_bot_corner_inner");
        box(botCornerInner, 0, 1.5F, 0, 3, 4.0F, 3, "#frame");

        // --- WIRE 4 EDGES (N=0, E=90, S=180, W=270) ---
        record EdgeSpec(int rot, String tag, net.minecraft.world.level.block.state.properties.BooleanProperty face,
                net.minecraft.world.level.block.state.properties.BooleanProperty left,
                net.minecraft.world.level.block.state.properties.BooleanProperty right) {}
        var edges = java.util.List.of(
                new EdgeSpec(0, "n", CastIronTankBlock.NORTH, CastIronTankBlock.WEST, CastIronTankBlock.EAST),
                new EdgeSpec(90, "e", CastIronTankBlock.EAST, CastIronTankBlock.NORTH, CastIronTankBlock.SOUTH),
                new EdgeSpec(180, "s", CastIronTankBlock.SOUTH, CastIronTankBlock.EAST, CastIronTankBlock.WEST),
                new EdgeSpec(270, "w", CastIronTankBlock.WEST, CastIronTankBlock.SOUTH, CastIronTankBlock.NORTH));

        for (EdgeSpec e : edges) {
            builder.part().modelFile(topEdgeClosed).rotationY(e.rot()).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(e.face(), false).end();
            builder.part().modelFile(topEdgeOpen).rotationY(e.rot()).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(e.face(), true).end();
            builder.part().modelFile(botEdgeClosed).rotationY(e.rot()).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(e.face(), false).end();
            builder.part().modelFile(botEdgeOpen).rotationY(e.rot()).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(e.face(), true).end();

            // Windowed walls (baked world orientation -> zero rotationY face-axis ambiguity)
            wireTankWallVariants(builder, e.face(), null, true,
                    buildTankWall("cast_iron_tank_glass_c_" + e.tag() + "_single", e.rot(), true, true, true, 3, 13, 4, 12),
                    buildTankWall("cast_iron_tank_glass_c_" + e.tag() + "_top", e.rot(), true, false, true, 3, 13, 4, 12),
                    buildTankWall("cast_iron_tank_glass_c_" + e.tag() + "_middle", e.rot(), false, false, true, 3, 13, 4, 12),
                    buildTankWall("cast_iron_tank_glass_c_" + e.tag() + "_bottom", e.rot(), false, true, true, 3, 13, 4, 12));
            wireTankWallVariants(builder, e.face(), e.left(), true,
                    buildTankWall("cast_iron_tank_glass_l_" + e.tag() + "_single", e.rot(), true, true, true, 0, 3, 6, 9),
                    buildTankWall("cast_iron_tank_glass_l_" + e.tag() + "_top", e.rot(), true, false, true, 0, 3, 6, 9),
                    buildTankWall("cast_iron_tank_glass_l_" + e.tag() + "_middle", e.rot(), false, false, true, 0, 3, 6, 9),
                    buildTankWall("cast_iron_tank_glass_l_" + e.tag() + "_bottom", e.rot(), false, true, true, 0, 3, 6, 9));
            wireTankWallVariants(builder, e.face(), e.right(), true,
                    buildTankWall("cast_iron_tank_glass_r_" + e.tag() + "_single", e.rot(), true, true, true, 13, 16, 6, 9),
                    buildTankWall("cast_iron_tank_glass_r_" + e.tag() + "_top", e.rot(), true, false, true, 13, 16, 6, 9),
                    buildTankWall("cast_iron_tank_glass_r_" + e.tag() + "_middle", e.rot(), false, false, true, 13, 16, 6, 9),
                    buildTankWall("cast_iron_tank_glass_r_" + e.tag() + "_bottom", e.rot(), false, true, true, 13, 16, 6, 9));

            // Closed armored walls
            wireTankWallVariants(builder, e.face(), null, false,
                    buildTankWall("cast_iron_tank_closed_c_" + e.tag() + "_single", e.rot(), true, true, false, 3, 13, 3, 13),
                    buildTankWall("cast_iron_tank_closed_c_" + e.tag() + "_top", e.rot(), true, false, false, 3, 13, 3, 13),
                    buildTankWall("cast_iron_tank_closed_c_" + e.tag() + "_middle", e.rot(), false, false, false, 3, 13, 3, 13),
                    buildTankWall("cast_iron_tank_closed_c_" + e.tag() + "_bottom", e.rot(), false, true, false, 3, 13, 3, 13));
            wireTankWallVariants(builder, e.face(), e.left(), false,
                    buildTankWall("cast_iron_tank_closed_l_" + e.tag() + "_single", e.rot(), true, true, false, 0, 3, 0, 3),
                    buildTankWall("cast_iron_tank_closed_l_" + e.tag() + "_top", e.rot(), true, false, false, 0, 3, 0, 3),
                    buildTankWall("cast_iron_tank_closed_l_" + e.tag() + "_middle", e.rot(), false, false, false, 0, 3, 0, 3),
                    buildTankWall("cast_iron_tank_closed_l_" + e.tag() + "_bottom", e.rot(), false, true, false, 0, 3, 0, 3));
            wireTankWallVariants(builder, e.face(), e.right(), false,
                    buildTankWall("cast_iron_tank_closed_r_" + e.tag() + "_single", e.rot(), true, true, false, 13, 16, 13, 16),
                    buildTankWall("cast_iron_tank_closed_r_" + e.tag() + "_top", e.rot(), true, false, false, 13, 16, 13, 16),
                    buildTankWall("cast_iron_tank_closed_r_" + e.tag() + "_middle", e.rot(), false, false, false, 13, 16, 13, 16),
                    buildTankWall("cast_iron_tank_closed_r_" + e.tag() + "_bottom", e.rot(), false, true, false, 13, 16, 13, 16));
        }

        // --- WIRE 4 CORNERS (NW=0, NE=90, SE=180, SW=270) ---
        record CornerSpec(int rot, String tag, net.minecraft.world.level.block.state.properties.BooleanProperty d1,
                net.minecraft.world.level.block.state.properties.BooleanProperty d2) {}
        var corners = java.util.List.of(
                new CornerSpec(0, "nw", CastIronTankBlock.NORTH, CastIronTankBlock.WEST),
                new CornerSpec(90, "ne", CastIronTankBlock.EAST, CastIronTankBlock.NORTH),
                new CornerSpec(180, "se", CastIronTankBlock.SOUTH, CastIronTankBlock.EAST),
                new CornerSpec(270, "sw", CastIronTankBlock.WEST, CastIronTankBlock.SOUTH));

        for (CornerSpec c : corners) {
            builder.part().modelFile(topCornerOuter).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), false).condition(c.d2(), false).end();
            builder.part().modelFile(topCornerD1Open).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), true).condition(c.d2(), false).end();
            builder.part().modelFile(topCornerD2Open).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), false).condition(c.d2(), true).end();
            builder.part().modelFile(topCornerInner).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), true).condition(c.d2(), true).end();

            builder.part().modelFile(botCornerOuter).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), false).condition(c.d2(), false).end();
            builder.part().modelFile(botCornerD1Open).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), true).condition(c.d2(), false).end();
            builder.part().modelFile(botCornerD2Open).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), false).condition(c.d2(), true).end();
            builder.part().modelFile(botCornerInner).rotationY(c.rot()).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), true).condition(c.d2(), true).end();

            // Outer corner vertical pillars + 3D corner arch gussets + vertical copper joint clamps (baked orientation)
            builder.part().modelFile(buildTankPillar("cast_iron_tank_pillar_" + c.tag() + "_single", c.rot(), true, true)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, true).condition(CastIronTankBlock.BOTTOM, true).end();
            builder.part().modelFile(buildTankPillar("cast_iron_tank_pillar_" + c.tag() + "_top", c.rot(), true, false)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, true).condition(CastIronTankBlock.BOTTOM, false).end();
            builder.part().modelFile(buildTankPillar("cast_iron_tank_pillar_" + c.tag() + "_middle", c.rot(), false, false)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, false).condition(CastIronTankBlock.BOTTOM, false).end();
            builder.part().modelFile(buildTankPillar("cast_iron_tank_pillar_" + c.tag() + "_bottom", c.rot(), false, true)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, false).condition(CastIronTankBlock.BOTTOM, true).end();
        }

        // Dedicated complete 1x1 sculptural item model for inventory / hand / ground display
        buildTankItemModel("cast_iron_tank_item");
    }

    private void wireTankWallVariants(MultiPartBlockStateBuilder builder,
            net.minecraft.world.level.block.state.properties.BooleanProperty face,
            net.minecraft.world.level.block.state.properties.BooleanProperty sideOpen,
            boolean windowed, ModelFile single, ModelFile top, ModelFile mid, ModelFile bot) {
        ModelFile[] modelsArr = {single, top, mid, bot};
        boolean[][] flags = {{true, true}, {true, false}, {false, false}, {false, true}};
        for (int i = 0; i < 4; i++) {
            var part = builder.part().modelFile(modelsArr[i]).addModel()
                    .condition(face, false)
                    .condition(CastIronTankBlock.WINDOW, windowed)
                    .condition(CastIronTankBlock.TOP, flags[i][0])
                    .condition(CastIronTankBlock.BOTTOM, flags[i][1]);
            if (sideOpen != null) {
                part.condition(sideOpen, true);
            }
            part.end();
        }
    }

    private static float[] rotBox(int rot, float x0, float y0, float z0, float x1, float y1, float z1) {
        return switch (rot) {
            case 90 -> new float[] {16.0F - z1, y0, x0, 16.0F - z0, y1, x1};
            case 180 -> new float[] {16.0F - x1, y0, 16.0F - z1, 16.0F - x0, y1, 16.0F - z0};
            case 270 -> new float[] {z0, y0, 16.0F - x1, z1, y1, 16.0F - x0};
            default -> new float[] {x0, y0, z0, x1, y1, z1};
        };
    }

    private static Direction rotDir(int rot, Direction d) {
        if (d.getAxis() == Direction.Axis.Y) {
            return d;
        }
        return switch (rot) {
            case 90 -> d.getClockWise();
            case 180 -> d.getOpposite();
            case 270 -> d.getCounterClockWise();
            default -> d;
        };
    }

    private void rotBoxAll(net.neoforged.neoforge.client.model.generators.BlockModelBuilder model,
            int rot, float x0, float y0, float z0, float x1, float y1, float z1, String tex) {
        float[] b = rotBox(rot, x0, y0, z0, x1, y1, z1);
        model.element().from(b[0], b[1], b[2]).to(b[3], b[4], b[5])
                .allFaces((dir, fb) -> fb.texture(tex));
    }

    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder tankPartBase(String name) {
        return models().withExistingParent(name,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", modBlockTex("cast_iron_tank_side"))
                .texture("frame", modBlockTex("cast_iron_tank_side"))
                .texture("copper", modBlockTex("cast_iron_tank_copper_trim"))
                .texture("pillar", modBlockTex("cast_iron_tank_pillar"))
                .texture("base", modBlockTex("cast_iron_tank_base"))
                .texture("top", modBlockTex("cast_iron_tank_top"))
                .texture("closed", modBlockTex("cast_iron_tank_side_closed"));
    }

    private void box(net.neoforged.neoforge.client.model.generators.BlockModelBuilder model,
            float x0, float y0, float z0, float x1, float y1, float z1, String tex) {
        model.element().from(x0, y0, z0).to(x1, y1, z1)
                .allFaces((dir, fb) -> fb.texture(tex));
    }

    private ModelFile buildTankPillar(String modelName, int rot, boolean hasTop, boolean hasBottom) {
        var model = tankPartBase(modelName);
        float yColMin = hasBottom ? 4.0F : 1.25F;
        float yColMax = hasTop ? 12.0F : 14.75F;
        float v0 = 16.0F - yColMax;
        float v1 = 16.0F - yColMin;

        float[] cb = rotBox(rot, 1.0F, yColMin, 1.0F, 3.0F, yColMax, 3.0F);
        var col = model.element().from(cb[0], cb[1], cb[2]).to(cb[3], cb[4], cb[5]);
        col.face(rotDir(rot, Direction.NORTH)).texture("#pillar").uvs(0, v0, 2, v1).end();
        col.face(rotDir(rot, Direction.SOUTH)).texture("#pillar").uvs(14, v0, 16, v1).end();
        col.face(rotDir(rot, Direction.WEST)).texture("#pillar").uvs(0, v0, 2, v1).end();
        col.face(rotDir(rot, Direction.EAST)).texture("#pillar").uvs(14, v0, 16, v1).end();

        // Proud copper joint clamp halves at open vertical seams (merge into 2.5px band!)
        if (!hasTop) {
            rotBoxAll(model, rot, 0.5F, 14.75F, 0.5F, 3.0F, 16.0F, 3.0F, "#copper");
        }
        if (!hasBottom) {
            rotBoxAll(model, rot, 0.5F, 0.0F, 0.5F, 3.0F, 1.25F, 3.0F, "#copper");
        }

        // Signature ref_02 3D stepped corner arch gussets (z=1.0..1.70, cleanly clear of wall z=1.75!)
        if (hasTop) {
            rotBoxAll(model, rot, 3.0F, 10.5F, 1.0F, 4.5F, 12.0F, 1.70F, "#frame");
            rotBoxAll(model, rot, 1.0F, 10.5F, 3.0F, 1.70F, 12.0F, 4.5F, "#frame");
        }
        if (hasBottom) {
            rotBoxAll(model, rot, 3.0F, 4.0F, 1.0F, 4.5F, 5.25F, 1.70F, "#frame");
            rotBoxAll(model, rot, 1.0F, 4.0F, 3.0F, 1.70F, 5.25F, 4.5F, "#frame");
        }
        return model;
    }

    private ModelFile buildTankWall(String modelName, int rot, boolean hasTop, boolean hasBottom,
            boolean windowed, float x0, float x1, float u0, float u1) {
        String glassTexName = (hasTop && hasBottom) ? "cast_iron_tank_glass_single"
                : hasTop ? "cast_iron_tank_glass_top"
                : hasBottom ? "cast_iron_tank_glass_bottom"
                : "cast_iron_tank_glass_middle";
        var model = tankPartBase(modelName);
        float yMin = hasBottom ? 4.0F : 0.0F;
        float yMax = hasTop ? 12.0F : 16.0F;
        float v0 = 16.0F - yMax;
        float v1 = 16.0F - yMin;

        Direction outDir = rotDir(rot, Direction.NORTH);
        Direction inDir = rotDir(rot, Direction.SOUTH);
        if (windowed) {
            model.renderType("cutout").texture("glass", modBlockTex(glassTexName));
            float[] wb = rotBox(rot, x0, yMin, 1.75F, x1, yMax, 2.0F);
            var pane = model.element().from(wb[0], wb[1], wb[2]).to(wb[3], wb[4], wb[5]);
            pane.face(outDir).texture("#glass").uvs(u0, v0, u1, v1).end();
            pane.face(inDir).texture("#glass").uvs(u0, v0, u1, v1).end();
        } else {
            float[] wb = rotBox(rot, x0, yMin, 1.75F, x1, yMax, 2.35F);
            var wall = model.element().from(wb[0], wb[1], wb[2]).to(wb[3], wb[4], wb[5]);
            wall.face(outDir).texture("#closed").uvs(x0, v0, x1, v1).end();
            wall.face(inDir).texture("#closed").uvs(x0, v0, x1, v1).end();
        }
        return model;
    }

    private void buildTankItemModel(String modelName) {
        var model = tankPartBase(modelName)
                .renderType("cutout")
                .texture("glass", modBlockTex("cast_iron_tank_glass_single"));
        // Stepped crown + corner lugs + lid + top boss
        box(model, 1.25F, 12.0F, 1.25F, 14.75F, 12.75F, 14.75F, "#copper");
        box(model, 0.5F, 12.75F, 0.5F, 15.5F, 14.5F, 15.5F, "#frame");
        box(model, 3.5F, 13.25F, 0.25F, 12.5F, 14.0F, 15.75F, "#copper");
        box(model, 0.25F, 13.25F, 3.5F, 15.75F, 14.0F, 12.5F, "#copper");
        var lid = model.element().from(2.0F, 14.5F, 2.0F).to(14.0F, 15.5F, 14.0F);
        lid.face(Direction.UP).texture("#top").uvs(2, 2, 14, 14).end();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            lid.face(d).texture("#copper").uvs(2, 0, 14, 2).end();
        }
        var boss = model.element().from(4.0F, 15.5F, 4.0F).to(12.0F, 16.5F, 12.0F);
        boss.face(Direction.UP).texture("#top").uvs(4, 4, 12, 12).end();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            boss.face(d).texture("#copper").uvs(4, 0, 12, 2).end();
        }

        // Base plinth + copper molding + 4 standalone feet + 4 protruding copper drain ports
        box(model, 1.0F, 1.5F, 1.0F, 15.0F, 3.25F, 15.0F, "#frame");
        box(model, 0.75F, 3.25F, 0.75F, 15.25F, 4.0F, 15.25F, "#copper");
        float[][] cornerXY = {{0, 0}, {13, 0}, {0, 13}, {13, 13}};
        for (float[] c : cornerXY) {
            // Top sculptural corner lug
            box(model, c[0], 12.0F, c[1], c[0] + 3.0F, 12.75F, c[1] + 3.0F, "#copper");
            box(model, c[0] + 0.25F, 12.75F, c[1] + 0.25F, c[0] + 2.75F, 14.75F, c[1] + 2.75F, "#frame");
            box(model, c[0], 14.75F, c[1], c[0] + 3.0F, 15.65F, c[1] + 3.0F, "#copper");
            // Standalone bottom foot with copper shoe
            box(model, c[0], 0.0F, c[1], c[0] + 3.0F, 1.0F, c[1] + 3.0F, "#copper");
            box(model, c[0] + 0.25F, 1.0F, c[1] + 0.25F, c[0] + 2.75F, 3.25F, c[1] + 2.75F, "#frame");
            box(model, c[0], 3.25F, c[1], c[0] + 3.0F, 4.0F, c[1] + 3.0F, "#copper");
            // Corner pillar
            float px = c[0] == 0 ? 1.0F : 13.0F;
            float pz = c[1] == 0 ? 1.0F : 13.0F;
            var col = model.element().from(px, 4.0F, pz).to(px + 2.0F, 12.0F, pz + 2.0F);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                col.face(d).texture("#pillar").uvs(0, 4, 2, 12).end();
            }
        }
        // Signature ref_02 3D corner arch gussets on all 4 corners (top & bottom)
        for (int rot : new int[] {0, 90, 180, 270}) {
            rotBoxAll(model, rot, 3.0F, 10.5F, 1.0F, 4.5F, 12.0F, 1.70F, "#frame");
            rotBoxAll(model, rot, 1.0F, 10.5F, 3.0F, 1.70F, 12.0F, 4.5F, "#frame");
            rotBoxAll(model, rot, 3.0F, 4.0F, 1.0F, 4.5F, 5.25F, 1.70F, "#frame");
            rotBoxAll(model, rot, 1.0F, 4.0F, 3.0F, 1.70F, 5.25F, 4.5F, "#frame");
        }
        // Protruding 3D copper drain ports (N, S, W, E)
        var portN = model.element().from(5.5F, 0.5F, 0.25F).to(10.5F, 3.25F, 1.0F);
        portN.face(Direction.NORTH).texture("#base").uvs(0, 0, 16, 16).end();
        portN.face(Direction.UP).texture("#copper").uvs(3, 0, 13, 2).end();
        portN.face(Direction.DOWN).texture("#copper").uvs(3, 14, 13, 16).end();
        portN.face(Direction.WEST).texture("#copper").uvs(0, 2, 2, 14).end();
        portN.face(Direction.EAST).texture("#copper").uvs(14, 2, 16, 14).end();

        var portS = model.element().from(5.5F, 0.5F, 15.0F).to(10.5F, 3.25F, 15.75F);
        portS.face(Direction.SOUTH).texture("#base").uvs(0, 0, 16, 16).end();
        portS.face(Direction.UP).texture("#copper").uvs(3, 0, 13, 2).end();
        portS.face(Direction.DOWN).texture("#copper").uvs(3, 14, 13, 16).end();
        portS.face(Direction.WEST).texture("#copper").uvs(0, 2, 2, 14).end();
        portS.face(Direction.EAST).texture("#copper").uvs(14, 2, 16, 14).end();

        var portW = model.element().from(0.25F, 0.5F, 5.5F).to(1.0F, 3.25F, 10.5F);
        portW.face(Direction.WEST).texture("#base").uvs(0, 0, 16, 16).end();
        portW.face(Direction.UP).texture("#copper").uvs(3, 0, 13, 2).end();
        portW.face(Direction.DOWN).texture("#copper").uvs(3, 14, 13, 16).end();
        portW.face(Direction.NORTH).texture("#copper").uvs(0, 2, 2, 14).end();
        portW.face(Direction.SOUTH).texture("#copper").uvs(14, 2, 16, 14).end();

        var portE = model.element().from(15.0F, 0.5F, 5.5F).to(15.75F, 3.25F, 10.5F);
        portE.face(Direction.EAST).texture("#base").uvs(0, 0, 16, 16).end();
        portE.face(Direction.UP).texture("#copper").uvs(3, 0, 13, 2).end();
        portE.face(Direction.DOWN).texture("#copper").uvs(3, 14, 13, 16).end();
        portE.face(Direction.NORTH).texture("#copper").uvs(0, 2, 2, 14).end();
        portE.face(Direction.SOUTH).texture("#copper").uvs(14, 2, 16, 14).end();

        // Recessed 4-sided glass panes
        var gn = model.element().from(3, 4, 1.75F).to(13, 12, 2.0F);
        gn.face(Direction.NORTH).texture("#glass").uvs(4, 4, 12, 12).end();
        gn.face(Direction.SOUTH).texture("#glass").uvs(4, 4, 12, 12).end();
        var gs = model.element().from(3, 4, 14.0F).to(13, 12, 14.25F);
        gs.face(Direction.SOUTH).texture("#glass").uvs(4, 4, 12, 12).end();
        gs.face(Direction.NORTH).texture("#glass").uvs(4, 4, 12, 12).end();
        var gw = model.element().from(1.75F, 4, 3).to(2.0F, 12, 13);
        gw.face(Direction.WEST).texture("#glass").uvs(4, 4, 12, 12).end();
        gw.face(Direction.EAST).texture("#glass").uvs(4, 4, 12, 12).end();
        var ge = model.element().from(14.0F, 4, 3).to(14.25F, 12, 13);
        ge.face(Direction.EAST).texture("#glass").uvs(4, 4, 12, 12).end();
        ge.face(Direction.WEST).texture("#glass").uvs(4, 4, 12, 12).end();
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
