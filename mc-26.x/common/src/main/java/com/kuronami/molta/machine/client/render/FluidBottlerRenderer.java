package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * Fluid bottler renderer: centered 1x1x1 GeckoLib model, tank fluid box,
 * pipe sockets, and the steam machine loop while active.
 */
public class FluidBottlerRenderer extends AbstractMoltaBlockRenderer<FluidBottlerBlockEntity> {

    public FluidBottlerRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "fluid_bottler", false, false, FluidBottlerBlock.FACING);
    }

    @Override
    protected void extractExtra(FluidBottlerBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        state.active = animatable.isActive();
        state.bellowsCount = animatable.getBellowsCount();
        state.displayFluid = animatable.getFluidTank().getFluidInTank(0);
        state.fluidCapacityMb = FluidBottlerBlockEntity.TANK_CAPACITY_MB;
    }

    @Override
    protected void updateLoopSound(FluidBottlerBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "fluid_bottler",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
        MachineFluidRenderer.submitFluidBoxRotated(poseStack, collector,
                state.displayFluid, state.fluidCapacityMb,
                3.0F / 16.0F, 4.0F / 16.0F, 13.0F / 16.0F, 11.0F / 16.0F, 13.0F / 16.0F, 14.0F / 16.0F,
                state.lightCoords, state.facing);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(FluidBottlerBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(0.5);
    }
}
