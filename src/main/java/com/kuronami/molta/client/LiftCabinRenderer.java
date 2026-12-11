package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.LiftCabinEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Steam lift cabin renderer: GeckoLib model with idle/move animations.
 */
public class LiftCabinRenderer extends GeoEntityRenderer<LiftCabinEntity> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_lift_cabin.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/entity/steam_lift_cabin.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_lift_cabin.animation.json");

    private static final GeoModel<LiftCabinEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(LiftCabinEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(LiftCabinEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(LiftCabinEntity animatable) {
            return ANIM;
        }
    };

    public LiftCabinRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
    }
}
