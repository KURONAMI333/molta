package com.kuronami.molta.client;

import net.minecraft.client.gui.GuiPipeline;

/** 26.4 shape: GUI drawing takes a {@link GuiPipeline} handle instead of a raw pipeline. */
public final class MoltaGuiPipelines {
    private MoltaGuiPipelines() {
    }

    public static GuiPipeline guiTextured() {
        return GuiPipeline.TEXTURED;
    }
}
