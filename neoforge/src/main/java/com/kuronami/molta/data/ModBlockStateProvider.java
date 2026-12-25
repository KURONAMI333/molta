package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.PipeVisual;
import com.kuronami.molta.registry.block.BrassSconceBlock;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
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
        simpleBlock(ModBlocks.TANTALUM_BLOCK.get());
        simpleBlock(ModBlocks.TANTALUM_CASING.get());
        simpleBlock(ModBlocks.PALLADIUM_BLOCK.get());
        simpleBlock(ModBlocks.MOLTANIUM_BLOCK.get());
        simpleBlock(ModBlocks.MOLTANIUM_TILES.get());
        stairsBlock(ModBlocks.MOLTANIUM_TILES_STAIRS.get(), modBlockTex("moltanium_tiles"));
        slabBlock(ModBlocks.MOLTANIUM_TILES_SLAB.get(), modBlockTex("moltanium_tiles"),
                modBlockTex("moltanium_tiles"));
        axisBlock(ModBlocks.MOLTANIUM_CORE_PILLAR.get(), modBlockTex("moltanium_core_pillar_side"),
                modBlockTex("moltanium_core_pillar_top"));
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

        directionalOrientableBlock(ModBlocks.CAST_IRON_CRATE.get(), models().orientableWithBottom(
                "cast_iron_crate",
                modBlockTex("cast_iron_crate_side"),
                modBlockTex("cast_iron_crate_front"),
                modBlockTex("cast_iron_crate_bottom"),
                modBlockTex("cast_iron_crate_top")));
        directionalOrientableBlock(ModBlocks.BRONZE_CRATE.get(), models().orientableWithBottom(
                "bronze_crate",
                modBlockTex("bronze_crate_side"),
                modBlockTex("bronze_crate_front"),
                modBlockTex("bronze_crate_bottom"),
                modBlockTex("bronze_crate_top")));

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

        var smokestackModel = models().cubeColumn("grand_smokestack",
                modBlockTex("grand_smokestack_side"), modBlockTex("grand_smokestack_top"));
        simpleBlock(ModBlocks.GRAND_SMOKESTACK.get(), smokestackModel);

        var lanternTexture = modBlockTex("steam_lantern");
        var lanternModel = models().withExistingParent("steam_lantern",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/template_lantern"))
                .texture("lantern", lanternTexture)
                .renderType("cutout");
        var hangingLanternModel = models().withExistingParent("steam_lantern_hanging",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/template_hanging_lantern"))
                .texture("lantern", lanternTexture)
                .renderType("cutout");
        getVariantBuilder(ModBlocks.STEAM_LANTERN.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(state.getValue(LanternBlock.HANGING) ? hangingLanternModel : lanternModel)
                        .build());

        axisBlock(ModBlocks.FORGED_PILLAR.get(), modBlockTex("forged_pillar_side"), modBlockTex("forged_pillar_top"));
        simpleBlock(ModBlocks.EMBER_GRATE.get());
        simpleBlock(ModBlocks.GILDED_FORGE_TILES.get());
        stairsBlock(ModBlocks.GILDED_FORGE_TILES_STAIRS.get(), modBlockTex("gilded_forge_tiles"));
        slabBlock(ModBlocks.GILDED_FORGE_TILES_SLAB.get(), modBlockTex("gilded_forge_tiles"),
                modBlockTex("gilded_forge_tiles"));
        simpleBlock(ModBlocks.STEAM_VENT_GRATE.get());
        simpleBlock(ModBlocks.CARVED_DWARVEN_KEYSTONE.get());

        var sconceFloorModel = buildBrassSconceModel("brass_sconce", new int[][] {
                {4, 0, 4, 12, 2, 12, 1},
                {6, 2, 6, 10, 4, 10, 1},
                {4, 4, 4, 12, 5, 12, 2},
                {5, 5, 5, 11, 11, 11, 0},
                {4, 11, 4, 12, 12, 12, 2},
                {6, 12, 6, 10, 13, 10, 1},
        });
        var sconceWallModel = buildBrassSconceModel("brass_sconce_wall", new int[][] {
                {4, 2, 14, 12, 14, 16, 1},
                {7, 12, 10, 9, 13, 14, 1},
                {4, 11, 5, 12, 12, 13, 2},
                {5, 4, 6, 11, 11, 12, 0},
                {4, 3, 5, 12, 4, 13, 2},
                {7, 2, 8, 9, 3, 9, 1},
        });
        getVariantBuilder(ModBlocks.BRASS_SCONCE.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(state.getValue(BrassSconceBlock.WALL) ? sconceWallModel : sconceFloorModel)
                        .rotationY(GeoVoxelShapeLoader.facingToGeoYRot(state.getValue(BrassSconceBlock.FACING)))
                        .build());

        var intakeModel = models().cubeColumn("water_intake",
                modBlockTex("water_intake_side"), modBlockTex("water_intake_top"));
        simpleBlock(ModBlocks.WATER_INTAKE.get(), intakeModel);

        // Legacy shapes referenced by GeoVoxelShapeLoaderTest and the item model.
        buildCopperValveModel("copper_valve_open", true);
        buildCopperValveModel("copper_valve_closed", false);
        ModelFile[] valveStageModels = new ModelFile[5];
        ModelFile[] valveStageOneWayModels = new ModelFile[5];
        for (int stage = 0; stage <= 4; stage++) {
            valveStageModels[stage] = buildCopperValveStageModel("copper_valve_stage" + stage, stage, false);
            valveStageOneWayModels[stage] = buildCopperValveStageModel(
                    "copper_valve_stage" + stage + "_oneway", stage, true);
        }
        getVariantBuilder(ModBlocks.COPPER_VALVE.get())
                .forAllStates(state -> {
                    boolean open = state.getValue(CopperValveBlock.OPEN);
                    int stage = open ? state.getValue(CopperValveBlock.STAGE) : 0;
                    boolean oneWay = state.getValue(CopperValveBlock.ONE_WAY);
                    return ConfiguredModel.builder()
                            .modelFile(oneWay ? valveStageOneWayModels[stage] : valveStageModels[stage])
                            .rotationY((int) state.getValue(CopperValveBlock.FACING).toYRot())
                            .build();
                });

        buildPressureGaugeModel("pressure_gauge");
        ModelFile[] gaugeLevelModels = new ModelFile[5];
        for (int level = 0; level <= 4; level++) {
            gaugeLevelModels[level] = buildPressureGaugeModel("pressure_gauge_" + level);
        }
        getVariantBuilder(ModBlocks.PRESSURE_GAUGE.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(gaugeLevelModels[state.getValue(PressureGaugeBlock.LEVEL)])
                        .rotationY(((int) state.getValue(PressureGaugeBlock.FACING).toYRot() + 180) % 360)
                        .build());

        var regulatorModel = buildPressureRegulatorModel();
        getVariantBuilder(ModBlocks.PRESSURE_REGULATOR.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(regulatorModel)
                        .rotationY((int) state.getValue(PressureRegulatorBlock.FACING).toYRot())
                        .build());

        TankModelBuilder.build(models(), getMultipartBuilder(ModBlocks.CAST_IRON_TANK.get()));

        simpleBlock(ModBlocks.STEAM_BOILER.get(), emptyMachineModel("steam_boiler"));
        simpleBlock(ModBlocks.STEAM_CRUSHER.get(), emptyMachineModel("steam_crusher"));
        simpleBlock(ModBlocks.STEAM_FURNACE.get(), emptyMachineModel("steam_furnace"));
        simpleBlock(ModBlocks.STEAM_ROLLER.get(), emptyMachineModel("steam_roller"));
        simpleBlock(ModBlocks.ANCHOR_CORE.get(), emptyMachineModel("anchor_core"));
        simpleBlock(ModBlocks.SUBTERRANEAN_RELAY.get(), emptyMachineModel("subterranean_relay"));
        simpleBlock(ModBlocks.GREAT_FORGE_PRESS.get(), emptyMachineModel("great_forge_press"));
        simpleBlock(ModBlocks.PRESSURE_DRUM.get(), emptyMachineModel("pressure_drum"));
        simpleBlock(ModBlocks.SAFETY_RELIEF_VALVE.get(), emptyMachineModel("safety_relief_valve"));
        simpleBlock(ModBlocks.HEAVY_BLAST_DOOR.get(), emptyMachineModel("heavy_blast_door"));
        simpleBlock(ModBlocks.MACHINE_PART.get(), emptyMachineModel("machine_part"));
        simpleBlock(ModBlocks.BLAST_DOOR_PART.get(), emptyMachineModel("blast_door_part"));
        simpleBlock(ModBlocks.COPPER_BELLOWS.get(), emptyMachineModel("copper_bellows"));
        simpleBlock(ModBlocks.CRUCIBLE_MELTER.get(), emptyMachineModel("crucible_melter"));
        simpleBlock(ModBlocks.ALLOY_MIXER.get(), emptyMachineModel("alloy_mixer"));
        simpleBlock(ModBlocks.CASTING_STAMPER.get(), emptyMachineModel("casting_stamper"));
        simpleBlock(ModBlocks.ORE_WASHER.get(), emptyMachineModel("ore_washer"));
        simpleBlock(ModBlocks.STEAM_SAW.get(), emptyMachineModel("steam_saw"));
        simpleBlock(ModBlocks.STEAM_PUMP.get(), emptyMachineModel("steam_pump"));
        simpleBlock(ModBlocks.STEAM_SCAVENGER_DOCK.get(), emptyMachineModel("steam_scavenger_dock"));
        simpleBlock(ModBlocks.STEAM_HARVESTER_DOCK.get(), emptyMachineModel("steam_harvester_dock"));
        simpleBlock(ModBlocks.STEAM_DRONE_PORT.get(), emptyMachineModel("steam_drone_port"));

        pipeBlock(ModBlocks.CAST_IRON_FLUID_PIPE.get(), "cast_iron_fluid_pipe",
                modBlockTex("cast_iron_fluid_pipe"), modBlockTex("cast_iron_fluid_pipe_flange"),
                modBlockTex("cast_iron_fluid_pipe_extract"), modBlockTex("cast_iron_fluid_pipe_window"));
        pipeBlock(ModBlocks.CAST_IRON_ITEM_PIPE.get(), "cast_iron_item_pipe",
                modBlockTex("cast_iron_item_pipe"), modBlockTex("cast_iron_item_pipe_flange"),
                modBlockTex("cast_iron_item_pipe_extract"), modBlockTex("cast_iron_item_pipe_window"));
        simpleBlock(ModBlocks.MAGMA_BOILER.get(), emptyMachineModel("magma_boiler"));
        simpleBlock(ModBlocks.WASTE_HEAT_BOILER.get(), emptyMachineModel("waste_heat_boiler"));
        simpleBlock(ModBlocks.STEAM_CHARGING_STAND.get(), emptyMachineModel("steam_charging_stand"));
        simpleBlock(ModBlocks.SIDE_PORT.get(), emptyMachineModel("side_port"));
        simpleBlock(ModBlocks.STEAM_WHISTLE.get(), emptyMachineModel("steam_whistle"));
        simpleBlock(ModBlocks.COPPER_PIPE_NOZZLE.get(), emptyMachineModel("copper_pipe_nozzle"));
        simpleBlock(ModBlocks.DISTILLATION_ALEMBIC.get(), emptyMachineModel("distillation_alembic"));
        simpleBlock(ModBlocks.STEAM_DIGESTER.get(), emptyMachineModel("steam_digester"));
        simpleBlock(ModBlocks.QUENCHING_BATH.get(), emptyMachineModel("quenching_bath"));
        simpleBlock(ModBlocks.COOLING_JACKET.get(), emptyMachineModel("cooling_jacket"));
        simpleBlock(ModBlocks.SUBTERRANEAN_BORE.get(), emptyMachineModel("subterranean_bore"));
        simpleBlock(ModBlocks.STEAM_CRAFTER.get(), emptyMachineModel("steam_crafter"));
        simpleBlock(ModBlocks.STEAM_BREAKER.get(), emptyMachineModel("steam_breaker"));
        simpleBlock(ModBlocks.STEAM_PLACER.get(), emptyMachineModel("steam_placer"));
        simpleBlock(ModBlocks.FLUID_BOTTLER.get(), emptyMachineModel("fluid_bottler"));
        var slagDrainIdle = models().cubeBottomTop("slag_drain",
                modBlockTex("slag_drain_side"), modBlockTex("slag_drain_side"), modBlockTex("slag_drain_idle"));
        var slagDrainArmed = models().cubeBottomTop("slag_drain_armed",
                modBlockTex("slag_drain_side"), modBlockTex("slag_drain_side"), modBlockTex("slag_drain_armed"));
        getVariantBuilder(ModBlocks.SLAG_DRAIN.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(state.getValue(com.kuronami.molta.registry.block.SlagDrainBlock.ARMED)
                                ? slagDrainArmed : slagDrainIdle)
                        .build());
        // 3x3x3 monument controllers: the cube model only supplies the particle/break texture.
        var bronzeVaultModel = models().cubeAll("large_bronze_vault", modBlockTex("large_bronze_vault"));
        getVariantBuilder(ModBlocks.LARGE_BRONZE_VAULT.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(bronzeVaultModel)
                        .rotationY((int) state.getValue(
                                com.kuronami.molta.registry.block.LargeBronzeVaultBlock.FACING).toYRot())
                        .build());
        var bronzeTankModel = models().cubeAll("large_bronze_tank", modBlockTex("large_bronze_tank"));
        getVariantBuilder(ModBlocks.LARGE_BRONZE_TANK.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(bronzeTankModel)
                        .rotationY((int) state.getValue(
                                com.kuronami.molta.registry.block.LargeBronzeTankBlock.FACING).toYRot())
                        .build());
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
        // Invisible placeholder block: empty model, the monument renderer draws the shell.
        simpleBlock(ModBlocks.HP_BOILER_PART.get(), emptyMachineModel("hp_boiler_part"));
        var coreControllerModel = models().cubeAll("magma_core_controller",
                modBlockTex("magma_core_controller"));
        getVariantBuilder(ModBlocks.MAGMA_CORE_CONTROLLER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(coreControllerModel)
                        .rotationY((int) state.getValue(
                                com.kuronami.molta.registry.block.MagmaCoreControllerBlock.FACING).toYRot())
                        .build());

        pipeBlock(ModBlocks.BRONZE_FLUID_PIPE.get(), "bronze_fluid_pipe",
                modBlockTex("bronze_fluid_pipe"), modBlockTex("bronze_fluid_pipe_flange"),
                modBlockTex("bronze_fluid_pipe_extract"), modBlockTex("bronze_fluid_pipe_window"));
        pipeBlock(ModBlocks.BRONZE_ITEM_PIPE.get(), "bronze_item_pipe",
                modBlockTex("bronze_item_pipe"), modBlockTex("bronze_item_pipe_flange"),
                modBlockTex("bronze_item_pipe_extract"), modBlockTex("bronze_item_pipe_window"));
        pipeBlock(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), "cinder_gold_fluid_pipe",
                modBlockTex("cinder_gold_fluid_pipe"), modBlockTex("cinder_gold_fluid_pipe_flange"),
                modBlockTex("cinder_gold_fluid_pipe_extract"), modBlockTex("cinder_gold_fluid_pipe_window"));
        var itemFilterModel = models().getExistingFile(modLoc("block/item_filter"));
        getVariantBuilder(ModBlocks.ITEM_FILTER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(itemFilterModel)
                        .rotationY((int) state.getValue(ItemFilterBlock.FACING).toYRot())
                        .build());
        var fluidFilterModel = models().getExistingFile(modLoc("block/fluid_filter"));
        getVariantBuilder(ModBlocks.FLUID_FILTER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(fluidFilterModel)
                        .rotationY((int) state.getValue(FluidFilterBlock.FACING).toYRot())
                        .build());
    }

    /**
     * Six-way variant mapping for an {@code orientable_with_bottom} model whose
     * front face is authored on NORTH (so inventory icons show the front face,
     * while all six {@code FACING} values orient that front face outward).
     */
    private void directionalOrientableBlock(net.minecraft.world.level.block.Block block,
            net.neoforged.neoforge.client.model.generators.ModelFile model) {
        getVariantBuilder(block).forAllStates(state -> {
            Direction dir = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
            int rx = switch (dir) {
                case UP -> 270;
                case DOWN -> 90;
                default -> 0;
            };
            int ry = switch (dir) {
                case EAST -> 90;
                case SOUTH -> 180;
                case WEST -> 270;
                default -> 0;
            };
            return ConfiguredModel.builder()
                    .modelFile(model)
                    .rotationX(rx)
                    .rotationY(ry)
                    .build();
        });
    }

    /**
     * Create-style 1:1 texel-density pipe:
     * - Straight runs: unbroken [4..12] x [0..16] cylinder (exact 8x16 texels, zero dividers)
     * - Elbows / tees / crosses / dead-ends: 1px proud [3..13] bolted forged fitting (10x10 texels)
     *   plus flush [13..16] x [4..12] arms connecting seamlessly into neighbouring straight runs
     * - EXTRACT faces: proud [3..13] x 2px collared flange with distinct copper/verdigris accent
     */
    /**
     * Brass sconce model: stacked elements (base/stem/caps/core) with integer
     * 1:1 UVs. Texture slots: 0 = brass_sconce, 1 = cast_iron_casing, 2 = bronze_block.
     * Boxes are {x0,y0,z0,x1,y1,z1,textureSlot} in block pixels.
     */
    private ModelFile buildBrassSconceModel(String name, int[][] boxes) {
        var model = models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlockTex("brass_sconce"))
                .texture("sconce", modBlockTex("brass_sconce"))
                .texture("iron", modBlockTex("cast_iron_casing"))
                .texture("bronze", modBlockTex("bronze_block"));
        String[] texVars = {"#sconce", "#iron", "#bronze"};
        for (int[] box : boxes) {
            int dx = box[3] - box[0];
            int dy = box[4] - box[1];
            int dz = box[5] - box[2];
            String texVar = texVars[box[6]];
            model.element().from(box[0], box[1], box[2]).to(box[3], box[4], box[5])
                    .allFaces((dir, face) -> {
                        float w = switch (dir.getAxis()) {
                            case X -> dz;
                            case Y -> dx;
                            case Z -> dx;
                        };
                        float h = switch (dir.getAxis()) {
                            case X, Z -> dy;
                            case Y -> dz;
                        };
                        face.texture(texVar).uvs(0, 0, w, h);
                    });
        }
        return model;
    }

    private ModelFile buildCopperValveModel(String name, boolean open) {
        var model = models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlockTex("cast_iron_fluid_pipe"))
                .texture("barrel", modBlockTex("cast_iron_fluid_pipe"))
                .texture("rim", modBlockTex("cast_iron_fluid_pipe_tube"))
                .texture("wheel", modBlockTex("copper_valve"));
        if (open) {
            model.texture("extract", modBlockTex("bronze_fluid_pipe_extract"));
        } else {
            model.texture("closed_cap", modBlockTex("cinder_gold_block"));
        }
        var valveBody = model.element().from(4, 4, 2).to(12, 12, 14);
        valveBody.face(Direction.EAST).texture("#barrel").uvs(4, 2, 12, 14)
                .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        valveBody.face(Direction.WEST).texture("#barrel").uvs(4, 2, 12, 14)
                .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        valveBody.face(Direction.UP).texture("#barrel").uvs(4, 2, 12, 14).end();
        valveBody.face(Direction.DOWN).texture("#barrel").uvs(4, 2, 12, 14).end();
        for (int z0 : new int[] {0, 14}) {
            var flange = model.element().from(3, 3, z0).to(13, 13, z0 + 2);
            flange.face(Direction.NORTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(Direction.SOUTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(Direction.EAST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(Direction.WEST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(Direction.UP).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
            flange.face(Direction.DOWN).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        }
        int wheelY = open ? 14 : 13;
        var valveShaft = model.element().from(7, 12, 7).to(9, wheelY, 9);
        valveShaft.face(Direction.NORTH).texture("#wheel").uvs(7, 12, 9, 14).end();
        valveShaft.face(Direction.SOUTH).texture("#wheel").uvs(7, 12, 9, 14).end();
        valveShaft.face(Direction.EAST).texture("#wheel").uvs(7, 12, 9, 14).end();
        valveShaft.face(Direction.WEST).texture("#wheel").uvs(7, 12, 9, 14).end();
        if (open) {
            var extract = model.element().from(6, 12, 6).to(10, 13, 10);
            extract.face(Direction.NORTH).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.SOUTH).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.EAST).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.WEST).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.UP).texture("#extract").uvs(6, 6, 10, 10).end();
        }
        var wheelNorthRim = model.element().from(4, wheelY, 4).to(12, wheelY + 1, 6);
        wheelNorthRim.face(Direction.NORTH).texture("#wheel").uvs(4, 4, 12, 5).end();
        wheelNorthRim.face(Direction.SOUTH).texture("#wheel").uvs(4, 4, 12, 5).end();
        wheelNorthRim.face(Direction.EAST).texture("#wheel").uvs(4, 4, 6, 5).end();
        wheelNorthRim.face(Direction.WEST).texture("#wheel").uvs(4, 4, 6, 5).end();
        wheelNorthRim.face(Direction.UP).texture("#wheel").uvs(4, 4, 12, 6).end();
        wheelNorthRim.face(Direction.DOWN).texture("#wheel").uvs(4, 4, 12, 6).end();
        var wheelSouthRim = model.element().from(4, wheelY, 10).to(12, wheelY + 1, 12);
        wheelSouthRim.face(Direction.NORTH).texture("#wheel").uvs(4, 10, 12, 11).end();
        wheelSouthRim.face(Direction.SOUTH).texture("#wheel").uvs(4, 10, 12, 11).end();
        wheelSouthRim.face(Direction.EAST).texture("#wheel").uvs(10, 4, 12, 5).end();
        wheelSouthRim.face(Direction.WEST).texture("#wheel").uvs(10, 4, 12, 5).end();
        wheelSouthRim.face(Direction.UP).texture("#wheel").uvs(4, 10, 12, 12).end();
        wheelSouthRim.face(Direction.DOWN).texture("#wheel").uvs(4, 10, 12, 12).end();
        var wheelWestRim = model.element().from(4, wheelY, 6).to(6, wheelY + 1, 10);
        wheelWestRim.face(Direction.UP).texture("#wheel").uvs(4, 6, 6, 10).end();
        wheelWestRim.face(Direction.DOWN).texture("#wheel").uvs(4, 6, 6, 10).end();
        wheelWestRim.face(Direction.EAST).texture("#wheel").uvs(6, 4, 10, 5).end();
        wheelWestRim.face(Direction.WEST).texture("#wheel").uvs(6, 4, 10, 5).end();
        var wheelEastRim = model.element().from(10, wheelY, 6).to(12, wheelY + 1, 10);
        wheelEastRim.face(Direction.UP).texture("#wheel").uvs(10, 6, 12, 10).end();
        wheelEastRim.face(Direction.DOWN).texture("#wheel").uvs(10, 6, 12, 10).end();
        wheelEastRim.face(Direction.EAST).texture("#wheel").uvs(6, 4, 10, 5).end();
        wheelEastRim.face(Direction.WEST).texture("#wheel").uvs(6, 4, 10, 5).end();
        var wheelHub = model.element().from(7, wheelY, 7).to(9, wheelY + 1, 9);
        wheelHub.face(Direction.UP).texture("#wheel").uvs(7, 7, 9, 9).end();
        wheelHub.face(Direction.DOWN).texture("#wheel").uvs(7, 7, 9, 9).end();
        var wheelSpokeNorth = model.element().from(7, wheelY, 6).to(9, wheelY + 1, 7);
        wheelSpokeNorth.face(Direction.UP).texture("#wheel").uvs(7, 6, 9, 7).end();
        wheelSpokeNorth.face(Direction.DOWN).texture("#wheel").uvs(7, 6, 9, 7).end();
        wheelSpokeNorth.face(Direction.EAST).texture("#wheel").uvs(6, 4, 7, 5).end();
        wheelSpokeNorth.face(Direction.WEST).texture("#wheel").uvs(6, 4, 7, 5).end();
        var wheelSpokeSouth = model.element().from(7, wheelY, 9).to(9, wheelY + 1, 10);
        wheelSpokeSouth.face(Direction.UP).texture("#wheel").uvs(7, 9, 9, 10).end();
        wheelSpokeSouth.face(Direction.DOWN).texture("#wheel").uvs(7, 9, 9, 10).end();
        wheelSpokeSouth.face(Direction.EAST).texture("#wheel").uvs(9, 4, 10, 5).end();
        wheelSpokeSouth.face(Direction.WEST).texture("#wheel").uvs(9, 4, 10, 5).end();
        var wheelSpokeWest = model.element().from(6, wheelY, 7).to(7, wheelY + 1, 9);
        wheelSpokeWest.face(Direction.UP).texture("#wheel").uvs(6, 7, 7, 9).end();
        wheelSpokeWest.face(Direction.DOWN).texture("#wheel").uvs(6, 7, 7, 9).end();
        wheelSpokeWest.face(Direction.NORTH).texture("#wheel").uvs(6, 7, 7, 8).end();
        wheelSpokeWest.face(Direction.SOUTH).texture("#wheel").uvs(6, 7, 7, 8).end();
        var wheelSpokeEast = model.element().from(9, wheelY, 7).to(10, wheelY + 1, 9);
        wheelSpokeEast.face(Direction.UP).texture("#wheel").uvs(9, 7, 10, 9).end();
        wheelSpokeEast.face(Direction.DOWN).texture("#wheel").uvs(9, 7, 10, 9).end();
        wheelSpokeEast.face(Direction.NORTH).texture("#wheel").uvs(9, 7, 10, 8).end();
        wheelSpokeEast.face(Direction.SOUTH).texture("#wheel").uvs(9, 7, 10, 8).end();
        if (!open) {
            var closedCap = model.element().from(7, 14, 7).to(9, 15, 9);
            closedCap.face(Direction.UP).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.DOWN).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.NORTH).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.SOUTH).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.EAST).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.WEST).texture("#closed_cap").uvs(7, 7, 9, 9).end();
        }
        return model;
    }

    private static final float[] COPPER_VALVE_STAGE_ANGLES = {-45.0F, -22.5F, 0.0F, 22.5F, 45.0F};
    private static final float[] COPPER_VALVE_STAGE_WHEEL_Y = {13.0F, 13.5F, 13.5F, 14.0F, 14.0F};

    /**
     * Stage-aware valve model: the handle wheel rotates about Y around the stem
     * axis and rises with the opening stage; one-way variants add a brass chevron
     * on the barrel top pointing toward model NORTH (-Z, the downstream face).
     */
    private ModelFile buildCopperValveStageModel(String name, int stage, boolean oneWay) {
        float wheelY = COPPER_VALVE_STAGE_WHEEL_Y[Math.max(0, Math.min(4, stage))];
        float angle = COPPER_VALVE_STAGE_ANGLES[Math.max(0, Math.min(4, stage))];
        var model = models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlockTex("cast_iron_fluid_pipe"))
                .texture("barrel", modBlockTex("cast_iron_fluid_pipe"))
                .texture("rim", modBlockTex("cast_iron_fluid_pipe_tube"))
                .texture("wheel", modBlockTex("copper_valve"));
        boolean open = stage > 0;
        if (open) {
            model.texture("extract", modBlockTex("bronze_fluid_pipe_extract"));
        } else {
            model.texture("closed_cap", modBlockTex("cinder_gold_block"));
        }
        if (oneWay) {
            model.texture("arrow", modBlockTex("bronze_fluid_pipe_extract"));
        }
        var valveBody = model.element().from(4, 4, 2).to(12, 12, 14);
        valveBody.face(Direction.EAST).texture("#barrel").uvs(4, 2, 12, 14)
                .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        valveBody.face(Direction.WEST).texture("#barrel").uvs(4, 2, 12, 14)
                .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        valveBody.face(Direction.UP).texture("#barrel").uvs(4, 2, 12, 14).end();
        valveBody.face(Direction.DOWN).texture("#barrel").uvs(4, 2, 12, 14).end();
        for (int z0 : new int[] {0, 14}) {
            var flange = model.element().from(3, 3, z0).to(13, 13, z0 + 2);
            flange.face(Direction.NORTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(Direction.SOUTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(Direction.EAST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(Direction.WEST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(Direction.UP).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
            flange.face(Direction.DOWN).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        }
        var valveShaft = model.element().from(7, 12, 7).to(9, wheelY, 9);
        valveShaft.face(Direction.NORTH).texture("#wheel").uvs(7, 12, 9, 14).end();
        valveShaft.face(Direction.SOUTH).texture("#wheel").uvs(7, 12, 9, 14).end();
        valveShaft.face(Direction.EAST).texture("#wheel").uvs(7, 12, 9, 14).end();
        valveShaft.face(Direction.WEST).texture("#wheel").uvs(7, 12, 9, 14).end();
        if (open) {
            var extract = model.element().from(6, 12, 6).to(10, 13, 10);
            extract.face(Direction.NORTH).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.SOUTH).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.EAST).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.WEST).texture("#extract").uvs(6, 6, 10, 7).end();
            extract.face(Direction.UP).texture("#extract").uvs(6, 6, 10, 10).end();
        } else {
            var closedCap = model.element().from(7, wheelY, 7).to(9, wheelY + 1, 9);
            closedCap.face(Direction.UP).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.DOWN).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.NORTH).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.SOUTH).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.EAST).texture("#closed_cap").uvs(7, 7, 9, 9).end();
            closedCap.face(Direction.WEST).texture("#closed_cap").uvs(7, 7, 9, 9).end();
        }
        var wheelNorthRim = model.element().from(4, wheelY, 4).to(12, wheelY + 1, 6);
        wheelNorthRim.face(Direction.NORTH).texture("#wheel").uvs(4, 4, 12, 5).end();
        wheelNorthRim.face(Direction.SOUTH).texture("#wheel").uvs(4, 4, 12, 5).end();
        wheelNorthRim.face(Direction.EAST).texture("#wheel").uvs(4, 4, 6, 5).end();
        wheelNorthRim.face(Direction.WEST).texture("#wheel").uvs(4, 4, 6, 5).end();
        wheelNorthRim.face(Direction.UP).texture("#wheel").uvs(4, 4, 12, 6).end();
        wheelNorthRim.face(Direction.DOWN).texture("#wheel").uvs(4, 4, 12, 6).end();
        rotateValveWheel(wheelNorthRim, wheelY, angle);
        var wheelSouthRim = model.element().from(4, wheelY, 10).to(12, wheelY + 1, 12);
        wheelSouthRim.face(Direction.NORTH).texture("#wheel").uvs(4, 10, 12, 11).end();
        wheelSouthRim.face(Direction.SOUTH).texture("#wheel").uvs(4, 10, 12, 11).end();
        wheelSouthRim.face(Direction.EAST).texture("#wheel").uvs(10, 4, 12, 5).end();
        wheelSouthRim.face(Direction.WEST).texture("#wheel").uvs(10, 4, 12, 5).end();
        wheelSouthRim.face(Direction.UP).texture("#wheel").uvs(4, 10, 12, 12).end();
        wheelSouthRim.face(Direction.DOWN).texture("#wheel").uvs(4, 10, 12, 12).end();
        rotateValveWheel(wheelSouthRim, wheelY, angle);
        var wheelWestRim = model.element().from(4, wheelY, 6).to(6, wheelY + 1, 10);
        wheelWestRim.face(Direction.UP).texture("#wheel").uvs(4, 6, 6, 10).end();
        wheelWestRim.face(Direction.DOWN).texture("#wheel").uvs(4, 6, 6, 10).end();
        wheelWestRim.face(Direction.EAST).texture("#wheel").uvs(6, 4, 10, 5).end();
        wheelWestRim.face(Direction.WEST).texture("#wheel").uvs(6, 4, 10, 5).end();
        rotateValveWheel(wheelWestRim, wheelY, angle);
        var wheelEastRim = model.element().from(10, wheelY, 6).to(12, wheelY + 1, 10);
        wheelEastRim.face(Direction.UP).texture("#wheel").uvs(10, 6, 12, 10).end();
        wheelEastRim.face(Direction.DOWN).texture("#wheel").uvs(10, 6, 12, 10).end();
        wheelEastRim.face(Direction.EAST).texture("#wheel").uvs(6, 4, 10, 5).end();
        wheelEastRim.face(Direction.WEST).texture("#wheel").uvs(6, 4, 10, 5).end();
        rotateValveWheel(wheelEastRim, wheelY, angle);
        var wheelHub = model.element().from(7, wheelY, 7).to(9, wheelY + 1, 9);
        wheelHub.face(Direction.UP).texture("#wheel").uvs(7, 7, 9, 9).end();
        wheelHub.face(Direction.DOWN).texture("#wheel").uvs(7, 7, 9, 9).end();
        rotateValveWheel(wheelHub, wheelY, angle);
        var wheelSpokeNorth = model.element().from(7, wheelY, 6).to(9, wheelY + 1, 7);
        wheelSpokeNorth.face(Direction.UP).texture("#wheel").uvs(7, 6, 9, 7).end();
        wheelSpokeNorth.face(Direction.DOWN).texture("#wheel").uvs(7, 6, 9, 7).end();
        wheelSpokeNorth.face(Direction.EAST).texture("#wheel").uvs(6, 4, 7, 5).end();
        wheelSpokeNorth.face(Direction.WEST).texture("#wheel").uvs(6, 4, 7, 5).end();
        rotateValveWheel(wheelSpokeNorth, wheelY, angle);
        var wheelSpokeSouth = model.element().from(7, wheelY, 9).to(9, wheelY + 1, 10);
        wheelSpokeSouth.face(Direction.UP).texture("#wheel").uvs(7, 9, 9, 10).end();
        wheelSpokeSouth.face(Direction.DOWN).texture("#wheel").uvs(7, 9, 9, 10).end();
        wheelSpokeSouth.face(Direction.EAST).texture("#wheel").uvs(9, 4, 10, 5).end();
        wheelSpokeSouth.face(Direction.WEST).texture("#wheel").uvs(9, 4, 10, 5).end();
        rotateValveWheel(wheelSpokeSouth, wheelY, angle);
        var wheelSpokeWest = model.element().from(6, wheelY, 7).to(7, wheelY + 1, 9);
        wheelSpokeWest.face(Direction.UP).texture("#wheel").uvs(6, 7, 7, 9).end();
        wheelSpokeWest.face(Direction.DOWN).texture("#wheel").uvs(6, 7, 7, 9).end();
        wheelSpokeWest.face(Direction.NORTH).texture("#wheel").uvs(6, 7, 7, 8).end();
        wheelSpokeWest.face(Direction.SOUTH).texture("#wheel").uvs(6, 7, 7, 8).end();
        rotateValveWheel(wheelSpokeWest, wheelY, angle);
        var wheelSpokeEast = model.element().from(9, wheelY, 7).to(10, wheelY + 1, 9);
        wheelSpokeEast.face(Direction.UP).texture("#wheel").uvs(9, 7, 10, 9).end();
        wheelSpokeEast.face(Direction.DOWN).texture("#wheel").uvs(9, 7, 10, 9).end();
        wheelSpokeEast.face(Direction.NORTH).texture("#wheel").uvs(9, 7, 10, 8).end();
        wheelSpokeEast.face(Direction.SOUTH).texture("#wheel").uvs(9, 7, 10, 8).end();
        rotateValveWheel(wheelSpokeEast, wheelY, angle);
        if (oneWay) {
            // Chevron apex on the north (-Z) half of the barrel top, pointing downstream.
            for (int sideSign : new int[] {-1, 1}) {
                var arm = model.element().from(7.25F, 12.0F, 3.0F).to(8.75F, 12.5F, 6.2F);
                arm.textureAll("#arrow");
                arm.rotation().origin(8.0F, 12.25F, 3.2F).axis(Direction.Axis.Y)
                        .angle(45.0F * sideSign).end();
            }
            var stem = model.element().from(7.5F, 12.0F, 4.8F).to(8.5F, 12.5F, 6.9F);
            stem.textureAll("#arrow");
        }
        return model;
    }

    @SuppressWarnings("rawtypes")
    private static void rotateValveWheel(ModelBuilder.ElementBuilder element, float wheelY, float angle) {
        if (angle == 0.0F) {
            return;
        }
        element.rotation().origin(8.0F, wheelY, 8.0F).axis(Direction.Axis.Y).angle(angle).end();
    }

    private ModelFile buildPressureRegulatorModel() {
        var model = models().withExistingParent("pressure_regulator", mcLoc("block/block"))
                .texture("particle", modBlockTex("cast_iron_fluid_pipe"))
                .texture("body", modBlockTex("pressure_regulator"))
                .texture("rim", modBlockTex("cast_iron_fluid_pipe"))
                .texture("wheel", modBlockTex("copper_valve"));
        var body = model.element().from(4, 4, 2).to(12, 12, 14);
        body.face(Direction.NORTH).texture("#rim").uvs(4, 4, 12, 12).end();
        body.face(Direction.SOUTH).texture("#rim").uvs(4, 4, 12, 12).end();
        body.face(Direction.EAST).texture("#rim").uvs(2, 4, 14, 12).end();
        body.face(Direction.WEST).texture("#rim").uvs(2, 4, 14, 12).end();
        body.face(Direction.UP).texture("#rim").uvs(4, 2, 12, 14).end();
        body.face(Direction.DOWN).texture("#rim").uvs(4, 2, 12, 14).end();
        // Dial housing proud of the body on both sides; its Y/Z extents stay clear of
        // the body, shaft and wheel faces so no two same-normal faces are coplanar.
        var dial = model.element().from(3.5f, 3.5f, 4).to(12.5f, 12.5f, 12);
        dial.face(Direction.EAST).texture("#body").uvs(0, 0, 16, 16).end();
        dial.face(Direction.WEST).texture("#body").uvs(0, 0, 16, 16).end();
        dial.face(Direction.NORTH).texture("#wheel").uvs(3.5f, 3.5f, 12.5f, 12.5f).end();
        dial.face(Direction.SOUTH).texture("#wheel").uvs(3.5f, 3.5f, 12.5f, 12.5f).end();
        dial.face(Direction.UP).texture("#wheel").uvs(3.5f, 4, 12.5f, 12).end();
        dial.face(Direction.DOWN).texture("#wheel").uvs(3.5f, 4, 12.5f, 12).end();
        for (int z0 : new int[] {0, 14}) {
            var flange = model.element().from(3, 3, z0).to(13, 13, z0 + 2);
            flange.face(Direction.NORTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(Direction.SOUTH).texture("#rim").uvs(3, 3, 13, 13).end();
            flange.face(Direction.EAST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(Direction.WEST).texture("#rim").uvs(0, 3, 2, 13).end();
            flange.face(Direction.UP).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
            flange.face(Direction.DOWN).texture("#rim").uvs(0, 3, 2, 13)
                    .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
        }
        var shaft = model.element().from(7, 12, 7).to(9, 14, 9);
        shaft.face(Direction.NORTH).texture("#wheel").uvs(7, 12, 9, 14).end();
        shaft.face(Direction.SOUTH).texture("#wheel").uvs(7, 12, 9, 14).end();
        shaft.face(Direction.EAST).texture("#wheel").uvs(7, 12, 9, 14).end();
        shaft.face(Direction.WEST).texture("#wheel").uvs(7, 12, 9, 14).end();
        var wheel = model.element().from(4, 14, 4).to(12, 15, 12);
        wheel.face(Direction.UP).texture("#wheel").uvs(4, 4, 12, 12).end();
        wheel.face(Direction.DOWN).texture("#wheel").uvs(4, 4, 12, 12).end();
        wheel.face(Direction.NORTH).texture("#wheel").uvs(4, 14, 12, 15).end();
        wheel.face(Direction.SOUTH).texture("#wheel").uvs(4, 14, 12, 15).end();
        wheel.face(Direction.EAST).texture("#wheel").uvs(4, 14, 12, 15).end();
        wheel.face(Direction.WEST).texture("#wheel").uvs(4, 14, 12, 15).end();
        return model;
    }

    private ModelFile buildPressureGaugeModel(String name) {
        var model = models().withExistingParent(name, mcLoc("block/block"))
                .texture("particle", modBlockTex("cast_iron_fluid_pipe"))
                .texture("pipe", modBlockTex("cast_iron_fluid_pipe"))
                .texture("flange", modBlockTex("cast_iron_fluid_pipe_flange"))
                .texture("casing", modBlockTex("cast_iron_casing"))
                .texture("dial", modBlockTex(name))
                .texture("rim", modBlockTex("copper_valve"));
        var gaugeCollar = model.element().from(5, 0, 5).to(11, 2, 11);
        gaugeCollar.face(Direction.UP).texture("#flange").uvs(5, 5, 11, 11).end();
        gaugeCollar.face(Direction.DOWN).texture("#flange").uvs(5, 5, 11, 11).end();
        gaugeCollar.face(Direction.NORTH).texture("#flange").uvs(5, 14, 11, 16).end();
        gaugeCollar.face(Direction.SOUTH).texture("#flange").uvs(5, 14, 11, 16).end();
        gaugeCollar.face(Direction.EAST).texture("#flange").uvs(5, 14, 11, 16).end();
        gaugeCollar.face(Direction.WEST).texture("#flange").uvs(5, 14, 11, 16).end();
        var gaugeStem = model.element().from(6, 2, 6).to(10, 4, 10);
        gaugeStem.face(Direction.NORTH).texture("#pipe").uvs(6, 12, 10, 14).end();
        gaugeStem.face(Direction.SOUTH).texture("#pipe").uvs(6, 12, 10, 14).end();
        gaugeStem.face(Direction.EAST).texture("#pipe").uvs(6, 12, 10, 14).end();
        gaugeStem.face(Direction.WEST).texture("#pipe").uvs(6, 12, 10, 14).end();
        var gaugeDrum = model.element().from(3, 4, 6).to(13, 14, 10);
        gaugeDrum.face(Direction.NORTH).texture("#dial").uvs(3, 3, 13, 13).end();
        gaugeDrum.face(Direction.SOUTH).texture("#casing").uvs(3, 3, 13, 13).end();
        gaugeDrum.face(Direction.EAST).texture("#rim").uvs(6, 3, 10, 13).end();
        gaugeDrum.face(Direction.WEST).texture("#rim").uvs(6, 3, 10, 13).end();
        gaugeDrum.face(Direction.UP).texture("#rim").uvs(3, 6, 13, 10).end();
        gaugeDrum.face(Direction.DOWN).texture("#rim").uvs(3, 6, 13, 10).end();
        return model;
    }

    private void pipeBlock(Block block, String name, ResourceLocation barrelTexture,
            ResourceLocation fittingTexture, ResourceLocation extractTexture, ResourceLocation windowTexture) {
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);

        // 1. Unbroken 1:1 texel-density straight runs (zero block-boundary seams).
        //    WINDOWED straights show the glass window (cutout_mipped so the fluid
        //    column / flying item inside stays visible); opaque straights use the barrel.
        var straightX = straightTubeModel(name + "_straight_x", barrelTexture, Direction.Axis.X, false);
        var straightY = straightTubeModel(name + "_straight_y", barrelTexture, Direction.Axis.Y, false);
        var straightZ = straightTubeModel(name + "_straight_z", barrelTexture, Direction.Axis.Z, false);
        builder.part().modelFile(straightX).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_X)
                .condition(AbstractPipeBlock.WINDOWED, false).end();
        builder.part().modelFile(straightY).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_Y)
                .condition(AbstractPipeBlock.WINDOWED, false).end();
        builder.part().modelFile(straightZ).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_Z)
                .condition(AbstractPipeBlock.WINDOWED, false).end();
        var windowX = straightTubeModel(name + "_straight_x_windowed", windowTexture, Direction.Axis.X, true);
        var windowY = straightTubeModel(name + "_straight_y_windowed", windowTexture, Direction.Axis.Y, true);
        var windowZ = straightTubeModel(name + "_straight_z_windowed", windowTexture, Direction.Axis.Z, true);
        builder.part().modelFile(windowX).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_X)
                .condition(AbstractPipeBlock.WINDOWED, true).end();
        builder.part().modelFile(windowY).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_Y)
                .condition(AbstractPipeBlock.WINDOWED, true).end();
        builder.part().modelFile(windowZ).addModel()
                .condition(AbstractPipeBlock.SHAPE, PipeVisual.STRAIGHT_Z)
                .condition(AbstractPipeBlock.WINDOWED, true).end();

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

    private ModelFile straightTubeModel(String modelName, ResourceLocation barrelTexture, Direction.Axis axis,
            boolean windowed) {
        var model = models().withExistingParent(modelName,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("particle", barrelTexture)
                .texture("barrel", barrelTexture);
        if (windowed) {
            model.renderType("cutout_mipped");
        }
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
                el.face(Direction.WEST).texture("#barrel").uvs(4, 4, 12, 12).end();
                el.face(Direction.EAST).texture("#barrel").uvs(4, 4, 12, 12).end();
            }
            case Z -> {
                var el = model.element().from(4, 4, 0).to(12, 12, 16);
                el.face(Direction.EAST).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
                el.face(Direction.WEST).texture("#barrel").uvs(4, 0, 12, 16)
                        .rotation(ModelBuilder.FaceRotation.CLOCKWISE_90).end();
                el.face(Direction.UP).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.DOWN).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.NORTH).texture("#barrel").uvs(4, 4, 12, 12).end();
                el.face(Direction.SOUTH).texture("#barrel").uvs(4, 4, 12, 12).end();
            }
            case Y -> {
                var el = model.element().from(4, 0, 4).to(12, 16, 12);
                el.face(Direction.NORTH).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.SOUTH).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.EAST).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.WEST).texture("#barrel").uvs(4, 0, 12, 16).end();
                el.face(Direction.UP).texture("#barrel").uvs(4, 4, 12, 12).end();
                el.face(Direction.DOWN).texture("#barrel").uvs(4, 4, 12, 12).end();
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
        el.face(dir).texture("#barrel").uvs(4, 4, 12, 12).end();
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
            case NORTH -> new float[] {3.0F, 3.0F, 0.05F};
            case SOUTH -> new float[] {3.0F, 3.0F, 13.95F};
            case WEST -> new float[] {0.05F, 3.0F, 3.0F};
            case EAST -> new float[] {13.95F, 3.0F, 3.0F};
            case DOWN -> new float[] {3.0F, 0.05F, 3.0F};
            case UP -> new float[] {3.0F, 13.95F, 3.0F};
        };
    }

    private static float[] flangeTo(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {13.0F, 13.0F, 2.05F};
            case SOUTH -> new float[] {13.0F, 13.0F, 15.95F};
            case WEST -> new float[] {2.05F, 13.0F, 13.0F};
            case EAST -> new float[] {15.95F, 13.0F, 13.0F};
            case DOWN -> new float[] {13.0F, 2.05F, 13.0F};
            case UP -> new float[] {13.0F, 15.95F, 13.0F};
        };
    }
}
