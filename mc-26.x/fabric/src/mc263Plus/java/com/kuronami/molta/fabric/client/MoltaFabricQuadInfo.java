package com.kuronami.molta.fabric.client;

import com.mojang.blaze3d.platform.Transparency;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;

/** 26.3+ shape: material info takes a nullable shade-direction override. */
public final class MoltaFabricQuadInfo {

    private MoltaFabricQuadInfo() {
    }

    public static BakedQuad.MaterialInfo materialInfo(
            Material.Baked material, Transparency transparency, int tintIndex, int lightEmission) {
        return BakedQuad.MaterialInfo.of(material, transparency, tintIndex, null, lightEmission);
    }
}
