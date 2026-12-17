package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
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

public class CastIronFluidPipeBlock extends AbstractPipeBlock implements EntityBlock {
    public static final MapCodec<CastIronFluidPipeBlock> CODEC = simpleCodec(CastIronFluidPipeBlock::new);

    public CastIronFluidPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends CastIronFluidPipeBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean autoConnectsTo(Block neighbor) {
        return neighbor instanceof CastIronFluidPipeBlock
                || neighbor instanceof CopperValveBlock
                || neighbor instanceof FluidFilterBlock
                || neighbor instanceof SidePortBlock
                || neighbor instanceof WaterIntakeBlock
                || neighbor instanceof SafetyReliefValveBlock
                || neighbor instanceof PressureGaugeBlock
                || neighbor instanceof SteamWhistleBlock
                || neighbor instanceof PressureRegulatorBlock
                || neighbor instanceof CopperPipeNozzleBlock;
    }

    @Override
    protected boolean isConnectionTarget(Level level, BlockPos neighborPos, Direction towardNeighbor) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos,
                towardNeighbor.getOpposite()) != null;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.FLUID_PIPE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((FluidPipeBlockEntity) be).serverTick();
    }
}
