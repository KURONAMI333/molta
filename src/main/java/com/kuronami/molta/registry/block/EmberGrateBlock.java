package com.kuronami.molta.registry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public class EmberGrateBlock extends Block {
    public static final MapCodec<EmberGrateBlock> CODEC = simpleCodec(EmberGrateBlock::new);

    public EmberGrateBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<EmberGrateBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) != 0 || level.getBlockState(pos.above()).isSolidRender(level, pos.above())) {
            return;
        }
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4;
        level.addParticle(ParticleTypes.FLAME, x, pos.getY() + 1.02, z, 0.0, 0.03, 0.0);
        level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 1.08, z, 0.0, 0.05, 0.0);
    }
}
