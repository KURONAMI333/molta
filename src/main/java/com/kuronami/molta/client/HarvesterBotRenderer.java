package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Harvester bot renderer: the small crop drone model with its idle, walk
 * and harvest clips.
 */
public class HarvesterBotRenderer extends GeoEntityRenderer<HarvesterBotEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/harvester_bot.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/entity/harvester_bot.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/harvester_bot.animation.json");

    private static final GeoModel<HarvesterBotEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(HarvesterBotEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(HarvesterBotEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(HarvesterBotEntity animatable) {
            return ANIM;
        }
    };

    public HarvesterBotRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.shadowRadius = 0.24F;
        this.scaleWidth = 0.64F;
        this.scaleHeight = 0.64F;
    }
}
