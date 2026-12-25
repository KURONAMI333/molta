package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Steam placer renderer: GeckoLib model; facing rotation comes from the
 * block's FACING property and work/idle phase from the block entity.
 */
public class SteamPlacerRenderer extends GeoBlockRenderer<SteamPlacerBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_placer.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_placer.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_placer.animation.json");

    private static final GeoModel<SteamPlacerBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamPlacerBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamPlacerBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamPlacerBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamPlacerRenderer(
            net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    protected void rotateBlock(Direction facing, PoseStack poseStack) {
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
    public boolean shouldRenderOffScreen(SteamPlacerBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamPlacerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
