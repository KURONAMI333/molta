package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import com.kuronami.molta.registry.block.PressureDrumBlock;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.network.steam.ISteamPoolMember;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;

/**
 * Pressure drum: a stationary 96,000 mB rated-volume member of the connected
 * {@link SteamSegment} pool. The controller cell carries the whole rated
 * volume; the other footprint cells are zero-volume segment members, so
 * pipes can link on any drum face without double-counting volume.
 * External fill/drain delegates to the segment pool (rate 2,400 mB/tick),
 * falling back to a local reservoir seeded from the saved share while the
 * drum is outside a segment.
 */
public class PressureDrumBlockEntity extends BlockEntity implements IMoltaMachine, ISteamPoolMember, GeoBlockEntity {
    public static final int RATED_VOLUME_MB = (int) SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB;
    public static final int MAX_FLOW_MB_PER_TICK = 2400;

    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            new ResourceLocation("c", "steam"));

    private final MoltaFluidTank tank = new MoltaFluidTank(RATED_VOLUME_MB, PressureDrumBlockEntity::isSteamFluid);
    private MoltaFluidStack savedPoolShare = MoltaFluidStack.EMPTY;
    /** Last quantized (1,000 mB step) share pushed to clients, -1 = none yet. */
    private int lastSyncedVisualStep = -1;
    private final MachineAnimation<PressureDrumBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::animationStage);

    public PressureDrumBlockEntity(BlockPos pos, BlockState state) {
        super(com.kuronami.molta.registry.ModBlockEntities.PRESSURE_DRUM.get(), pos, state);
    }

    /** The drum stores steam only: water, lava and molten metal are refused. */
    public static boolean isSteamFluid(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid == ModFluids.SUPERHEATED_STEAM.get()
                || fluid.is(STEAM_TAG);
    }

    // ------------------------------------------------------------------
    // Pool membership
    // ------------------------------------------------------------------

    @Override
    public int getPoolRatedVolumeMb() {
        return RATED_VOLUME_MB;
    }

    @Override
    public boolean canConnectPool(Direction side) {
        return side != null;
    }

    @Override
    public MoltaFluidStack getSavedPoolShare() {
        return savedPoolShare == null ? MoltaFluidStack.EMPTY : savedPoolShare.copy();
    }

    @Override
    public void setSavedPoolShare(MoltaFluidStack stack) {
        savedPoolShare = stack == null || stack.isEmpty() ? MoltaFluidStack.EMPTY : stack.copy();
    }

    @Override
    public void onPoolVisualSync(MoltaFluidStack displayFluid, int shareAmountMb) {
        if (displayFluid == null || displayFluid.isEmpty() || shareAmountMb <= 0) {
            tank.setFluid(MoltaFluidStack.EMPTY);
            return;
        }
        tank.setFluid(displayFluid.copyWithAmount(shareAmountMb));
    }

    /** Segment this drum belongs to, or null outside the pool / on the client. */
    @Nullable
    public SteamSegment poolSegment() {
        if (level instanceof ServerLevel serverLevel) {
            return SteamNetworkManager.get(serverLevel).getSegment(serverLevel, worldPosition);
        }
        return null;
    }

    @Nullable
    private SteamSegment ensurePoolSegment() {
        if (level instanceof ServerLevel serverLevel) {
            return SteamNetworkManager.get(serverLevel).getOrCreateSegment(serverLevel, worldPosition);
        }
        return null;
    }

    @Override
    public void syncMirrorFromPool() {
        SteamSegment segment = poolSegment();
        if (segment == null) {
            return;
        }
        MoltaFluidStack share = segment.shareFor(worldPosition);
        if (!MoltaFluidStack.isSameFluidSameComponents(share, tank.getFluid())
                || share.getAmount() != tank.getFluidAmount()) {
            tank.setFluid(share);
            setChanged();
        }
        // P2-4: push live tank/animation updates to clients whenever the
        // quantized display level (1,000 mB steps, plus empty/non-empty)
        // moves, instead of waiting for a chunk resync.
        int step = share.isEmpty() ? -1 : share.getAmount() / 1_000;
        if (step != lastSyncedVisualStep) {
            lastSyncedVisualStep = step;
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    /** This drum share right now; on the server always recomputed from the pool. */
    private MoltaFluidStack currentPoolShare() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            MoltaFluidStack share = segment.shareFor(worldPosition);
            savedPoolShare = share.isEmpty() ? MoltaFluidStack.EMPTY : share.copy();
            return share;
        }
        return savedPoolShare;
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
        if (level instanceof ServerLevel serverLevel) {
            SteamNetworkManager.get(serverLevel).onMemberLoaded(serverLevel, worldPosition, this);
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel serverLevel) {
            SteamNetworkManager.get(serverLevel).onMemberUnloaded(serverLevel, worldPosition, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
            boolean stillDrumHere = serverLevel.isLoaded(worldPosition)
                    && serverLevel.getBlockState(worldPosition).getBlock() == getBlockState().getBlock();
            if (stillDrumHere) {
                manager.onMemberUnloaded(serverLevel, worldPosition, this);
            } else {
                manager.onMemberRemoved(serverLevel, worldPosition, this);
            }
        }
        super.setRemoved();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        ensurePoolSegment();
        syncMirrorFromPool();
    }

    // ------------------------------------------------------------------
    // Machine view (gauge dial, animation)
    // ------------------------------------------------------------------

    @Override
    public boolean isActive() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            return segment.amountMb() > 0;
        }
        return !tank.isEmpty() || !savedPoolShare.isEmpty();
    }

    private int animationStage() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            return segment.isSuperheated() && segment.amountMb() > 0 ? 1 : 0;
        }
        if (!tank.isEmpty()
                && com.kuronami.molta.registry.ModFluids.SUPERHEATED_STEAM.get() != null
                && tank.getFluid().is(com.kuronami.molta.registry.ModFluids.SUPERHEATED_STEAM.get())) {
            return 1;
        }
        return 0;
    }

    @Override
    public float fillRatio() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            return (float) segment.shareFor(worldPosition).getAmount() / RATED_VOLUME_MB;
        }
        return (float) tank.getFluidAmount() / RATED_VOLUME_MB;
    }

    // ------------------------------------------------------------------
    // External handler access (pool delegation)
    // ------------------------------------------------------------------

    /** External handler as seen from {@code side} (all faces allowed). */
    public MoltaFluidHandler handler(@Nullable Direction side) {
        return new DrumHandler();
    }

    @Override
    @Nullable
    public MoltaFluidHandler externalFluidHandler() {
        return new DrumHandler();
    }

    /** Capability view delegating to the segment pool, capped per call. */
    private final class DrumHandler implements MoltaFluidHandler {
        private int txDepth;
        private boolean pendingChanged;

        private record DrumSnapshot(@Nullable SteamSegment segment, @Nullable SteamSegment.Snapshot segmentSnap,
                Object tankSnap, int previousDepth, boolean previousPending) {
        }

        private void notifyChanged() {
            if (txDepth > 0) {
                pendingChanged = true;
            } else {
                setChanged();
            }
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tankIndex) {
            SteamSegment segment = ensurePoolSegment();
            return segment != null ? segment.getFluid() : tank.getFluidInTank(tankIndex);
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            SteamSegment segment = poolSegment();
            if (segment != null) {
                return (int) Math.min(segment.maxAmountMb(), Integer.MAX_VALUE);
            }
            return RATED_VOLUME_MB;
        }

        @Override
        public boolean isFluidValid(int tankIndex, MoltaFluidStack stack) {
            if (!isSteamFluid(stack)) {
                return false;
            }
            SteamSegment segment = poolSegment();
            if (segment != null) {
                if (stack.isEmpty()) {
                    return false;
                }
                MoltaFluidStack template = segment.getFluidTemplate();
                return template.isEmpty() || template.isFluidEqual(stack);
            }
            return tank.isFluidValid(tankIndex, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (!isSteamFluid(resource)) {
                return 0;
            }
            SteamSegment segment = ensurePoolSegment();
            if (segment != null) {
                int filled = segment.fill(resource, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && filled > 0) {
                    notifyChanged();
                }
                return filled;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            int filled = tank.fill(capped, action);
            if (action.execute() && filled > 0) {
                notifyChanged();
            }
            return filled;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            SteamSegment segment = ensurePoolSegment();
            if (segment != null) {
                MoltaFluidStack drained = segment.drain(resource, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && !drained.isEmpty()) {
                    segment.recordDemandFlow(drained.getAmount());
                    notifyChanged();
                }
                return drained;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            MoltaFluidStack drained = tank.drain(capped, action);
            if (action.execute() && !drained.isEmpty()) {
                notifyChanged();
            }
            return drained;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            SteamSegment segment = ensurePoolSegment();
            if (segment != null) {
                MoltaFluidStack drained = segment.drain(maxDrain, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && !drained.isEmpty()) {
                    segment.recordDemandFlow(drained.getAmount());
                    notifyChanged();
                }
                return drained;
            }
            MoltaFluidStack drained = tank.drain(Math.min(MAX_FLOW_MB_PER_TICK, maxDrain), action);
            if (action.execute() && !drained.isEmpty()) {
                notifyChanged();
            }
            return drained;
        }

        @Override
        public Object captureSnapshot() {
            SteamSegment segment = ensurePoolSegment();
            SteamSegment.Snapshot segSnap = segment != null ? segment.captureSnapshot() : null;
            Object tankSnap = tank.captureSnapshot();
            DrumSnapshot snap = new DrumSnapshot(segment, segSnap, tankSnap, txDepth, pendingChanged);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof DrumSnapshot snap) {
                if (snap.segment() != null && snap.segmentSnap() != null) {
                    snap.segment().restoreSnapshot(snap.segmentSnap());
                }
                tank.restoreSnapshot(snap.tankSnap());
                txDepth = Math.max(0, snap.previousDepth());
                pendingChanged = snap.previousPending();
            }
        }

        @Override
        public void onFinalCommit() {
            boolean notify = txDepth > 0 && pendingChanged;
            txDepth = 0;
            pendingChanged = false;
            tank.onFinalCommit();
            if (notify) {
                setChanged();
            }
        }
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        MoltaFluidStack share = currentPoolShare();
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
        if (!share.isEmpty()) {
            tag.put("PoolFluid", share.saveOptional());
            tag.putInt("PoolAmount", share.getAmount());
        }
        tag.putBoolean("Deployed", true);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Tank")) {
            tank.readFromNBT(tag.getCompound("Tank"));
        } else {
            tank.setFluid(MoltaFluidStack.EMPTY);
        }
        if (tag.contains("PoolFluid")) {
            MoltaFluidStack parsed = MoltaFluidStack.parseOptional(tag.getCompound("PoolFluid"));
            int amount = tag.contains("PoolAmount") ? tag.getInt("PoolAmount") : parsed.getAmount();
            savedPoolShare = parsed.isEmpty() || amount <= 0
                    ? MoltaFluidStack.EMPTY : parsed.copyWithAmount(amount);
        } else if (!tank.isEmpty()) {
            savedPoolShare = tank.getFluid().copy();
        } else {
            savedPoolShare = MoltaFluidStack.EMPTY;
        }
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ------------------------------------------------------------------
    // Animation
    // ------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    @Override
    public double getBoneResetTime() {
        return 0.0;
    }

    public AABB getRenderBoundingBox() {
        BlockPos pos = this.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : PressureDrumBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
