package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.client.MachineItemRenderer;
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
public class CrucibleMelterRenderer extends GeoBlockRenderer<CrucibleMelterBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/crucible_melter.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/crucible_melter.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/crucible_melter.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<CrucibleMelterBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(CrucibleMelterBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(CrucibleMelterBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(CrucibleMelterBlockEntity animatable) {
            return ANIM;
        }
    };

    public CrucibleMelterRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void defaultRender(PoseStack poseStack, CrucibleMelterBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        renderSockets(animatable, poseStack, bufferSource);
        MachineFluidRenderer.renderFluidBox(poseStack, bufferSource,
                animatable.getOutputTank().getFluidInTank(0), CrucibleMelterBlockEntity.TANK_CAPACITY_MB,
                4.2F / 16.0F, 28.5F / 16.0F, 30.2F / 16.0F, 4.2F / 16.0F, 11.8F / 16.0F, 11.8F / 16.0F, packedLight);
        float timeTicks = animatable.getLevel() != null
                ? animatable.getLevel().getGameTime() + partialTick : partialTick;
        MachineItemRenderer.renderFloatingWorkpiece(poseStack, bufferSource,
                animatable.getInventory().getStackInSlot(0), animatable.getLevel(),
                8.0F / 16.0F, 30.0F / 16.0F, 8.0F / 16.0F, 0.40F, timeTicks,
                animatable.getBlockState().getValue(CrucibleMelterBlock.FACING), packedLight, OverlayTexture.NO_OVERLAY);
        updateLoopSound(animatable);
        }


    private void renderSockets(CrucibleMelterBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(CrucibleMelterBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "crucible_melter",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(CrucibleMelterBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.ALLOY_CHURN_LOOP.get(), 0.17F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(CrucibleMelterBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CrucibleMelterBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : CrucibleMelterBlock.FOOTPRINT.worldOffsets(dir)) {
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
