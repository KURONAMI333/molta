package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SafetyReliefValveBlock;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Safety relief valve renderer: GeckoLib model; the venting phase comes
 * from the block entity animation state.
 */
public class SafetyReliefValveRenderer extends AbstractMoltaBlockRenderer<SafetyReliefValveBlockEntity> {

    public SafetyReliefValveRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "safety_relief_valve", false, false, SafetyReliefValveBlock.FACING);
    }

    @Override
    protected void extractExtra(SafetyReliefValveBlockEntity animatable, MoltaBlockRenderState state,
            float partialTick) {
        state.active = animatable.isBleeding();
    }

    @Override
    protected void updateLoopSound(SafetyReliefValveBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.single(animatable.isBleeding()),
                new MachineLoopSounds.LoopSpec(ModSounds.RELIEF_HISS.get(), 0.36F), null);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SafetyReliefValveBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
