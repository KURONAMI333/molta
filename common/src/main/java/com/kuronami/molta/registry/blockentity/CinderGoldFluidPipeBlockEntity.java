package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class CinderGoldFluidPipeBlockEntity extends FluidPipeBlockEntity {
    public static final int CINDER_GOLD_FLOW_MB_PER_TICK = 2400;

    public CinderGoldFluidPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CINDER_GOLD_FLUID_PIPE.get(), pos, state, CINDER_GOLD_FLOW_MB_PER_TICK);
    }

    @Override
    protected boolean acceptsHotFluids() {
        return true;
    }
}
