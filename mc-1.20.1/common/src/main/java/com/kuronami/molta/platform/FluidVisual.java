package com.kuronami.molta.platform;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * Loader-neutral visual description for a fluid (still/flowing textures and ARGB tint).
 */
public record FluidVisual(ResourceLocation stillTexture, ResourceLocation flowTexture, int argbTint) {

    public FluidVisual {
        Objects.requireNonNull(stillTexture, "stillTexture");
        Objects.requireNonNull(flowTexture, "flowTexture");
    }
}
