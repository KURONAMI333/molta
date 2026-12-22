package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.BronzeItemPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Bronze item pipe: same multipart/extract behaviour as cast iron, 32 items per 10 ticks. */
public class BronzeItemPipeBlock extends CastIronItemPipeBlock {
    public static final MapCodec<BronzeItemPipeBlock> CODEC = simpleCodec(BronzeItemPipeBlock::new);

    public BronzeItemPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<BronzeItemPipeBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BronzeItemPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.BRONZE_ITEM_PIPE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((ItemPipeBlockEntity) be).serverTick();
    }
}
