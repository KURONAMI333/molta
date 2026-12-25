package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * Alloy mixer renderer: GeckoLib model, tank fluid box, pipe sockets, and the
 * alloy churn loop while active.
 */
public class AlloyMixerRenderer extends AbstractMoltaBlockRenderer<AlloyMixerBlockEntity> {

    public AlloyMixerRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "alloy_mixer", true, true, AlloyMixerBlock.FACING);
    }

    @Override
    protected void extractExtra(AlloyMixerBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        state.active = animatable.isActive();
        state.bellowsCount = animatable.getBellowsCount();
        state.displayFluid = animatable.displayFluid();
        state.fluidCapacityMb = AlloyMixerBlockEntity.TANK_CAPACITY_MB;
    }

    @Override
    protected void updateLoopSound(AlloyMixerBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.ALLOY_CHURN_LOOP.get(), 0.17F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        MachineFluidRenderer.submitFluidBoxRotated(poseStack, collector,
                state.displayFluid, state.fluidCapacityMb,
                6.5F / 16.0F, 28.0F / 16.0F, 29.6F / 16.0F, 3.5F / 16.0F, 25.5F / 16.0F, 12.5F / 16.0F,
                state.lightCoords, state.facing);
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "alloy_mixer",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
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
