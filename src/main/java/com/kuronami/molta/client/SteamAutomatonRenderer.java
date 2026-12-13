package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Steam automaton renderer: GeckoLib model with the glowing chest grate and
 * eye lens picked up by the auto glowing layer.
 */
public class SteamAutomatonRenderer extends GeoEntityRenderer<SteamAutomatonEntity> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_automaton.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/entity/steam_automaton.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_automaton.animation.json");

    private static final GeoModel<SteamAutomatonEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamAutomatonEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamAutomatonEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamAutomatonEntity animatable) {
            return ANIM;
        }
    };

    public SteamAutomatonRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0.55F;
    }
}
