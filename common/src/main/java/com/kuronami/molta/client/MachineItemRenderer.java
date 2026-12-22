package com.kuronami.molta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Draws a workpiece item inside a machine, in the machine's north-facing
 * model frame. Coordinates are block-local fractions of the controller
 * block (the pose stack sits at the block origin, unrotated); the point
 * is rotated to the machine facing around the block centre exactly like
 * {@link MachineFluidRenderer#renderFluidBoxRotated}.
 */
public final class MachineItemRenderer {

    private MachineItemRenderer() {
    }

    /** A flat workpiece lying on a machine surface. */
    public static void renderFlatWorkpiece(PoseStack poseStack, MultiBufferSource bufferSource,
            ItemStack stack, @Nullable Level level, float x, float y, float z, float scale,
            @Nullable Direction facing, int packedLight, int packedOverlay) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        float[] rotated = rotatePoint(x, z, facing);
        poseStack.pushPose();
        poseStack.translate(rotated[0], y, rotated[1]);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingYaw(facing)));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        poseStack.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
                packedLight, packedOverlay, poseStack, bufferSource, level, 0);
        poseStack.popPose();
    }

    /** An upright floating workpiece that bobs and slowly spins above a machine. */
    public static void renderFloatingWorkpiece(PoseStack poseStack, MultiBufferSource bufferSource,
            ItemStack stack, @Nullable Level level, float x, float y, float z, float scale,
            float timeTicks, @Nullable Direction facing, int packedLight, int packedOverlay) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        float[] rotated = rotatePoint(x, z, facing);
        float bobY = y + (float) Math.sin(timeTicks * 0.12F) * 0.03F;
        float spin = (timeTicks * 2.5F) % 360.0F;
        poseStack.pushPose();
        poseStack.translate(rotated[0], bobY, rotated[1]);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingYaw(facing)));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
                packedLight, packedOverlay, poseStack, bufferSource, level, 0);
        poseStack.popPose();
    }

    private static float[] rotatePoint(float x, float z, @Nullable Direction facing) {
        if (facing == null) {
            return new float[] {x, z};
        }
        return switch (facing) {
            case EAST -> new float[] {1.0F - z, x};
            case SOUTH -> new float[] {1.0F - x, 1.0F - z};
            case WEST -> new float[] {z, 1.0F - x};
            default -> new float[] {x, z};
        };
    }

    private static float facingYaw(@Nullable Direction facing) {
        if (facing == null) {
            return 0.0F;
        }
        return switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }
}
