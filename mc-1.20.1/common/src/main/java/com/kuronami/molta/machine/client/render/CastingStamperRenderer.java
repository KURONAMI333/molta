package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.client.MachineItemRenderer;
import net.minecraft.world.item.ItemStack;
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
public class CastingStamperRenderer extends GeoBlockRenderer<CastingStamperBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/casting_stamper.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/casting_stamper.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/casting_stamper.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<CastingStamperBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(CastingStamperBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(CastingStamperBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(CastingStamperBlockEntity animatable) {
            return ANIM;
        }
    };

    public CastingStamperRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void defaultRender(PoseStack poseStack, CastingStamperBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        renderSockets(animatable, poseStack, bufferSource);
        MachineFluidRenderer.renderFluidBoxRotated(poseStack, bufferSource,
                animatable.getMoltenTank().getFluidInTank(0), CastingStamperBlockEntity.TANK_CAPACITY_MB,
                4.5F / 16.0F, 10.0F / 16.0F, 11.5F / 16.0F, 4.5F / 16.0F, 11.5F / 16.0F, 11.0F / 16.0F, packedLight,
                animatable.getBlockState().getValue(CastingStamperBlock.FACING));
        ItemStack workpiece = animatable.getInventory().getStackInSlot(1);
        if (workpiece.isEmpty()) {
            workpiece = animatable.getInventory().getStackInSlot(0);
        }
        MachineItemRenderer.renderFlatWorkpiece(poseStack, bufferSource, workpiece,
                animatable.getLevel(), 8.0F / 16.0F, 10.25F / 16.0F, 7.8F / 16.0F, 0.50F,
                animatable.getBlockState().getValue(CastingStamperBlock.FACING), packedLight, OverlayTexture.NO_OVERLAY);
        updateLoopSound(animatable);
        }


    private void renderSockets(CastingStamperBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(CastingStamperBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "casting_stamper",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(CastingStamperBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(CastingStamperBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CastingStamperBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : CastingStamperBlock.FOOTPRINT.worldOffsets(dir)) {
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
