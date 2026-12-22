package com.kuronami.molta.client;

import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.block.BlastDoorPartBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Set;

public final class MultiblockOutlineClient {

    private static final Set<String> GEO_MACHINES = Set.of(
            "steam_boiler", "magma_boiler", "steam_crusher", "steam_roller", "steam_furnace",
            "crucible_melter", "alloy_mixer", "casting_stamper", "ore_washer",
            "steam_saw", "steam_pump", "distillation_alembic", "quenching_bath",
            "subterranean_bore", "anchor_core", "subterranean_relay", "great_forge_press",
            "large_bronze_tank", "large_bronze_vault", "magma_core_controller",
            "pressure_drum", "steam_charging_stand", "steam_crafter", "steam_drone_port");
    private static final int OUTLINE_COLOR = ARGB.colorFromFloat(0.4F, 0.0F, 0.0F, 0.0F);
    private static final float OUTLINE_WIDTH = 2.0F;

    private MultiblockOutlineClient() {
    }

    /**
     * Receives the outline geometry so each version can submit it through its
     * own rendering path.
     */
    @FunctionalInterface
    public interface OutlineSink {
        void submit(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color,
                float width, boolean afterTerrain);
    }

    /**
     * Draws a full multiblock outline when aiming at an eligible Molta machine.
     *
     * @return {@code true} if the custom outline was rendered and vanilla's single-block outline should be skipped
     */
    public static boolean onRenderBlockHighlight(BlockPos target, Vec3 camera,
            PoseStack poseStack, SubmitNodeCollector collector) {
        if (collector == null) {
            return false;
        }
        return onRenderBlockHighlight(target, camera, poseStack,
                (stack, outline, renderType, color, width, afterTerrain) ->
                        MoltaClientCompat.submitShapeOutline(collector, stack, outline, renderType, color, width, afterTerrain));
    }

    /**
     * Draws a full multiblock outline through a caller-supplied sink.
     *
     * @return {@code true} if the custom outline was rendered and vanilla's single-block outline should be skipped
     */
    public static boolean onRenderBlockHighlight(BlockPos target, Vec3 camera,
            PoseStack poseStack, OutlineSink sink) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null || target == null || sink == null) {
            return false;
        }
        BlockState targetState = level.getBlockState(target);
        BlockPos anchor = null;
        VoxelShape shape = Shapes.empty();

        if (targetState.getBlock() instanceof MachinePartBlock) {
            BlockPos master = MachineFootprint.masterPos(target, targetState);
            BlockState masterState = level.getBlockState(master);
            String machineId = pathOf(masterState);
            if (machineId != null && GEO_MACHINES.contains(machineId)) {
                anchor = master;
                shape = GeoVoxelShapeLoader.geoFullMachineShape(machineId, facingOf(masterState));
            }
        } else if (targetState.getBlock() instanceof HeavyBlastDoorBlock
                || targetState.getBlock() instanceof BlastDoorPartBlock) {
            BlockPos master = targetState.getBlock() instanceof BlastDoorPartBlock
                    ? MachineFootprint.masterPos(target, targetState) : target;
            BlockState masterState = level.getBlockState(master);
            anchor = master;
            boolean open = masterState.hasProperty(HeavyBlastDoorBlock.OPEN)
                    && masterState.getValue(HeavyBlastDoorBlock.OPEN);
            if (!open && level.getBlockEntity(master) instanceof HeavyBlastDoorBlockEntity door) {
                open = door.isOpen();
            }
            Direction facing = facingOf(masterState);
            shape = open
                    ? GeoVoxelShapeLoader.geoFullMachineShape("heavy_blast_door", "open",
                            HeavyBlastDoorBlock.OPEN_BONE_OFFSETS, facing)
                    : GeoVoxelShapeLoader.geoFullMachineShape("heavy_blast_door", facing);
        } else if (targetState.getBlock() instanceof CastIronTankBlock) {
            if (level.getBlockEntity(target) instanceof CastIronTankBlockEntity tank
                    && tank.getHeight() > 1) {
                anchor = tank.getControllerPos();
                shape = Block.box(1, 0, 1, 15, tank.getHeight() * 16.0, 15);
            }
        } else {
            BlockEntity be = level.getBlockEntity(target);
            BlockState state = targetState;
            String machineId = pathOf(state);
            if (be instanceof IMoltaMachine && machineId != null && GEO_MACHINES.contains(machineId)) {
                anchor = target;
                shape = GeoVoxelShapeLoader.geoFullMachineShape(machineId, facingOf(state));
            } else if (be instanceof HighPressureBoilerBlockEntity boiler
                    && boiler.getStructureHeight() > 0) {
                anchor = boiler.getStructureOriginPos();
                int h = boiler.getStructureHeight();
                shape = Block.box(0, 0, 0, 48, h * 16.0, 48);
            }
        }

        if (anchor == null || shape.isEmpty()) {
            return false;
        }
        double ax = anchor.getX() - camera.x;
        double ay = anchor.getY() - camera.y;
        double az = anchor.getZ() - camera.z;
        poseStack.pushPose();
        poseStack.translate(ax, ay, az);
        sink.submit(poseStack, shape, RenderTypes.lines(), OUTLINE_COLOR, OUTLINE_WIDTH, true);
        poseStack.popPose();
        return true;
    }

    private static String pathOf(BlockState state) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id != null ? id.getPath() : null;
    }

    private static Direction facingOf(BlockState state) {
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return state.getValue(HorizontalDirectionalBlock.FACING);
        }
        return Direction.NORTH;
    }
}
