package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Steam charging stand renderer: GeckoLib model with docked item rendering and pipe sockets. */
public class SteamChargingStandRenderer extends AbstractMoltaBlockRenderer<SteamChargingStandBlockEntity> {

    public SteamChargingStandRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "steam_charging_stand", false, false, SteamChargingStandBlock.FACING);
    }

    @Override
    protected void extractExtra(SteamChargingStandBlockEntity animatable, MoltaBlockRenderState state,
            float partialTick) {
        ItemStack docked = animatable.getDocked();
        extractWorkpiece(docked, state.level, state.workpiece);
        state.hasWorkpiece = docked != null && !docked.isEmpty();
        float time = state.level == null ? 0.0F : state.level.getGameTime() + partialTick;
        state.customFloat = animatable.isActive() ? (float) Math.sin(time * 0.12F) * 0.04F : 0.0F;
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.hasWorkpiece) {
            // Draws the docked backtank / chestplate in the middle of the two-cell open bay.
            float[] point = rotatePoint(0.5F, 0.45F, state.facing);
            poseStack.pushPose();
            poseStack.translate(point[0], 1.02D + state.customFloat, point[1]);
            com.kuronami.molta.client.MoltaPose.rotate(poseStack, Axis.YP, facingYaw(state.facing));
            poseStack.scale(0.78F, 0.78F, 0.78F);
            state.workpiece.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        if (state.level == null) {
            return;
        }
        MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "steam_charging_stand",
                state.blockPos, state.facing, state.level, poseStack, collector, state.lightCoords);
    }

    private static float[] rotatePoint(float x, float z, Direction facing) {
        return switch (facing) {
            case EAST -> new float[] {1.0F - z, x};
            case SOUTH -> new float[] {1.0F - x, 1.0F - z};
            case WEST -> new float[] {z, 1.0F - x};
            default -> new float[] {x, z};
        };
    }

    private static float facingYaw(Direction facing) {
        return switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamChargingStandBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1).inflate(0.5);
    }
}
