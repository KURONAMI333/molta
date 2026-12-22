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
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;

import java.util.EnumMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Pulls water from adjacent water sources (side + below) into an internal
 * 2,000 mB tank without consuming the source blocks, and pushes up to the
 * configured rate (16 mB/t by default) out of every neighbouring fluid
 * handler. External access is drain-only.
 */
public class WaterIntakeBlockEntity extends BlockEntity {
    public static final int CAPACITY_MB = 2000;
    public static final int RATE_MB_PER_TICK = 16;

    private final MoltaFluidTank tank = new MoltaFluidTank(CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER);
    private final Map<Direction, BlockFluidCache> caches =
            new EnumMap<>(Direction.class);
    private final MoltaFluidHandler externalHandler = new ExternalHandler();

    public WaterIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_INTAKE.get(), pos, state);
    }

    public MoltaFluidTank getTank() {
        return tank;
    }

    public int getFluidAmount() {
        return tank.getFluidAmount();
    }

    public MoltaFluidHandler externalHandler() {
        return externalHandler;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int rate = com.kuronami.molta.config.MoltaConfig.waterIntakeRateMbPerTick();
        // Intake: at least two adjacent water sources (horizontal + below).
        if (tank.getSpace() > 0 && countWaterSources() >= 2) {
            int added = tank.fill(new MoltaFluidStack(Fluids.WATER, Math.min(rate, tank.getSpace())),
                    MoltaFluidHandler.FluidAction.EXECUTE);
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
            MoltaFluidHandler handler = handler(dir, serverLevel);
            if (handler == null) {
                continue;
            }
            MoltaFluidStack offer = tank.getFluid().copy();
            offer.setAmount(Math.min(remaining, offer.getAmount()));
            int accepted = handler.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            MoltaFluidStack toMove = offer.copy();
            toMove.setAmount(accepted);
            int moved = handler.fill(toMove, MoltaFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                tank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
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

    private MoltaFluidHandler handler(Direction dir, ServerLevel serverLevel) {
        BlockFluidCache cache = caches.computeIfAbsent(dir,
                d -> MoltaTransfer.get().createFluidCache( serverLevel,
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
    private final class ExternalHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return WaterIntakeBlockEntity.this.tank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return WaterIntakeBlockEntity.this.tank.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return WaterIntakeBlockEntity.this.tank.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return WaterIntakeBlockEntity.this.tank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return WaterIntakeBlockEntity.this.tank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return tank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            tank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            tank.onFinalCommit();
        }
    }
}
