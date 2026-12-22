package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Steam drone renderer: GeckoLib model and animations (idle / fly) with
 * smooth yaw rotation between the previous and current entity yaw.
 */
public class SteamDroneRenderer extends GeoEntityRenderer<SteamDroneEntity> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_drone.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/entity/steam_drone.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_drone.animation.json");

    private static final GeoModel<SteamDroneEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamDroneEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamDroneEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamDroneEntity animatable) {
            return ANIM;
        }
    };

    public SteamDroneRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.shadowRadius = 0.4F;
    }

    @Override
    protected void applyRotations(SteamDroneEntity animatable, PoseStack poseStack,
            float ageInTicks, float rotationYaw, float partialTick, float scale) {
        float yaw = Mth.rotLerp(partialTick, animatable.yRotO, animatable.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
    }
}
