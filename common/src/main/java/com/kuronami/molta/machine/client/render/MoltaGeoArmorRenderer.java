package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 3D armor renderer for one Molta armor set. The model lives at
 * {@code geo/<armorId>.geo.json}, the texture at {@code textures/armor/<armorId>.png}
 * and the animations at {@code animations/<armorId>.animation.json}. With
 * {@code glowing} the emissive layer draws {@code <armorId>_glowmask.png} on top.
 */
public class MoltaGeoArmorRenderer<T extends Item & GeoItem> extends GeoArmorRenderer<T> {

    private static final class ArmorModel<T extends Item & GeoItem> extends GeoModel<T> {
        private final ResourceLocation model;
        private final ResourceLocation texture;
        private final ResourceLocation animation;

        private ArmorModel(String armorId) {
            this.model = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/" + armorId + ".geo.json");
            this.texture = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/armor/" + armorId + ".png");
            this.animation = ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                    "animations/" + armorId + ".animation.json");
        }

        @Override
        public ResourceLocation getModelResource(T animatable) {
            return model;
        }

        @Override
        public ResourceLocation getTextureResource(T animatable) {
            return texture;
        }

        @Override
        public ResourceLocation getAnimationResource(T animatable) {
            return animation;
        }
    }

    public MoltaGeoArmorRenderer(String armorId, boolean glowing) {
        super(new ArmorModel<>(armorId));
        if (glowing) {
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }
}
