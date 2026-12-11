package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.GaugeDialBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Gauge dial renderer: the {@code needle} bone rotation follows the synced
 * fill ratio (0 = +2.35 rad, 1 = -2.35 rad).
 */
public class GaugeDialRenderer extends GeoBlockRenderer<GaugeDialBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/gauge_dial.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/gauge_dial.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/gauge_dial.animation.json");

    private static final float NEEDLE_MIN = 2.35F;
    private static final float NEEDLE_MAX = -2.35F;

    private static final GeoModel<GaugeDialBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(GaugeDialBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(GaugeDialBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(GaugeDialBlockEntity animatable) {
            return ANIM;
        }
    };

    public GaugeDialRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void preRender(PoseStack poseStack, GaugeDialBlockEntity animatable, BakedGeoModel model,
            net.minecraft.client.renderer.MultiBufferSource bufferSource, VertexConsumer buffer,
            boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, colour);
        float fill = Math.max(0.0F, Math.min(1.0F, animatable.getFillRatio()));
        float rotZ = NEEDLE_MIN + (NEEDLE_MAX - NEEDLE_MIN) * fill;
        model.getBone("needle").ifPresent(bone -> bone.setRotZ(rotZ));
    }
}
