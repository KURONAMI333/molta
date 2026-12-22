package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class BronzeFluidPipeBlockEntity extends FluidPipeBlockEntity {
    public static final int BRONZE_FLOW_MB_PER_TICK = 800;

    public BronzeFluidPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BRONZE_FLUID_PIPE.get(), pos, state, BRONZE_FLOW_MB_PER_TICK);
    }
}
