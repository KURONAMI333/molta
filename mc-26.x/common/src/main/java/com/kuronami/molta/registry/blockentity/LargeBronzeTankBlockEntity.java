package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;

/**
 * Large Bronze Tank monument controller: a 256,000 mB fluid reservoir owned by
 * one 3x3x3 placement. The controller carries the whole tank; every one of the
 * 27 cells exposes it through {@link IMoltaMachine#externalFluidHandler()} so
 * pipes can connect on any face. The synced tank contents drive the glass
 * window fluid level in {@code LargeBronzeTankRenderer}.
 */
public class LargeBronzeTankBlockEntity extends BlockEntity implements IMoltaMachine, GeoBlockEntity {
    public static final int CAPACITY_MB = 256_000;

    /** Ticks the work animation keeps playing after the last fluid transfer. */
    private static final int ACTIVITY_PULSE_TICKS = 40;

    private static final int SYNC_INTERVAL_TICKS = 10;

    private final MoltaFluidTank tank = new MoltaFluidTank(CAPACITY_MB) {
        @Override
        protected void onContentsChanged() {
            pulse();
            setChanged();
        }
    };

    private final MachineAnimation<LargeBronzeTankBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::animationStage);

    private int pulseTicks;
    private int lastSyncedAmount = -1;
    private MoltaFluidStack lastSyncedFluid = MoltaFluidStack.EMPTY;

    public LargeBronzeTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LARGE_BRONZE_TANK.get(), pos, state);
    }

    private void pulse() {
        pulseTicks = ACTIVITY_PULSE_TICKS;
    }

    public MoltaFluidTank getTank() {
        return tank;
    }

    public MoltaFluidStack getFluid() {
        return tank.getFluid();
    }

    public int getFluidAmount() {
        return tank.getFluidAmount();
    }

    public int comparatorOutput() {
        if (CAPACITY_MB <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(15,
                (int) Math.round(15.0 * tank.getFluidAmount() / CAPACITY_MB)));
    }

    @Override
    public boolean isActive() {
        return pulseTicks > 0;
    }

    private int animationStage() {
        return 0;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, (float) tank.getFluidAmount() / CAPACITY_MB));
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return tank;
    }

    @Override
    public void dropMachineContents(net.minecraft.world.level.Level level, BlockPos pos) {
        tank.setFluid(MoltaFluidStack.EMPTY);
        setChanged();
    }

    /** Set by the block's {@code playerWillDestroy} for creative breaks, consumed on removal. */
    private static final ThreadLocal<Boolean> SUPPRESS_NEXT_DROP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void suppressNextDrop() {
        SUPPRESS_NEXT_DROP.set(Boolean.TRUE);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (MachineFootprint.isCascadeSuppressed()) {
            return;
        }
        boolean pickupSuppressed = HammerPickupHelper.isSuppressingDrop(pos);
        try {
            MoltaFluidStack stored = getFluid().copy();
            if (!pickupSuppressed) {
                dropMachineContents(level, pos);
            }
            boolean suppressed = pickupSuppressed || Boolean.TRUE.equals(SUPPRESS_NEXT_DROP.get());
            if (!suppressed) {
                ItemStack drop = new ItemStack(ModItems.LARGE_BRONZE_TANK.get());
                if (!stored.isEmpty()) {
                    drop.set(ModDataComponents.TANK_FLUID.get(), MoltaSimpleFluidContent.copyOf(stored));
                }
                Block.popResource(level, pos, drop);
            }
        } finally {
            SUPPRESS_NEXT_DROP.set(Boolean.FALSE);
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    // ------------------------------------------------------------------
    // Ticking and sync
    // ------------------------------------------------------------------

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (pulseTicks > 0) {
            pulseTicks--;
        }
        MoltaFluidStack fluid = tank.getFluid();
        boolean changed = tank.getFluidAmount() != lastSyncedAmount
                || !MoltaFluidStack.isSameFluidSameComponents(fluid, lastSyncedFluid);
        if (changed || serverLevel.getGameTime() % SYNC_INTERVAL_TICKS == 0L) {
            lastSyncedAmount = tank.getFluidAmount();
            lastSyncedFluid = fluid.copy();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    // ------------------------------------------------------------------
    // Persistence / client sync
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.save(output.child("Tank"));
        output.putInt("Pulse", pulseTicks);
        output.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (input.child("Tank").isPresent()) {
            input.child("Tank").ifPresent(tank::load);
        } else {
            tank.setFluid(MoltaFluidStack.EMPTY);
        }
        pulseTicks = input.getIntOr("Pulse", 0);
        loadDeployTag(input);
    }

    private void loadDeployTag(ValueInput input) {
        if (input.getBooleanOr(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, false)) {
            CompoundTag deployTag = new CompoundTag();
            deployTag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, true);
            animation.loadDeployTag(deployTag);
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
}
