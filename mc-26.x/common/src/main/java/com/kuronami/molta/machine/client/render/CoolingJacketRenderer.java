package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CoolingJacketBlock;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;

/**
 * Cooling jacket renderer: GeckoLib model, pipe sockets, and the steam
 * machine loop while cooling. No glow layer (no glowmask texture).
 */
public class CoolingJacketRenderer extends AbstractMoltaBlockRenderer<CoolingJacketBlockEntity> {

    public CoolingJacketRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "cooling_jacket", false, false, CoolingJacketBlock.FACING);
    }

    @Override
    protected void extractExtra(CoolingJacketBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        state.active = animatable.isWorking();
    }

    @Override
    protected void updateLoopSound(CoolingJacketBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.single(animatable.isWorking()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "cooling_jacket",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CoolingJacketBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
