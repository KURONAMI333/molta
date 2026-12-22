package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class BronzeItemPipeBlockEntity extends ItemPipeBlockEntity {
    public static final int BRONZE_ITEMS_PER_RUN = 32;

    public BronzeItemPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BRONZE_ITEM_PIPE.get(), pos, state, BRONZE_ITEMS_PER_RUN);
    }
}
