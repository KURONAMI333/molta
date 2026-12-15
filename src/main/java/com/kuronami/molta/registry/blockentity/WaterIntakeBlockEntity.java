package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.EnumMap;
import java.util.Map;

/**
 * Pulls water from adjacent water sources (side + below) into an internal
 * 2,000 mB tank without consuming the source blocks, and pushes up to the
 * configured rate (16 mB/t by default) out of every neighbouring fluid
 * handler. External access is drain-only.
 */
public class WaterIntakeBlockEntity extends BlockEntity {
    public static final int CAPACITY_MB = 2000;
    public static final int RATE_MB_PER_TICK = com.kuronami.molta.logic.CondensateLoopLogic.WATER_INTAKE_RATE_MB_PER_TICK;

    private final FluidTank tank = new FluidTank(CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER);
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);
    private final IFluidHandler externalHandler = new ExternalHandler();

    public WaterIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_INTAKE.get(), pos, state);
    }

    public FluidTank getTank() {
        return tank;
    }

    public int getFluidAmount() {
        return tank.getFluidAmount();
    }

    public IFluidHandler externalHandler() {
        return externalHandler;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int rate = com.kuronami.molta.config.MoltaConfig.waterIntakeRateMbPerTick();
        // Intake: at least two adjacent water sources (horizontal + below).
        if (tank.getSpace() > 0 && countWaterSources() >= 2) {
            int added = tank.fill(new FluidStack(Fluids.WATER, Math.min(rate, tank.getSpace())),
                    IFluidHandler.FluidAction.EXECUTE);
            if (added > 0) {
                setChanged();
            }
        }
        // Push out to neighbours, at most `rate` in total.
        int remaining = Math.min(rate, tank.getFluidAmount());
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                break;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            BlockState neighborState = serverLevel.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof LiquidBlock) {
                continue;
            }
            IFluidHandler handler = handler(dir, serverLevel);
            if (handler == null) {
                continue;
            }
            FluidStack offer = tank.getFluid().copy();
            offer.setAmount(Math.min(remaining, offer.getAmount()));
            int accepted = handler.fill(offer, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            FluidStack toMove = offer.copy();
            toMove.setAmount(accepted);
            int moved = handler.fill(toMove, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
                remaining -= moved;
                setChanged();
            }
        }
    }

    private int countWaterSources() {
        int count = 0;
        for (Direction dir : Direction.values()) {
            if (dir == Direction.UP) {
                continue;
            }
            FluidState fluidState = level.getFluidState(worldPosition.relative(dir));
            if (fluidState.is(Fluids.WATER) && fluidState.isSource()) {
                count++;
            }
        }
        return count;
    }

    private IFluidHandler handler(Direction dir, ServerLevel serverLevel) {
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(dir,
                d -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Tank", tank.writeToNBT(provider, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Tank")) {
            tank.readFromNBT(provider, tag.getCompound("Tank"));
        }
    }

    /** Drain-only external view of the internal tank. */
    private final class ExternalHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return WaterIntakeBlockEntity.this.tank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return WaterIntakeBlockEntity.this.tank.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return WaterIntakeBlockEntity.this.tank.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return WaterIntakeBlockEntity.this.tank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return WaterIntakeBlockEntity.this.tank.drain(maxDrain, action);
        }
    }
}
