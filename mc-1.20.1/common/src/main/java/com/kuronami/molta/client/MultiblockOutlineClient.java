package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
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
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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

    private MultiblockOutlineClient() {
    }

    /**
     * Draws a full multiblock outline when aiming at an eligible Molta machine.
     *
     * @return {@code true} if the custom outline was rendered and vanilla's single-block outline should be skipped
     */
    public static boolean onRenderBlockHighlight(BlockPos target, Vec3 camera,
            PoseStack poseStack, MultiBufferSource buffers) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null || target == null) {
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
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        double ax = anchor.getX() - camera.x;
        double ay = anchor.getY() - camera.y;
        double az = anchor.getZ() - camera.z;
        PoseStack.Pose pose = poseStack.last();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            lines.vertex(pose.pose(), (float) (ax + x1), (float) (ay + y1), (float) (az + z1))
                    .color(0.0F, 0.0F, 0.0F, 0.4F).normal(pose.normal(), 1.0F, 0.0F, 0.0F).endVertex();
            lines.vertex(pose.pose(), (float) (ax + x2), (float) (ay + y2), (float) (az + z2))
                    .color(0.0F, 0.0F, 0.0F, 0.4F).normal(pose.normal(), 1.0F, 0.0F, 0.0F).endVertex();
        });
        return true;
    }

    private static String pathOf(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id != null ? id.getPath() : null;
    }

    private static Direction facingOf(BlockState state) {
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return state.getValue(HorizontalDirectionalBlock.FACING);
        }
        return Direction.NORTH;
    }
}
