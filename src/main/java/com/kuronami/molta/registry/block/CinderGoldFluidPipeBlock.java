package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.CinderGoldFluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import javax.annotation.Nullable;

/** Cinder gold fluid pipe: same multipart/extract behaviour as cast iron, 2400 mB/t. */
public class CinderGoldFluidPipeBlock extends CastIronFluidPipeBlock {
    public static final MapCodec<CinderGoldFluidPipeBlock> CODEC = simpleCodec(CinderGoldFluidPipeBlock::new);
    /** Shares the cast iron pipe's {@code windowed} property (registered once in the superclass). */
    public static final BooleanProperty WINDOWED = CastIronFluidPipeBlock.WINDOWED;

    public CinderGoldFluidPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<CinderGoldFluidPipeBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CinderGoldFluidPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.CINDER_GOLD_FLUID_PIPE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((FluidPipeBlockEntity) be).serverTick();
    }
}
