package com.kuronami.molta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * 26.3+ shape: {@link PoseStack} dropped the quaternion overload in favour of
 * {@code rotateDegrees}.
 */
public final class MoltaPose {

    private MoltaPose() {
    }

    public static void rotate(PoseStack poseStack, Axis axis, float degrees) {
        poseStack.rotateDegrees(axis, degrees);
    }
}
