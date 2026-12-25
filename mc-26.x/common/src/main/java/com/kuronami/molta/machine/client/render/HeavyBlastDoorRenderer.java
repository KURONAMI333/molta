package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * Heavy blast door renderer: GeckoLib model, pipe sockets, and a 3x3x1
 * render bound that is always submitted (the sliding leaves must never be
 * frustum-culled mid-travel).
 */
public class HeavyBlastDoorRenderer extends AbstractMoltaBlockRenderer<HeavyBlastDoorBlockEntity> {

    public HeavyBlastDoorRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "heavy_blast_door", false, false, HeavyBlastDoorBlock.FACING);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "heavy_blast_door",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(HeavyBlastDoorBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : HeavyBlastDoorBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
