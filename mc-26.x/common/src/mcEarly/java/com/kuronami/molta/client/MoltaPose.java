package com.kuronami.molta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * 26.1.2/26.2 shape: {@link PoseStack} accepts quaternions, so the axis
 * rotation goes through {@code mulPose}.
 */
public final class MoltaPose {

    private MoltaPose() {
    }

    public static void rotate(PoseStack poseStack, Axis axis, float degrees) {
        poseStack.mulPose(axis.rotationDegrees(degrees));
    }
}
