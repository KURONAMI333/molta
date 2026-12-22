package com.kuronami.molta.registry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class SteamLanternBlock extends LanternBlock {
    public static final MapCodec<LanternBlock> CODEC = simpleCodec(SteamLanternBlock::new);

    public SteamLanternBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<LanternBlock> codec() {
        return CODEC;
    }
}
