package com.kuronami.molta.machine.client.render;

import com.geckolib.renderer.base.RenderPassInfo;
import com.kuronami.molta.registry.block.SteamBreakerBlock;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/**
 * Steam breaker renderer: GeckoLib model; facing rotation comes from the
 * block's FACING property and the work/idle phase from the block entity.
 */
public class SteamBreakerRenderer extends AbstractMoltaBlockRenderer<SteamBreakerBlockEntity> {

    public SteamBreakerRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "steam_breaker", false, false, SteamBreakerBlock.FACING);
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<MoltaBlockRenderState> renderPassInfo) {
        Direction facing = renderPassInfo.renderState().facing;
        // The GeckoLib pivot is at the block edge; shift to the block centre before
        // pitching UP/DOWN so the model stays inside the 1x1x1 block.
        if (facing == Direction.UP || facing == Direction.DOWN) {
            PoseStack poseStack = renderPassInfo.poseStack();
            poseStack.translate(0.0, 0.5, 0.0);
            com.kuronami.molta.client.MoltaPose.rotate(poseStack, Axis.XP, facing == Direction.UP ? 90.0F : -90.0F);
            poseStack.translate(0.0, -0.5, 0.0);
        } else {
            super.adjustRenderPose(renderPassInfo);
        }
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamBreakerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
