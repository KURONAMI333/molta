package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.ScavengerBotEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Scavenger bot renderer: GeckoLib model with idle/walk/pickup animations.
 */
public class ScavengerBotRenderer extends GeoEntityRenderer<ScavengerBotEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/scavenger_bot.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/entity/scavenger_bot.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/scavenger_bot.animation.json");

    private static final GeoModel<ScavengerBotEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(ScavengerBotEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(ScavengerBotEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(ScavengerBotEntity animatable) {
            return ANIM;
        }
    };

    public ScavengerBotRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.shadowRadius = 0.22F;
        this.scaleWidth = 0.62F;
        this.scaleHeight = 0.62F;
    }
}
