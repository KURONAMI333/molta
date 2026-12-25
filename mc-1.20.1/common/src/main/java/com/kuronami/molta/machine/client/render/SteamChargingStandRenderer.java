package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import com.mojang.math.Axis;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Steam charging stand renderer: GeckoLib model with glow layer and pipe sockets. */
public class SteamChargingStandRenderer extends GeoBlockRenderer<SteamChargingStandBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/steam_charging_stand.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/steam_charging_stand.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/steam_charging_stand.animation.json");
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
    }

    @Override
    public void defaultRender(PoseStack poseStack, SteamChargingStandBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        renderDocked(animatable, partialTick, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
        renderSockets(animatable, poseStack, bufferSource);
        }


    /** Draws the docked backtank / chestplate in the middle of the two-cell open bay. */
    private void renderDocked(SteamChargingStandBlockEntity animatable, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ItemStack docked = animatable.getDocked();
        if (docked.isEmpty()) {
            return;
        }
        Direction facing = animatable.getBlockState().getValue(SteamChargingStandBlock.FACING);
        float time = animatable.getLevel() == null ? 0.0F
                : animatable.getLevel().getGameTime() + partialTick;
        float bob = animatable.isActive() ? (float) Math.sin(time * 0.12F) * 0.04F : 0.0F;
        float[] point = rotatePoint(0.5F, 0.45F, facing);
        poseStack.pushPose();
        poseStack.translate(point[0], 1.02D + bob, point[1]);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingYaw(facing)));
        poseStack.scale(0.78F, 0.78F, 0.78F);
        Minecraft.getInstance().getItemRenderer().renderStatic(docked, ItemDisplayContext.FIXED,
                packedLight, packedOverlay, poseStack, bufferSource, animatable.getLevel(), 0);
        poseStack.popPose();
    }

    private static float[] rotatePoint(float x, float z, Direction facing) {
        return switch (facing) {
            case EAST -> new float[] {1.0F - z, x};
            case SOUTH -> new float[] {1.0F - x, 1.0F - z};
            case WEST -> new float[] {z, 1.0F - x};
            default -> new float[] {x, z};
        };
    }

    private static float facingYaw(Direction facing) {
        return switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }

    private void renderSockets(SteamChargingStandBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(SteamChargingStandBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "steam_charging_stand",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(SteamChargingStandBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamChargingStandBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1).inflate(1.0);
        }
}
