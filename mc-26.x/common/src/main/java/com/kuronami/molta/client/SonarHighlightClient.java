package com.kuronami.molta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Client-side ore outlines from a sonar ping: gold boxes through blocks for a few seconds. */
public final class SonarHighlightClient {

    private static final VoxelShape OUTLINE_BOX = Shapes.box(
            -0.002D, -0.002D, -0.002D, 1.002D, 1.002D, 1.002D);
    private static final int OUTLINE_COLOR = ARGB.colorFromFloat(0.9F, 1.0F, 0.75F, 0.25F);
    private static final float OUTLINE_WIDTH = 2.0F;

    private static List<BlockPos> positions = List.of();
    private static long expiryTick;

    private SonarHighlightClient() {
    }

    /** Stores a fresh highlight set (called from the network handler, main thread). */
    public static void accept(List<BlockPos> newPositions, int durationTicks) {
        positions = newPositions == null ? List.of() : List.copyOf(newPositions);
        Minecraft minecraft = Minecraft.getInstance();
        long now = minecraft.level != null ? minecraft.level.getGameTime() : 0L;
        expiryTick = now + Math.max(0, durationTicks);
    }

    public static void onRenderAfterTranslucent(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || positions.isEmpty()
                || minecraft.level.getGameTime() > expiryTick) {
            positions = List.of();
            return;
        }
        for (BlockPos pos : positions) {
            double bx = pos.getX() - camera.x;
            double by = pos.getY() - camera.y;
            double bz = pos.getZ() - camera.z;
            poseStack.pushPose();
            poseStack.translate(bx, by, bz);
            MoltaClientCompat.submitShapeOutline(collector, poseStack, OUTLINE_BOX, RenderTypes.lines(),
                    OUTLINE_COLOR, OUTLINE_WIDTH, true);
            poseStack.popPose();
        }
    }
}
