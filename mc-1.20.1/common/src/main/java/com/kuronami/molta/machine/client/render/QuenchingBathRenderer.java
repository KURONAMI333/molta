package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.client.MachineItemRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Quenching bath renderer: GeckoLib model, pipe sockets, and the steam
 * machine loop while active. No glow layer (no glowmask texture).
 */
public class QuenchingBathRenderer extends GeoBlockRenderer<QuenchingBathBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/quenching_bath.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/quenching_bath.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/quenching_bath.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<QuenchingBathBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(QuenchingBathBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(QuenchingBathBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(QuenchingBathBlockEntity animatable) {
            return ANIM;
        }
    };

    public QuenchingBathRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void defaultRender(PoseStack poseStack, QuenchingBathBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        Direction facing = animatable.getBlockState().getValue(QuenchingBathBlock.FACING);
        Direction rightDir = facing.getClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        poseStack.popPose();
        renderSockets(animatable, poseStack, bufferSource);
        MachineFluidRenderer.renderFluidBoxRotated(poseStack, bufferSource,
                animatable.getQuenchFluidTank().getFluidInTank(0), QuenchingBathBlockEntity.TANK_CAPACITY_MB,
                4.0F / 16.0F, 8.0F / 16.0F, 11.0F / 16.0F, 4.0F / 16.0F, 28.0F / 16.0F, 12.0F / 16.0F, packedLight,
                facing);
        ItemStack workpiece = animatable.getInventory().getStackInSlot(0);
        if (workpiece.isEmpty()) {
            workpiece = animatable.getInventory().getStackInSlot(1);
        }
        float workpieceY = (animatable.isActive() ? 9.6F : 11.4F) / 16.0F;
        MachineItemRenderer.renderFlatWorkpiece(poseStack, bufferSource, workpiece,
                animatable.getLevel(), 16.0F / 16.0F, workpieceY, 8.0F / 16.0F, 0.44F,
                facing, packedLight, OverlayTexture.NO_OVERLAY);
        updateLoopSound(animatable);
        }


    private void renderSockets(QuenchingBathBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(QuenchingBathBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "quenching_bath",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(QuenchingBathBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(QuenchingBathBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(QuenchingBathBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : QuenchingBathBlock.FOOTPRINT.worldOffsets(dir)) {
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
