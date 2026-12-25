package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Fluid bottler renderer: centered 1x1x1 GeckoLib model, tank fluid box,
 * pipe sockets, and the steam machine loop while active.
 */
public class FluidBottlerRenderer extends GeoBlockRenderer<FluidBottlerBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/fluid_bottler.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/fluid_bottler.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/fluid_bottler.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<FluidBottlerBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(FluidBottlerBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(FluidBottlerBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(FluidBottlerBlockEntity animatable) {
            return ANIM;
        }
    };

    public FluidBottlerRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void defaultRender(PoseStack poseStack, FluidBottlerBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        Direction facing = animatable.getBlockState().getValue(FluidBottlerBlock.FACING);
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        renderSockets(animatable, poseStack, bufferSource);
        MachineFluidRenderer.renderFluidBoxRotated(poseStack, bufferSource,
                animatable.getFluidTank().getFluidInTank(0), FluidBottlerBlockEntity.TANK_CAPACITY_MB,
                3.0F / 16.0F, 4.0F / 16.0F, 13.0F / 16.0F, 11.0F / 16.0F, 13.0F / 16.0F, 14.0F / 16.0F,
                packedLight, facing);
        updateLoopSound(animatable);
        }


    private void renderSockets(FluidBottlerBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(FluidBottlerBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "fluid_bottler",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(FluidBottlerBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(FluidBottlerBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(FluidBottlerBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(1.0);
        }
}
