package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.core.Direction;
import com.kuronami.molta.registry.block.AnchorCoreBlock;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import java.util.HashSet;
import java.util.Set;

/**
 * Anchor core: while fed superheated steam it force-loads the 3x3 chunk area
 * around itself through the dedicated {@code molta:anchor_core} ticket
 * controller. When the steam runs out it keeps its tickets for 200 ticks
 * (hysteresis) before releasing them.
 */
public class AnchorCoreBlockEntity extends BlockEntity implements IMoltaMachine, GeoBlockEntity {
    public static final int STEAM_CAPACITY_MB = 8000;
    public static final int STEAM_PER_TICK = 60;
    public static final int GRACE_TICKS = 200;

    private final MachineAnimation<AnchorCoreBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isForcingChunks, () -> 0);

    private final MoltaFluidTank steamTank = new MoltaFluidTank(STEAM_CAPACITY_MB,
            stack -> !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    private final MoltaFluidHandler externalFluidHandler = new FillOnlySteamHandler();

    private boolean forcingChunks;
    private int graceTicks;
    private int appliedRadius = -1;
    private final Set<Long> forcedChunks = new HashSet<>();

    public AnchorCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANCHOR_CORE.get(), pos, state);
    }

    public MoltaFluidTank getSteamTank() {
        return steamTank;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public boolean isForcingChunks() {
        return forcingChunks;
    }

    public int getGraceTicks() {
        return graceTicks;
    }

    public int getForcedChunkCount() {
        return forcedChunks.size();
    }

    @Override
    public boolean isActive() {
        return forcingChunks;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, steamTank.getFluidAmount() / (float) STEAM_CAPACITY_MB));
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!MoltaConfig.anchorCoreEnabled()) {
            if (forcingChunks || appliedRadius >= 0 || !forcedChunks.isEmpty()) {
                forcingChunks = false;
                graceTicks = 0;
                applyTickets(serverLevel, false);
                serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                setChanged();
            }
            return;
        }
        if (steamTank.getFluidAmount() >= STEAM_PER_TICK
                && steamTank.drain(STEAM_PER_TICK, MoltaFluidHandler.FluidAction.EXECUTE).getAmount() >= STEAM_PER_TICK) {
            graceTicks = GRACE_TICKS;
            if (!forcingChunks) {
                forcingChunks = true;
                applyTickets(serverLevel, true);
                serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            } else if (forcedChunks.isEmpty() || appliedRadius != MoltaConfig.anchorCoreChunkRadius()) {
                applyTickets(serverLevel, true);
            }
            setChanged();
            return;
        }
        if (forcingChunks) {
            if (forcedChunks.isEmpty() || appliedRadius != MoltaConfig.anchorCoreChunkRadius()) {
                applyTickets(serverLevel, true);
            }
            graceTicks--;
            if (graceTicks <= 0) {
                forcingChunks = false;
                graceTicks = 0;
                applyTickets(serverLevel, false);
                serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
            setChanged();
        }
    }

    private void applyTickets(ServerLevel serverLevel, boolean add) {
        int centerX = worldPosition.getX() >> 4;
        int centerZ = worldPosition.getZ() >> 4;
        if (!add) {
            if (forcedChunks.isEmpty()) {
                int knownRadius = Math.max(appliedRadius, 3);
                for (int dx = -knownRadius; dx <= knownRadius; dx++) {
                    for (int dz = -knownRadius; dz <= knownRadius; dz++) {
                        MoltaPlatform.get().forceChunk(serverLevel, worldPosition, centerX + dx, centerZ + dz, false);
                    }
                }
            } else {
                for (long packed : forcedChunks) {
                    int cx = (int) (packed >> 32);
                    int cz = (int) packed;
                    MoltaPlatform.get().forceChunk(serverLevel, worldPosition, cx, cz, false);
                }
            }
            forcedChunks.clear();
            appliedRadius = -1;
            return;
        }
        if (forcedChunks.isEmpty()) {
            int staleRadius = Math.max(appliedRadius, 3);
            for (int dx = -staleRadius; dx <= staleRadius; dx++) {
                for (int dz = -staleRadius; dz <= staleRadius; dz++) {
                    MoltaPlatform.get().forceChunk(serverLevel, worldPosition, centerX + dx, centerZ + dz, false);
                }
            }
        } else {
            for (long packed : forcedChunks) {
                int cx = (int) (packed >> 32);
                int cz = (int) packed;
                MoltaPlatform.get().forceChunk(serverLevel, worldPosition, cx, cz, false);
            }
            forcedChunks.clear();
        }
        int radius = MoltaConfig.anchorCoreChunkRadius();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = centerX + dx;
                int cz = centerZ + dz;
                MoltaPlatform.get().forceChunk(serverLevel, worldPosition, cx, cz, true);
                forcedChunks.add(((long) cx << 32) | (cz & 0xFFFF_FFFFL));
            }
        }
        appliedRadius = radius;
    }

    /** Releases every held ticket immediately (block removal). */
    public void releaseAllTickets() {
        if (level instanceof ServerLevel serverLevel && forcingChunks) {
            applyTickets(serverLevel, false);
        }
        forcingChunks = false;
        graceTicks = 0;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("SteamTank", steamTank.writeToNBT(new CompoundTag()));
        tag.putBoolean("Forcing", forcingChunks);
        tag.putInt("GraceTicks", graceTicks);
        tag.putInt("AppliedRadius", appliedRadius);
        tag.putBoolean("Deployed", true);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        steamTank.readFromNBT(tag.getCompound("SteamTank"));
        forcingChunks = tag.getBoolean("Forcing");
        graceTicks = tag.getInt("GraceTicks");
        appliedRadius = tag.contains("AppliedRadius") ? tag.getInt("AppliedRadius") : -1;
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @javax.annotation.Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<AnchorCoreBlockEntity> animation() {
        return animation;
    }

    /** Fill-only view of the superheated steam tank for pipes. */
    private class FillOnlySteamHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return steamTank.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return steamTank.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return steamTank.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            return steamTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return steamTank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            steamTank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            steamTank.onFinalCommit();
        }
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
            for (Vec3i offset : AnchorCoreBlock.FOOTPRINT.worldOffsets(dir)) {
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
