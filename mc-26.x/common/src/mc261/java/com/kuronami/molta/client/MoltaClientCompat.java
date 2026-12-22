package com.kuronami.molta.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * 26.1.2 bridge for client APIs that 26.2/26.3 reshaped. The 26.2 and 26.3+
 * counterparts live in {@code src/mc262/java} and {@code src/mc263Plus/java}.
 */
public final class MoltaClientCompat {

    private MoltaClientCompat() {
    }

    /** 26.2 moved the open screen from a {@code Minecraft} field to {@code Gui#screen()}. */
    public static Screen currentScreen() {
        return Minecraft.getInstance().screen;
    }

    /** 26.2 turned the camera field into {@code mainCamera()}. */
    public static net.minecraft.world.phys.Vec3 cameraPosition(Minecraft minecraft) {
        return minecraft.gameRenderer.getMainCamera().position();
    }

    /** 26.3 renamed {@code InputConstants.Type.KEYSYM} to {@code KEYBOARD}. */
    public static InputConstants.Type keyboardType() {
        return InputConstants.Type.KEYSYM;
    }

    /** 26.2 added shape-outline submission to the node collector. */
    public static void submitShapeOutline(
            SubmitNodeCollector collector,
            PoseStack poseStack,
            VoxelShape shape,
            RenderType renderType,
            int color,
            float width,
            boolean afterTerrain) {
        collector.submitCustomGeometry(poseStack, renderType, (pose, buffer) ->
                shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                    Vector3f normal = new Vector3f(
                            (float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
                    buffer.addVertex(pose, (float) x1, (float) y1, (float) z1)
                            .setColor(color).setNormal(pose, normal).setLineWidth(width);
                    buffer.addVertex(pose, (float) x2, (float) y2, (float) z2)
                            .setColor(color).setNormal(pose, normal).setLineWidth(width);
                }));
    }
}
