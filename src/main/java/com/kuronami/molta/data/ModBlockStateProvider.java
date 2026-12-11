package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.GaugeDialBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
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

        var valveModel = models().cubeAll("copper_valve", modBlockTex("copper_valve"));
        getVariantBuilder(ModBlocks.COPPER_VALVE.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(valveModel)
                        .rotationY((int) state.getValue(CopperValveBlock.FACING).toYRot())
                        .build());

        var gaugeModel = models().cubeAll("pressure_gauge", modBlockTex("pressure_gauge"));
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

        var boilerModel = models().cubeAll("steam_boiler", modBlockTex("cast_iron_casing"));
        getVariantBuilder(ModBlocks.STEAM_BOILER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(boilerModel)
                        .rotationY((int) state.getValue(SteamBoilerBlock.FACING).toYRot())
                        .build());

        var crusherModel = models().cubeAll("steam_crusher", modBlockTex("cast_iron_casing"));
        getVariantBuilder(ModBlocks.STEAM_CRUSHER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(crusherModel)
                        .rotationY((int) state.getValue(SteamCrusherBlock.FACING).toYRot())
                        .build());

        var furnaceModel = models().cubeAll("steam_furnace", modBlockTex("cast_iron_casing"));
        getVariantBuilder(ModBlocks.STEAM_FURNACE.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(furnaceModel)
                        .rotationY((int) state.getValue(SteamFurnaceBlock.FACING).toYRot())
                        .build());

        var rollerModel = models().cubeAll("steam_roller", modBlockTex("cast_iron_casing"));
        getVariantBuilder(ModBlocks.STEAM_ROLLER.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(rollerModel)
                        .rotationY((int) state.getValue(SteamRollerBlock.FACING).toYRot())
                        .build());

        var doorModel = models().cubeAll("heavy_blast_door", modBlockTex("cast_iron_casing"));
        getVariantBuilder(ModBlocks.HEAVY_BLAST_DOOR.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(doorModel)
                        .rotationY((int) state.getValue(HeavyBlastDoorBlock.FACING).toYRot())
                        .build());

        var machinePartModel = models().cubeAll("machine_part", modBlockTex("cast_iron_casing"));
        simpleBlock(ModBlocks.MACHINE_PART.get(), machinePartModel);

        var blastDoorPartModel = models().cubeAll("blast_door_part", modBlockTex("cast_iron_casing"));
        simpleBlock(ModBlocks.BLAST_DOOR_PART.get(), blastDoorPartModel);

        var bellowsModel = models().cubeAll("copper_bellows", modBlockTex("copper_bellows"));
        getVariantBuilder(ModBlocks.COPPER_BELLOWS.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(bellowsModel)
                        .rotationY((int) state.getValue(CopperBellowsBlock.FACING).toYRot())
                        .build());

        var gaugeDialModel = models().cubeAll("gauge_dial", modBlockTex("gauge_dial"));
        getVariantBuilder(ModBlocks.GAUGE_DIAL.get())
                .forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(gaugeDialModel)
                        .rotationY((int) state.getValue(GaugeDialBlock.FACING).toYRot())
                        .build());

        pipeBlock(ModBlocks.CAST_IRON_FLUID_PIPE.get(), "cast_iron_fluid_pipe",
                modBlockTex("cast_iron_fluid_pipe"), modBlockTex("cast_iron_fluid_pipe_extract"));
        pipeBlock(ModBlocks.CAST_IRON_ITEM_PIPE.get(), "cast_iron_item_pipe",
                modBlockTex("cast_iron_item_pipe"), modBlockTex("cast_iron_item_pipe_extract"));
    }

    private void pipeBlock(Block block, String name, ResourceLocation normalTexture,
            ResourceLocation extractTexture) {
        var coreModel = models().withExistingParent(name + "_core",
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("pipe", normalTexture);
        coreModel.element()
                .from(5, 5, 5).to(11, 11, 11)
                .allFaces((dir, face) -> face.texture("#pipe"));

        MultiPartBlockStateBuilder builder = getMultipartBuilder(block)
                .part().modelFile(coreModel).addModel().end();
        for (Direction dir : Direction.values()) {
            var normalArm = armModel(name + "_arm_" + dir.getSerializedName(), normalTexture, dir);
            var extractArm = armModel(name + "_arm_extract_" + dir.getSerializedName(), extractTexture, dir);
            builder.part().modelFile(normalArm).addModel()
                    .condition(AbstractPipeBlock.property(dir), PipeConnection.NORMAL).end();
            builder.part().modelFile(extractArm).addModel()
                    .condition(AbstractPipeBlock.property(dir), PipeConnection.EXTRACT).end();
        }
    }

    private ModelFile armModel(String modelName, ResourceLocation texture, Direction dir) {
        float[] from = armFrom(dir);
        float[] to = armTo(dir);
        var model = models().withExistingParent(modelName,
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block/block"))
                .texture("pipe", texture);
        model.element()
                .from(from[0], from[1], from[2]).to(to[0], to[1], to[2])
                .allFacesExcept((faceDir, face) -> face.texture("#pipe"), Set.of(dir.getOpposite()));
        return model;
    }

    private static float[] armFrom(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {5, 5, 0};
            case SOUTH -> new float[] {5, 5, 11};
            case WEST -> new float[] {0, 5, 5};
            case EAST -> new float[] {11, 5, 5};
            case DOWN -> new float[] {5, 0, 5};
            case UP -> new float[] {5, 11, 5};
        };
    }

    private static float[] armTo(Direction dir) {
        return switch (dir) {
            case NORTH -> new float[] {11, 11, 5};
            case SOUTH -> new float[] {11, 11, 16};
            case WEST -> new float[] {5, 11, 11};
            case EAST -> new float[] {16, 11, 11};
            case DOWN -> new float[] {11, 5, 11};
            case UP -> new float[] {11, 16, 11};
        };
    }
}
