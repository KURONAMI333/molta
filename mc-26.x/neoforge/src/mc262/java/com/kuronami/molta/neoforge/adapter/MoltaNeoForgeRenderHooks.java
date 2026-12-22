package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.CustomBlockOutlineRenderer;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * 26.2 shape of the client render hooks: the camera is a method and custom
 * outlines submit into the node collector.
 */
public final class MoltaNeoForgeRenderHooks {

    private MoltaNeoForgeRenderHooks() {
    }

    public static Vec3 cameraPosition(Minecraft minecraft) {
        return minecraft.gameRenderer.mainCamera().position();
    }

    public static void registerOutline(ExtractBlockOutlineRenderStateEvent event, Vec3 cameraPos) {
        event.addCustomRenderer(new CustomBlockOutlineRenderer() {
            @Override
            public boolean render(BlockOutlineRenderState renderState,
                    SubmitNodeCollector submitNodeCollector, PoseStack poseStack,
                    LevelRenderState levelRenderState) {
                return com.kuronami.molta.client.MultiblockOutlineClient.onRenderBlockHighlight(
                        event.getBlockPos(), cameraPos, poseStack, submitNodeCollector);
            }
        });
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Molta.MODID, path);
    }
}
