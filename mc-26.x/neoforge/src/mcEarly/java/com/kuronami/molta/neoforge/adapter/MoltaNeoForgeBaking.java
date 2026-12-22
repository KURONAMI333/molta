package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;

/** 26.1.2/26.2 shape: baked materials come from the texture getter. */
public final class MoltaNeoForgeBaking {

    private MoltaNeoForgeBaking() {
    }

    public static Material.Baked bakedMaterial(ModelEvent.ModifyBakingResult event, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(Molta.MODID, path);
        return new Material.Baked(event.getTextureGetter().apply(id), false);
    }
}
