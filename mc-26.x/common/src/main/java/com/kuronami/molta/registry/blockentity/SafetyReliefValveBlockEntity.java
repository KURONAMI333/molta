package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.block.SafetyReliefValveBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler.FluidAction;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Safety relief valve: watches the steam segments touching it and vents
 * steam only while a segment sits above its threshold. The threshold cycles
 * AUTO (8.2 BAR normal / 10.5 BAR superheated) / 7.0 BAR / 6.0 BAR on
 * hammer use; while above the threshold the valve clamps the segment
 * pressure to the threshold and trims only the excess inventory. The work
 * animation and hiss play while steam is escaping.
 */
public class SafetyReliefValveBlockEntity extends BlockEntity implements GeoBlockEntity {
    /** Detent thresholds in mbar; index 0 = AUTO (segment-class default). */
    private static final int[] DETENT_MBAR = {0, 7_000, 6_000};

    private int detentIndex;
    private boolean bleeding;
    private boolean lastSyncedBleeding;
    private long tickCount;

    private final MachineAnimation<SafetyReliefValveBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isBleeding,
                    () -> bleeding ? 1 : 0);

    public SafetyReliefValveBlockEntity(BlockPos pos, BlockState state) {
        super(com.kuronami.molta.registry.ModBlockEntities.SAFETY_RELIEF_VALVE.get(), pos, state);
    }

    /** Advances the threshold detent and returns the new index. */
    public int cycleDetent() {
        detentIndex = (detentIndex + 1) % DETENT_MBAR.length;
        setChanged();
        return detentIndex;
    }

    public int getDetentIndex() {
        return detentIndex;
    }

    public boolean isBleeding() {
        return bleeding;
    }

    /** Effective vent threshold for {@code segment} under the current detent. */
    public int effectiveThresholdMbar(SteamSegment segment) {
        if (detentIndex == 0) {
            return segment.isSuperheated()
                    ? SteamPressureNetworkLogic.RELIEF_DEFAULT_SUPER_MBAR
                    : SteamPressureNetworkLogic.RELIEF_DEFAULT_NORMAL_MBAR;
        }
        return DETENT_MBAR[detentIndex];
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        bleeding = false;
        Direction facing = getBlockState().getValue(SafetyReliefValveBlock.FACING);
        for (SteamSegment segment : SteamNetworkManager.get(serverLevel)
                .adjacentSegments(serverLevel, worldPosition)) {
            if (!segment.isCompressibleSteam() || segment.amountMb() <= 0) {
                continue;
            }
            MoltaFluidStack template = segment.getFluidTemplate();
            if (template.isEmpty()) {
                continue;
            }
            int threshold = effectiveThresholdMbar(segment);
            if (segment.rawPressureMbar() <= threshold) {
                segment.clearReliefPressureCapIfAtLeast(threshold);
                continue;
            }
            segment.applyReliefPressureCap(threshold);
            int bleed = SteamPressureNetworkLogic.computeReliefBleedMb(segment.toPoolState(),
                    threshold,
                    SteamPressureNetworkLogic.RELIEF_MAX_RATE_MB_PER_TICK,
                    segment.supplyRatedMbar(), segment.tickSupplyMb(), segment.tickDemandMb());
            if (bleed <= 0) {
                continue;
            }
            MoltaFluidStack drained = segment.drain(template.copyWithAmount(bleed), FluidAction.EXECUTE, bleed);
            if (drained.isEmpty()) {
                continue;
            }
            bleeding = true;
            spawnVentParticles(serverLevel, facing);
        }
        if (bleeding) {
            setChanged();
        }
        if (bleeding != lastSyncedBleeding) {
            lastSyncedBleeding = bleeding;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void spawnVentParticles(ServerLevel serverLevel, Direction facing) {
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 0.85;
        double z = worldPosition.getZ() + 0.5;
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(), x, y, z, 3, 0.25, 0.08, 0.25, 0.08);
        if (tickCount % 4 == 0) {
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(),
                    x + facing.getStepX() * 0.45, y, z + facing.getStepZ() * 0.45,
                    1, 0.0, 0.0, 0.0, 0.02);
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("ReliefIndex", detentIndex);
        tag.putBoolean("Bleeding", bleeding);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        detentIndex = tag.getIntOr("ReliefIndex", 0);
        if (detentIndex < 0 || detentIndex >= DETENT_MBAR.length) {
            detentIndex = 0;
        }
        bleeding = tag.getBooleanOr("Bleeding", false);
        lastSyncedBleeding = bleeding;
        if (tag.getBooleanOr("Deployed", false)) {
            CompoundTag deployedTag = new CompoundTag();
            deployedTag.putBoolean("Deployed", true);
            animation.loadDeployTag(deployedTag);
        }
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }
}
