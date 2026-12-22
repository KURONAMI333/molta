package com.kuronami.molta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Client-side ore outlines from a sonar ping: gold boxes through blocks for a few seconds. */
public final class SonarHighlightClient {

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

    public static void onRenderAfterTranslucent(PoseStack poseStack, Vec3 camera) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || positions.isEmpty()
                || minecraft.level.getGameTime() > expiryTick) {
            positions = List.of();
            return;
        }
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        RenderType lineType = RenderType.lines();
        VertexConsumer lines = buffers.getBuffer(lineType);
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.lineWidth(2.0F);
        for (BlockPos pos : positions) {
            double bx = pos.getX() - camera.x;
            double by = pos.getY() - camera.y;
            double bz = pos.getZ() - camera.z;
            LevelRenderer.renderLineBox(poseStack, lines, bx - 0.002D, by - 0.002D, bz - 0.002D,
                    bx + 1.002D, by + 1.002D, bz + 1.002D, 1.0F, 0.75F, 0.25F, 0.9F);
        }
        buffers.endBatch(lineType);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.lineWidth(1.0F);
    }
}
