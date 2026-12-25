package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.SidePortBlock;
import com.kuronami.molta.registry.blockentity.SidePortBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * Steam boiler renderer: GeckoLib model with pipe sockets from the
 * machine-socket data.
 */
public class SidePortRenderer extends AbstractMoltaBlockRenderer<SidePortBlockEntity> {

    public SidePortRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "side_port", false, false, SidePortBlock.FACING);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level == null) {
            return;
        }
        MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "side_port",
                state.blockPos, state.facing, state.level, poseStack, collector, state.lightCoords);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SidePortBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1).inflate(1.0);
    }
}
