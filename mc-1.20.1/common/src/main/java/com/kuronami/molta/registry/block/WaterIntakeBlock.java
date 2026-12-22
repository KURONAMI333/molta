package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

public class WaterIntakeBlock extends Block implements EntityBlock {

    public WaterIntakeBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WaterIntakeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.WATER_INTAKE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((WaterIntakeBlockEntity) be).serverTick();
    }
}
