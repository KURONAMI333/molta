package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.BronzeFluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Bronze fluid pipe: same seamless glass multipart/extract behaviour as cast iron, 800 mB/t. */
public class BronzeFluidPipeBlock extends CastIronFluidPipeBlock {
    public static final MapCodec<BronzeFluidPipeBlock> CODEC = simpleCodec(BronzeFluidPipeBlock::new);

    public BronzeFluidPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<BronzeFluidPipeBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BronzeFluidPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.BRONZE_FLUID_PIPE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((FluidPipeBlockEntity) be).serverTick();
    }
}
