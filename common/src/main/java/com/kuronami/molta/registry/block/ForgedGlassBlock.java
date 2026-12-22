package com.kuronami.molta.registry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class ForgedGlassBlock extends TransparentBlock {
    public static final MapCodec<ForgedGlassBlock> CODEC = simpleCodec(ForgedGlassBlock::new);

    public ForgedGlassBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<ForgedGlassBlock> codec() {
        return CODEC;
    }
}
