package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Steam crusher renderer: GeckoLib model, pipe sockets, and the steam
 * machine loop while active.
 */
public class SteamCrusherRenderer extends GeoBlockRenderer<SteamCrusherBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/steam_crusher.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/steam_crusher.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/steam_crusher.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<SteamCrusherBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamCrusherBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamCrusherBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamCrusherBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamCrusherRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void defaultRender(PoseStack poseStack, SteamCrusherBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        Direction facing = animatable.getBlockState().getValue(SteamCrusherBlock.FACING);
        Direction rightDir = facing.getClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        poseStack.popPose();
        renderSockets(animatable, poseStack, bufferSource);
        updateLoopSound(animatable);
        }


    private void renderSockets(SteamCrusherBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(SteamCrusherBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "steam_crusher",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(SteamCrusherBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.CRUSHER_GRIND_LOOP.get(), 0.18F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(SteamCrusherBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamCrusherBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
        }

}
