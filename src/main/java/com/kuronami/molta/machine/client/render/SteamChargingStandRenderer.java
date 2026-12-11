package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.neoforge.MachineClientNeoForge;
import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Steam charging stand renderer: GeckoLib model with glow layer and pipe sockets. */
public class SteamChargingStandRenderer extends GeoBlockRenderer<SteamChargingStandBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_charging_stand.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_charging_stand.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_charging_stand.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<SteamChargingStandBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamChargingStandBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamChargingStandBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamChargingStandBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamChargingStandRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(SteamChargingStandBlockEntity animatable, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        renderSockets(animatable, poseStack, bufferSource);
    }

    private void renderSockets(SteamChargingStandBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(SteamChargingStandBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientNeoForge.socketStore(), DETECTOR, "steam_charging_stand",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SteamChargingStandBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1).inflate(0.5);
    }
}
