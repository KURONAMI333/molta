package com.kuronami.molta.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;

/** 26.1.2/26.2 shape: the GUI texture pipeline is a plain {@link RenderPipeline} constant. */
public final class MoltaGuiPipelines {
    private MoltaGuiPipelines() {
    }

    public static RenderPipeline guiTextured() {
        return RenderPipelines.GUI_TEXTURED;
    }
}
