package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModParticles;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Grand exhaust smokestack: a full block that stacks vertically. Only the
 * top segment (nothing of the same block above it) emits the tall plume of
 * steam and campfire smoke, so a chimney of any height smokes from its tip.
 */
public class GrandSmokestackBlock extends Block {
    public static final MapCodec<GrandSmokestackBlock> CODEC = simpleCodec(GrandSmokestackBlock::new);

    public GrandSmokestackBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<GrandSmokestackBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos.above()).is(this)) {
            return;
        }
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 1.05D;
        double z = pos.getZ() + 0.5D;
        double jitter = 0.18D;
        // The wisp rises quickly so the plume reads as a tall column.
        level.addParticle(ModParticles.STEAM_WISP.get(),
                x + (random.nextDouble() - 0.5D) * jitter, y,
                z + (random.nextDouble() - 0.5D) * jitter, 0.0D, 0.10D, 0.0D);
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    x + (random.nextDouble() - 0.5D) * jitter, y,
                    z + (random.nextDouble() - 0.5D) * jitter, 0.0D, 0.07D, 0.0D);
        }
    }
}
