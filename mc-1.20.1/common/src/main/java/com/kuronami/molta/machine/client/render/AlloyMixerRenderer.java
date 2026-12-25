package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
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
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Steam crusher renderer: GeckoLib model, pipe sockets, and the steam
 * machine loop while active.
 */
public class AlloyMixerRenderer extends GeoBlockRenderer<AlloyMixerBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/alloy_mixer.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/alloy_mixer.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/alloy_mixer.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<AlloyMixerBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(AlloyMixerBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(AlloyMixerBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(AlloyMixerBlockEntity animatable) {
            return ANIM;
        }
    };

    public AlloyMixerRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void defaultRender(PoseStack poseStack, AlloyMixerBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        Direction facing = animatable.getBlockState().getValue(AlloyMixerBlock.FACING);
        Direction rightDir = facing.getClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        poseStack.popPose();
        MachineFluidRenderer.renderFluidBoxRotated(poseStack, bufferSource,
                animatable.displayFluid(), AlloyMixerBlockEntity.TANK_CAPACITY_MB,
                6.5F / 16.0F, 28.0F / 16.0F, 29.6F / 16.0F, 3.5F / 16.0F, 25.5F / 16.0F, 12.5F / 16.0F, packedLight,
                facing);
        renderSockets(animatable, poseStack, bufferSource);
        updateLoopSound(animatable);
        }


    private void renderSockets(AlloyMixerBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(AlloyMixerBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "alloy_mixer",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(AlloyMixerBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.ALLOY_CHURN_LOOP.get(), 0.17F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(AlloyMixerBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(AlloyMixerBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : AlloyMixerBlock.FOOTPRINT.worldOffsets(dir)) {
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
