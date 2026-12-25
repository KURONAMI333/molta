package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.HighPressureBoilerLogic;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * High-pressure boiler monument renderer: one GeckoLib model spans the whole
 * formed 3xh x3 shell (h3/h4/h5 selected by the synced structure height)
 * while every shell cell renders invisibly. The model is centered on the
 * shell by translating in preRender BEFORE GeckoLib's own centering and
 * FACING rotation, so the internal rotateBlock pivots on the shell center
 * (no second rotation here). Light is sampled from the cell outside the
 * controller face so the monument never renders pitch black inside its own
 * light-blocking shell. The glowmask layer only shows while active.
 */
public class HighPressureBoilerMonumentRenderer extends GeoBlockRenderer<HighPressureBoilerBlockEntity> {
    private static final ResourceLocation MODEL_H3 =
            new ResourceLocation(Molta.MODID, "geo/high_pressure_boiler_monument_h3.geo.json");
    private static final ResourceLocation MODEL_H4 =
            new ResourceLocation(Molta.MODID, "geo/high_pressure_boiler_monument_h4.geo.json");
    private static final ResourceLocation MODEL_H5 =
            new ResourceLocation(Molta.MODID, "geo/high_pressure_boiler_monument_h5.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/high_pressure_boiler_monument.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/high_pressure_boiler_monument.animation.json");

    private static final GeoModel<HighPressureBoilerBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(HighPressureBoilerBlockEntity animatable) {
            return switch (animatable.getStructureHeight()) {
                case 4 -> MODEL_H4;
                case 5 -> MODEL_H5;
                default -> MODEL_H3;
            };
        }

        @Override
        public ResourceLocation getTextureResource(HighPressureBoilerBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(HighPressureBoilerBlockEntity animatable) {
            return ANIM;
        }
    };

    /** Firebox glow only while the boiler is producing steam. */
    private static final class ActiveGlowLayer extends AutoGlowingGeoLayer<HighPressureBoilerBlockEntity> {
        ActiveGlowLayer(GeoBlockRenderer<HighPressureBoilerBlockEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, HighPressureBoilerBlockEntity animatable, BakedGeoModel model,
                RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                float partialTick, int packedLight, int packedOverlay) {
            if (animatable.isActive()) {
                super.render(poseStack, animatable, model, renderType, bufferSource, buffer,
                        partialTick, packedLight, packedOverlay);
            }
        }
    }

    public HighPressureBoilerMonumentRenderer(
            net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new ActiveGlowLayer(this));
    }

    @Override
    public void defaultRender(PoseStack poseStack, HighPressureBoilerBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        if (animatable.getStructureHeight() < HighPressureBoilerLogic.MIN_HEIGHT) {
            return;
        }
        int outsideLight = packedLight;
        Level level = animatable.getLevel();
        if (level != null) {
            Direction facing = animatable.getBlockState().getValue(HighPressureBoilerControllerBlock.FACING);
            outsideLight = LevelRenderer.getLightColor(level, animatable.getBlockPos().relative(facing));
        }
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, outsideLight);
        }


    @Override
    public void preRender(PoseStack poseStack, HighPressureBoilerBlockEntity animatable, BakedGeoModel model,
            MultiBufferSource bufferSource, VertexConsumer buffer,
            boolean isReRender, float partialTick, int packedLight, int packedOverlay,
            float red, float green, float blue, float alpha) {
        if (!isReRender) {
            // Move the pivot to the shell center (super adds the half-block
            // centering, so +1.0 here lands on origin + 1.5). GeckoLib's
            // rotateBlock then rotates around the shell center.
            poseStack.translate(animatable.getOriginDx() + 1.0, animatable.getOriginDy(),
                    animatable.getOriginDz() + 1.0);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, red, green, blue, alpha);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(HighPressureBoilerBlockEntity be) {
        int height = be.getStructureHeight();
        if (height < HighPressureBoilerLogic.MIN_HEIGHT) {
            return new AABB(be.getBlockPos()).inflate(1.0);
        }
        BlockPos origin = be.getStructureOriginPos();
        return new AABB(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + 3, origin.getY() + height, origin.getZ() + 3).inflate(1.0);
        }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public boolean shouldRenderOffScreen(HighPressureBoilerBlockEntity be) {
        // The monument model spans the whole shell; cull it only by its
        // bounding box, never because the controller cell leaves the frustum.
        return true;
    }
}
