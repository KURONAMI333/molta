package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;

/** 26.3+ shape: baked materials come from the material baker. */
public final class MoltaNeoForgeBaking {

    private MoltaNeoForgeBaking() {
    }

    public static Material.Baked bakedMaterial(ModelEvent.ModifyBakingResult event, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(Molta.MODID, path);
        String name = path.substring(path.lastIndexOf('/') + 1);
        return event.getMaterialBaker().get(new Material(id), () -> name);
    }
}
