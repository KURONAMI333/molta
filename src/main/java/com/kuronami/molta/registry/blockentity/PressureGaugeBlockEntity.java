package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Reads the fullest neighbouring fluid handler each tick and exposes it as
 * a comparator signal (0..15) via the block's analog output.
 */
public class PressureGaugeBlockEntity extends BlockEntity {
    private int signal;

    public PressureGaugeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PRESSURE_GAUGE.get(), pos, state);
    }

    public int getAnalogSignal() {
        return signal;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int computed = computeSignal(serverLevel);
        int dialLevel = computed == 0 ? 0 : Math.min(4, 1 + (computed - 1) / 4);
        BlockState gaugeState = getBlockState();
        if (gaugeState.getValue(PressureGaugeBlock.LEVEL) != dialLevel) {
            serverLevel.setBlock(worldPosition, gaugeState.setValue(PressureGaugeBlock.LEVEL, dialLevel), Block.UPDATE_CLIENTS);
        }
        if (computed != signal) {
            signal = computed;
            serverLevel.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    private int computeSignal(ServerLevel serverLevel) {
        double maxRatio = 0.0;
        for (Direction dir : Direction.values()) {
            IFluidHandler handler = serverLevel.getCapability(Capabilities.FluidHandler.BLOCK,
                    worldPosition.relative(dir), dir.getOpposite());
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < handler.getTanks(); i++) {
                int capacity = handler.getTankCapacity(i);
                if (capacity <= 0) {
                    continue;
                }
                FluidStack fluid = handler.getFluidInTank(i);
                double ratio = (double) fluid.getAmount() / (double) capacity;
                if (ratio > maxRatio) {
                    maxRatio = ratio;
                }
            }
        }
        int result = (int) Math.round(maxRatio * 15.0);
        return Math.max(0, Math.min(15, result));
    }
}
