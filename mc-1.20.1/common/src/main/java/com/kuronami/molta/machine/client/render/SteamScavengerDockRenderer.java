package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Steam scavenger dock renderer: centered 1x1x1 GeckoLib model with the
 * deploy/idle/working/overclock animation set.
 */
public class SteamScavengerDockRenderer extends GeoBlockRenderer<SteamScavengerDockBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/steam_scavenger_dock.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/steam_scavenger_dock.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/steam_scavenger_dock.animation.json");

    private static final GeoModel<SteamScavengerDockBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamScavengerDockBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamScavengerDockBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamScavengerDockBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamScavengerDockRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    /**
     * The placed dock always has a live ScavengerBotEntity bound to it, so the
     * model's parked {@code docked_bot} bones are hidden in the world to avoid
     * drawing a duplicate bot. Item rendering keeps them visible so the dock is
     * identifiable in inventory.
     */
    @Override
    public void renderRecursively(PoseStack poseStack, SteamScavengerDockBlockEntity animatable, GeoBone bone,
            RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
            float partialTick, int packedLight, int packedOverlay,
            float red, float green, float blue, float alpha) {
        if (bone != null && bone.getName() != null && bone.getName().startsWith("docked_bot")) {
            return;
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public boolean shouldRenderOffScreen(SteamScavengerDockBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamScavengerDockBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(1.0);
        }
}
