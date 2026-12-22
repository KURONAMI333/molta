package com.kuronami.molta.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 26.3+ bridge for client APIs shared by 26.3 and 26.4.
 */
public final class MoltaClientCompat {

    private MoltaClientCompat() {
    }

    public static Screen currentScreen() {
        return Minecraft.getInstance().gui.screen();
    }

    public static net.minecraft.world.phys.Vec3 cameraPosition(Minecraft minecraft) {
        return minecraft.gameRenderer.mainCamera().position();
    }

    public static InputConstants.Type keyboardType() {
        return InputConstants.Type.KEYBOARD;
    }

    public static void submitShapeOutline(
            SubmitNodeCollector collector,
            PoseStack poseStack,
            VoxelShape shape,
            RenderType renderType,
            int color,
            float width,
            boolean afterTerrain) {
        collector.submitShapeOutline(poseStack, shape, renderType, color, width, afterTerrain);
    }
}
