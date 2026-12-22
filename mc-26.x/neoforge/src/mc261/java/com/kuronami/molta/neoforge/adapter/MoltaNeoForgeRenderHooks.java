package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.CustomBlockOutlineRenderer;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * 26.1.2 shape of the client render hooks: the camera is read through the
 * getter and custom outlines draw into a vertex buffer.
 */
public final class MoltaNeoForgeRenderHooks {

    private MoltaNeoForgeRenderHooks() {
    }

    public static Vec3 cameraPosition(Minecraft minecraft) {
        return minecraft.gameRenderer.getMainCamera().position();
    }

    public static void registerOutline(ExtractBlockOutlineRenderStateEvent event, Vec3 cameraPos) {
        event.addCustomRenderer(new CustomBlockOutlineRenderer() {
            @Override
            public boolean render(BlockOutlineRenderState renderState,
                    MultiBufferSource.BufferSource buffer, PoseStack poseStack,
                    boolean translucentPass, LevelRenderState levelRenderState) {
                return com.kuronami.molta.client.MultiblockOutlineClient.onRenderBlockHighlight(
                        event.getBlockPos(), cameraPos, poseStack,
                        (stack, shape, renderType, color, width, afterTerrain) ->
                                ShapeRenderer.renderShape(poseStack,
                                        buffer.getBuffer(renderType), shape,
                                        0.0D, 0.0D, 0.0D, color, width));
            }
        });
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Molta.MODID, path);
    }
}
