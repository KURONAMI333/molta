package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CopperValveBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * Valve body. While OPEN, fluid entering either face on the FACING axis is
 * passed straight through to the handler on the far side (at most
 * 200 mB per call). While closed every face reports empty and accepts
 * nothing, so a pipe network behind it stays cut off.
 */
public class CopperValveBlockEntity extends BlockEntity {
    public static final int MAX_FLOW_MB_PER_TICK = 200;

    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);
    private boolean powered;

    public CopperValveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COPPER_VALVE.get(), pos, state);
    }

    public boolean isOpen() {
        return getBlockState().getValue(CopperValveBlock.OPEN);
    }

    /** Redstone edge: powered closes, unpowered opens. */
    public void onRedstoneChanged(boolean nowPowered) {
        if (nowPowered == powered) {
            return;
        }
        powered = nowPowered;
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        if (state.getValue(CopperValveBlock.OPEN) == nowPowered) {
            level.setBlock(worldPosition, state.setValue(CopperValveBlock.OPEN, !nowPowered), 3);
            level.playSound(null, worldPosition, ModSounds.VALVE_TURN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        setChanged();
    }

    public IFluidHandler handler(@Nullable Direction side) {
        return new ValveHandler(side);
    }

    private boolean onAxis(@Nullable Direction side) {
        if (side == null) {
            return true;
        }
        Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
        return side == facing || side == facing.getOpposite();
    }

    private IFluidHandler exitHandler(Direction entrySide) {
        if (level == null || !(level instanceof ServerLevel serverLevel) || !onAxis(entrySide)) {
            return null;
        }
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(entrySide,
                side -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(side.getOpposite()), side));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putBoolean("Powered", powered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        powered = tag.getBoolean("Powered");
    }

    private final class ValveHandler implements IFluidHandler {
        private final Direction side;

        private ValveHandler(@Nullable Direction side) {
            this.side = side;
        }

        private IFluidHandler through() {
            if (!isOpen() || !onAxis(side)) {
                return null;
            }
            Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
            Direction entry = side != null ? side : facing;
            return exitHandler(entry);
        }

        @Override
        public int getTanks() {
            IFluidHandler exit = through();
            return exit != null ? exit.getTanks() : 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler exit = through();
            return exit != null ? exit.getFluidInTank(tank) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler exit = through();
            return exit != null ? exit.getTankCapacity(tank) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler exit = through();
            return exit != null && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler exit = through();
            if (exit == null) {
                return 0;
            }
            FluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.fill(capped, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler exit = through();
            if (exit == null) {
                return FluidStack.EMPTY;
            }
            FluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.drain(capped, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler exit = through();
            if (exit == null) {
                return FluidStack.EMPTY;
            }
            return exit.drain(Math.min(MAX_FLOW_MB_PER_TICK, maxDrain), action);
        }
    }
}
