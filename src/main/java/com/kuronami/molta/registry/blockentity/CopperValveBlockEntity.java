package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.network.steam.ISteamPoolMember;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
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
 * Valve body and pool member. While OPEN it joins the segment pool on
 * both faces of its FACING axis (1,000 mB rated volume) and its handler
 * delegates straight to that pool. While closed it is a hard pool
 * boundary: it leaves the segment (its share is saved to NBT) and
 * every face reports empty and accepts nothing.
 */
public class CopperValveBlockEntity extends BlockEntity implements ISteamPoolMember {
    public static final int MAX_FLOW_MB_PER_TICK = 200;
    public static final int POOL_VOLUME_MB = 1000;

    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);
    private boolean powered;
    private FluidStack savedPoolShare = FluidStack.EMPTY;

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
            MoltaSoundCues.playValveTurn(level, worldPosition, SoundSource.BLOCKS, 0.40F, 1.0F);
            if (level instanceof ServerLevel serverLevel) {
                SteamNetworkManager.get(serverLevel).markTopologyChanged(serverLevel, worldPosition);
            }
        }
        setChanged();
    }

    // ------------------------------------------------------------------
    // Pool membership
    // ------------------------------------------------------------------

    @Override
    public int getPoolRatedVolumeMb() {
        return POOL_VOLUME_MB;
    }

    @Override
    public boolean canConnectPool(Direction side) {
        return isOpen() && onAxis(side);
    }

    @Override
    public FluidStack getSavedPoolShare() {
        return savedPoolShare == null ? FluidStack.EMPTY : savedPoolShare.copy();
    }

    @Override
    public void setSavedPoolShare(FluidStack stack) {
        savedPoolShare = stack == null || stack.isEmpty() ? FluidStack.EMPTY : stack.copy();
    }

    @Override
    public void onPoolVisualSync(FluidStack displayFluid, int shareAmountMb) {
        // Valves render no fluid column; the pool share itself is the sync.
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel && isOpen()) {
            SteamNetworkManager.get(serverLevel).onMemberLoaded(serverLevel, worldPosition, this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof ServerLevel serverLevel) {
            SteamNetworkManager.get(serverLevel).onMemberUnloaded(serverLevel, worldPosition, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
            boolean stillValveHere = serverLevel.isLoaded(worldPosition)
                    && serverLevel.getBlockState(worldPosition).getBlock() == getBlockState().getBlock();
            if (stillValveHere) {
                manager.onMemberUnloaded(serverLevel, worldPosition, this);
            } else {
                manager.onMemberRemoved(serverLevel, worldPosition, this);
            }
        }
        super.setRemoved();
    }

    private SteamSegment poolSegment() {
        return level instanceof ServerLevel serverLevel
                ? SteamNetworkManager.get(serverLevel).getSegment(serverLevel, worldPosition)
                : null;
    }

    private SteamSegment ensurePoolSegment() {
        return level instanceof ServerLevel serverLevel && isOpen()
                ? SteamNetworkManager.get(serverLevel).getOrCreateSegment(serverLevel, worldPosition)
                : null;
    }

    private FluidStack currentPoolShare() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            FluidStack share = segment.shareFor(worldPosition);
            savedPoolShare = share.isEmpty() ? FluidStack.EMPTY : share.copy();
            return share;
        }
        return savedPoolShare;
    }

    @Override
    public void syncMirrorFromPool() {
        SteamSegment segment = poolSegment();
        if (segment == null) {
            return;
        }
        FluidStack share = segment.shareFor(worldPosition);
        if (!FluidStack.isSameFluidSameComponents(share, savedPoolShare)) {
            savedPoolShare = share.isEmpty() ? FluidStack.EMPTY : share.copy();
            setChanged();
        }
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
        FluidStack share = currentPoolShare();
        if (!share.isEmpty()) {
            tag.put("PoolFluid", share.saveOptional(provider));
            tag.putInt("PoolAmount", share.getAmount());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        powered = tag.getBoolean("Powered");
        if (tag.contains("PoolFluid")) {
            FluidStack parsed = FluidStack.parseOptional(provider, tag.getCompound("PoolFluid"));
            int amount = tag.contains("PoolAmount") ? tag.getInt("PoolAmount") : parsed.getAmount();
            savedPoolShare = parsed.isEmpty() || amount <= 0
                    ? FluidStack.EMPTY : parsed.copyWithAmount(amount);
        } else {
            savedPoolShare = FluidStack.EMPTY;
        }
    }

    private final class ValveHandler implements IFluidHandler {
        private final Direction side;

        private ValveHandler(@Nullable Direction side) {
            this.side = side;
        }

        /** Pool delegation while open; legacy pass-through fallback off-server. */
        private SteamSegment pool() {
            if (!isOpen() || !onAxis(side)) {
                return null;
            }
            return ensurePoolSegment();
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
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            SteamSegment segment = pool();
            if (segment != null) {
                return segment.getFluid();
            }
            IFluidHandler exit = through();
            return exit != null ? exit.getFluidInTank(tank) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            SteamSegment segment = pool();
            if (segment != null) {
                return (int) Math.min(segment.maxAmountMb(), Integer.MAX_VALUE);
            }
            IFluidHandler exit = through();
            return exit != null ? exit.getTankCapacity(tank) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            SteamSegment segment = pool();
            if (segment != null) {
                if (stack.isEmpty()) {
                    return false;
                }
                FluidStack template = segment.getFluidTemplate();
                return template.isEmpty() || template.isFluidEqual(stack);
            }
            IFluidHandler exit = through();
            return exit != null && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            SteamSegment segment = pool();
            if (segment != null) {
                int filled = segment.fill(resource, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && filled > 0) {
                    setChanged();
                }
                return filled;
            }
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
            SteamSegment segment = pool();
            if (segment != null) {
                FluidStack drained = segment.drain(resource, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && !drained.isEmpty()) {
                    setChanged();
                }
                return drained;
            }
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
            SteamSegment segment = pool();
            if (segment != null) {
                FluidStack drained = segment.drain(maxDrain, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && !drained.isEmpty()) {
                    setChanged();
                }
                return drained;
            }
            IFluidHandler exit = through();
            if (exit == null) {
                return FluidStack.EMPTY;
            }
            return exit.drain(Math.min(MAX_FLOW_MB_PER_TICK, maxDrain), action);
        }
    }
}
