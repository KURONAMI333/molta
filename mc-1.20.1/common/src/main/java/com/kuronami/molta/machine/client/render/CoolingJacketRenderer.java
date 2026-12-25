package com.kuronami.molta.machine.client.render;

import net.minecraft.world.phys.AABB;
import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CoolingJacketBlock;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Cooling jacket renderer: GeckoLib model, pipe sockets, and the steam
 * machine loop while cooling. No glow layer (no glowmask texture).
 */
public class CoolingJacketRenderer extends GeoBlockRenderer<CoolingJacketBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/cooling_jacket.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/cooling_jacket.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/cooling_jacket.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<CoolingJacketBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(CoolingJacketBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(CoolingJacketBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(CoolingJacketBlockEntity animatable) {
            return ANIM;
        }
    };

    public CoolingJacketRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void defaultRender(PoseStack poseStack, CoolingJacketBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        renderSockets(animatable, poseStack, bufferSource);
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.single(animatable.isWorking()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
        }


    private void renderSockets(CoolingJacketBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(CoolingJacketBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientSockets.socketStore(), DETECTOR, "cooling_jacket",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(CoolingJacketBlockEntity blockEntity) {
        return true;
    }

    public AABB getRenderBoundingBox(CoolingJacketBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
