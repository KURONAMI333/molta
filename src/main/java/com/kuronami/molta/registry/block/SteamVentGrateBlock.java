package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModParticles;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public class SteamVentGrateBlock extends Block {
    public static final MapCodec<SteamVentGrateBlock> CODEC = simpleCodec(SteamVentGrateBlock::new);

    public SteamVentGrateBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<SteamVentGrateBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.hasNeighborSignal(pos)) {
            return;
        }
        if (random.nextInt(4) != 0 || level.getBlockState(pos.above()).isSolidRender(level, pos.above())) {
            return;
        }
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4;
        level.addParticle(ModParticles.STEAM_WISP.get(), x, pos.getY() + 1.05, z,
                (random.nextDouble() - 0.5) * 0.02, 0.06, (random.nextDouble() - 0.5) * 0.02);
    }
}
