package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

import javax.annotation.Nullable;

public class CastIronItemPipeBlock extends AbstractPipeBlock implements EntityBlock {
    public static final MapCodec<CastIronItemPipeBlock> CODEC = simpleCodec(CastIronItemPipeBlock::new);

    public CastIronItemPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends CastIronItemPipeBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean autoConnectsTo(Block neighbor) {
        return neighbor instanceof CastIronItemPipeBlock
                || neighbor instanceof ItemFilterBlock
                || neighbor instanceof SidePortBlock;
    }

    @Override
    protected boolean isConnectionTarget(Level level, BlockPos neighborPos, Direction towardNeighbor) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos,
                towardNeighbor.getOpposite()) != null;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ItemPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.ITEM_PIPE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((ItemPipeBlockEntity) be).serverTick();
    }
}
