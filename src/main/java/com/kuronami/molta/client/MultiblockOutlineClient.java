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
import com.kuronami.molta.registry.blockentity.CastIronVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

import java.util.Set;

@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class MultiblockOutlineClient {

    private static final Set<String> GEO_MACHINES = Set.of(
            "steam_boiler", "magma_boiler", "steam_crusher", "steam_roller", "steam_furnace",
            "crucible_melter", "alloy_mixer", "casting_stamper", "steam_assembler", "ore_washer",
            "steam_saw", "steam_pump", "distillation_alembic", "quenching_bath", "metal_crystal_grower",
            "subterranean_bore", "steam_dynamo", "anchor_core", "subterranean_relay", "great_forge_press");

    private MultiblockOutlineClient() {
    }

    @SubscribeEvent
    public static void onRenderHighlight(RenderHighlightEvent.Block event) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null) {
            return;
        }
        BlockPos target = event.getTarget().getBlockPos();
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
            } else if (be instanceof MagmaCoreBlockEntity core && core.isFormed()
                    && core.getOrigin() != null) {
                anchor = core.getOrigin().immutable();
                shape = Block.box(0, 0, 0, Math.max(1, core.getExtX()) * 16.0,
                        Math.max(1, core.getExtY()) * 16.0, Math.max(1, core.getExtZ()) * 16.0);
            } else if (be instanceof MagmaCorePortBlockEntity port) {
                MagmaCoreBlockEntity core = port.controller();
                if (core != null && core.isFormed() && core.getOrigin() != null) {
                    anchor = core.getOrigin().immutable();
                    shape = Block.box(0, 0, 0, Math.max(1, core.getExtX()) * 16.0,
                            Math.max(1, core.getExtY()) * 16.0, Math.max(1, core.getExtZ()) * 16.0);
                }
            } else if (be instanceof CastIronVaultBlockEntity vault
                    && (vault.getWidth() > 1 || vault.getHeight() > 1)) {
                anchor = vault.getControllerPos();
                shape = Block.box(0, 0, 0, vault.getWidth() * 16.0,
                        vault.getHeight() * 16.0, vault.getWidth() * 16.0);
            }
        }

        if (anchor == null || shape.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        double ax = anchor.getX() - camera.x;
        double ay = anchor.getY() - camera.y;
        double az = anchor.getZ() - camera.z;
        PoseStack.Pose pose = poseStack.last();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            lines.addVertex(pose, (float) (ax + x1), (float) (ay + y1), (float) (az + z1))
                    .setColor(0.0F, 0.0F, 0.0F, 0.4F).setNormal(pose, 1.0F, 0.0F, 0.0F);
            lines.addVertex(pose, (float) (ax + x2), (float) (ay + y2), (float) (az + z2))
                    .setColor(0.0F, 0.0F, 0.0F, 0.4F).setNormal(pose, 1.0F, 0.0F, 0.0F);
        });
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
