package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.blockentity.SteamCondenserBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

public class SteamCondenserBlock extends Block implements EntityBlock {
    public static final MapCodec<SteamCondenserBlock> CODEC = simpleCodec(SteamCondenserBlock::new);

    public SteamCondenserBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<SteamCondenserBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (level.getBlockEntity(pos) instanceof SteamCondenserBlockEntity condenser
                && condenser.getSteamAmount() > 0) {
            double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
            double y = pos.getY() + 0.6 + random.nextDouble() * 0.7;
            double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
            level.addParticle(ParticleTypes.DRIPPING_WATER, x, y, z, 0.0, -0.05, 0.0);
            if (random.nextFloat() < 0.25F) {
                level.addParticle(ModParticles.STEAM_WISP.get(),
                        pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                        0.0, 0.08, 0.0);
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamCondenserBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.STEAM_CONDENSER.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((SteamCondenserBlockEntity) be).serverTick();
    }
}
