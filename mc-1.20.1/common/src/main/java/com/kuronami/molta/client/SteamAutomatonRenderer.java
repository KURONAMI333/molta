package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Steam automaton renderer: GeckoLib model with the glowing chest grate and
 * eye lens picked up by the auto glowing layer. The glow is suppressed while
 * dormant; the retired role bones stay hidden and the shield bone shows
 * while a shield is fitted in the shield slot.
 */
public class SteamAutomatonRenderer extends GeoEntityRenderer<SteamAutomatonEntity> {

    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/steam_automaton.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/entity/steam_automaton.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/steam_automaton.animation.json");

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

    /** Glowing layer that goes dark while the automaton is dormant. */
    private static final class DormantAwareGlowLayer extends AutoGlowingGeoLayer<SteamAutomatonEntity> {
        DormantAwareGlowLayer(GeoEntityRenderer<SteamAutomatonEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, SteamAutomatonEntity animatable, BakedGeoModel model,
                RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                float partialTick, int packedLight, int packedOverlay) {
            if (!animatable.isDormant()) {
                super.render(poseStack, animatable, model, renderType, bufferSource, buffer,
                        partialTick, packedLight, packedOverlay);
            }
        }
    }

    public SteamAutomatonRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.addRenderLayer(new DormantAwareGlowLayer(this));
        this.shadowRadius = 0.55F;
    }

    @Override
    public void preRender(PoseStack poseStack, SteamAutomatonEntity animatable, BakedGeoModel model,
            MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
            int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, red, green, blue, alpha);
        model.getBone("steam_level").ifPresent(bone -> {
            int max = animatable.getMaxSteamMb();
            float ratio = max <= 0 ? 0.0F
                    : Math.max(0.0F, Math.min(1.0F, animatable.getSteamMb() / (float) max));
            bone.setHidden(ratio <= 0.01F);
            bone.setScaleY(ratio);
        });
        model.getBone("stoker_shovel").ifPresent(bone -> bone.setHidden(true));
        model.getBone("porter_harness").ifPresent(bone -> bone.setHidden(true));
        model.getBone("drill_arm").ifPresent(bone -> bone.setHidden(true));
        model.getBone("brass_buckler").ifPresent(bone -> bone.setHidden(!animatable.hasShield()));
    }
}
