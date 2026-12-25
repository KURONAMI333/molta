package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import com.kuronami.molta.registry.block.LargeBronzeTankBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
        tag.putInt("Pulse", pulseTicks);
        tag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Tank")) {
            tank.readFromNBT(tag.getCompound("Tank"));
        } else {
            tank.setFluid(MoltaFluidStack.EMPTY);
        }
        pulseTicks = tag.getInt("Pulse");
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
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
            for (Vec3i offset : LargeBronzeTankBlock.FOOTPRINT.worldOffsets(dir)) {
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
