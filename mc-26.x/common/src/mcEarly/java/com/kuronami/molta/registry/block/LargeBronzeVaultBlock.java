package com.kuronami.molta.registry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** 26.1.2/26.2 shape: {@link HorizontalDirectionalBlock} requires a codec. */
public class LargeBronzeVaultBlock extends LargeBronzeVaultBlockBase {

    public static final MapCodec<LargeBronzeVaultBlock> CODEC = simpleCodec(LargeBronzeVaultBlock::new);

    public LargeBronzeVaultBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }
}
