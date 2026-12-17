package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Steam automaton renderer: GeckoLib model with the glowing chest grate and
 * eye lens picked up by the auto glowing layer. The glow is suppressed while
 * dormant, and the stoker shovel bone shows only with the attachment fitted.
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

    /** Renders the porter's carried load inside the back basket. */
    private static final class PorterCargoLayer extends GeoRenderLayer<SteamAutomatonEntity> {
        PorterCargoLayer(GeoEntityRenderer<SteamAutomatonEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, SteamAutomatonEntity animatable, BakedGeoModel model,
                RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                float partialTick, int packedLight, int packedOverlay) {
            if (!animatable.hasPorterHarness()) {
                return;
            }
            ItemStack carried = animatable.getCarriedStack();
            if (carried.isEmpty()) {
                return;
            }
            model.getBone("porter_harness").ifPresent(bone -> {
                poseStack.pushPose();
                // Bedrock +Z (back basket center at y=12.5, z=7.5) maps to -Z in GeckoLib entity poseStack.
                poseStack.translate(0.0D, 12.5D / 16.0D, -7.5D / 16.0D);
                poseStack.scale(0.55F, 0.55F, 0.55F);
                net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(carried, ItemDisplayContext.FIXED,
                        packedLight, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                        poseStack, bufferSource, animatable.level(), 0);
                poseStack.popPose();
            });
        }
    }

    public SteamAutomatonRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        GeoRenderLayer<SteamAutomatonEntity> glow = new DormantAwareGlowLayer(this);
        this.addRenderLayer(glow);
        this.addRenderLayer(new PorterCargoLayer(this));
        this.shadowRadius = 0.55F;
    }

    @Override
    public void preRender(PoseStack poseStack, SteamAutomatonEntity animatable, BakedGeoModel model,
            MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
            int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, colour);
        model.getBone("steam_level").ifPresent(bone -> {
            int max = animatable.getMaxSteamMb();
            float ratio = max <= 0 ? 0.0F
                    : Math.max(0.0F, Math.min(1.0F, animatable.getSteamMb() / (float) max));
            bone.setHidden(ratio <= 0.01F);
            bone.setScaleY(ratio);
        });
        model.getBone("stoker_shovel").ifPresent(bone -> bone.setHidden(!animatable.hasStokerShovel()));
        model.getBone("porter_harness").ifPresent(bone -> bone.setHidden(!animatable.hasPorterHarness()));
        model.getBone("drill_arm").ifPresent(bone -> bone.setHidden(!animatable.hasDrillArm()));
        model.getBone("brass_buckler").ifPresent(bone -> bone.setHidden(!animatable.hasBrassBuckler()));
    }
}
