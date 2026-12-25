package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Steam breaker renderer: GeckoLib model; facing rotation comes from the
 * block's FACING property and the work/idle phase from the block entity.
 */
public class SteamBreakerRenderer extends GeoBlockRenderer<SteamBreakerBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_breaker.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_breaker.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_breaker.animation.json");

    private static final GeoModel<SteamBreakerBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamBreakerBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamBreakerBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamBreakerBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamBreakerRenderer(
            net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    protected void rotateBlock(Direction facing, PoseStack poseStack) {
        // GeckoLib pivots at (0.5, 0, 0.5); shift to block centre before pitching UP/DOWN
        // so the model stays inside the 1x1x1 block instead of sinking half a block down.
        if (facing == Direction.UP) {
            poseStack.translate(0.0, 0.5, 0.0);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.translate(0.0, -0.5, 0.0);
        } else if (facing == Direction.DOWN) {
            poseStack.translate(0.0, 0.5, 0.0);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.translate(0.0, -0.5, 0.0);
        } else {
            super.rotateBlock(facing, poseStack);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(SteamBreakerBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamBreakerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
