package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import com.geckolib.animatable.GeoItem;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoArmorRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

/**
 * GeckoLib 3D armor renderer for one Molta armor set. The model lives at
 * {@code geckolib/models/<armorId>.geo.json}, the texture at
 * {@code textures/armor/<armorId>.png} and the animations at
 * {@code geckolib/animations/<armorId>.animation.json}. With {@code glowing}
 * the emissive layer draws {@code <armorId>_glowmask.png} on top.
 */
public class MoltaGeoArmorRenderer<T extends Item & GeoItem, R extends HumanoidRenderState & GeoRenderState>
        extends GeoArmorRenderer<T, R> {

    private static final class ArmorModel<T extends Item & GeoItem> extends GeoModel<T> {
        private final Identifier model;
        private final Identifier texture;
        private final Identifier animation;

        private ArmorModel(String armorId) {
            this.model = Identifier.fromNamespaceAndPath(Molta.MODID, armorId);
            this.texture = Identifier.fromNamespaceAndPath(Molta.MODID, "textures/armor/" + armorId + ".png");
            this.animation = Identifier.fromNamespaceAndPath(Molta.MODID, armorId);
        }

        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return model;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return texture;
        }

        @Override
        public Identifier getAnimationResource(T animatable) {
            return animation;
        }
    }

    public MoltaGeoArmorRenderer(String armorId, boolean glowing) {
        super(new ArmorModel<>(armorId));
        if (glowing) {
            this.withRenderLayer(new AutoGlowingGeoLayer<T, RenderData, R>(this));
        }
    }
}
