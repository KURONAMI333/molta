package com.kuronami.molta.fabric.client;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import com.mojang.blaze3d.platform.Transparency;

/** 26.1.2/26.2 shape: material info takes a boolean shade flag. */
public final class MoltaFabricQuadInfo {

    private MoltaFabricQuadInfo() {
    }

    public static BakedQuad.MaterialInfo materialInfo(
            Material.Baked material, Transparency transparency, int tintIndex, int lightEmission) {
        return BakedQuad.MaterialInfo.of(material, transparency, tintIndex, true, lightEmission);
    }
}
