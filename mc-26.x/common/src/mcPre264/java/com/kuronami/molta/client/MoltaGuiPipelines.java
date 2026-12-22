package com.kuronami.molta.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;

/** 26.3 shape: the GUI texture pipeline is a plain {@link RenderPipeline} constant. */
public final class MoltaGuiPipelines {
    private MoltaGuiPipelines() {
    }

    public static RenderPipeline guiTextured() {
        return RenderPipelines.GUI_TEXTURED;
    }
}
