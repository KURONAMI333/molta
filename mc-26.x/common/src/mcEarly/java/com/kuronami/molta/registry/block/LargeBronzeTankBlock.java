package com.kuronami.molta.registry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** 26.1.2/26.2 shape: {@link HorizontalDirectionalBlock} requires a codec. */
public class LargeBronzeTankBlock extends LargeBronzeTankBlockBase {

    public static final MapCodec<LargeBronzeTankBlock> CODEC = simpleCodec(LargeBronzeTankBlock::new);

    public LargeBronzeTankBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }
}
