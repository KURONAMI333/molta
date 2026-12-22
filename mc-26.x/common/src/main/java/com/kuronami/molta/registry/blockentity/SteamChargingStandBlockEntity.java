package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.logic.BuggyPhysicsLogic;
import com.kuronami.molta.logic.SteamGearLogic;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Steam charging stand (1x1x1): a 4,000 mB steam buffer that fills a docked
 * backtank — or the worn backtank of a player standing next to it — at
 * {@link SteamGearLogic#CHARGE_RATE_MB_PER_TICK} mB per tick.
 */
public class SteamChargingStandBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int STEAM_CAPACITY_MB = 4000;

    private final MoltaFluidTank steamTank = new MoltaFluidTank(STEAM_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.STEAM.get());
    private final MoltaFluidHandler externalHandler = new ChargingStandHandler();

    private final MachineAnimation<SteamChargingStandBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    /** Reservation TTL (ticks) granted to an automaton heading for a refill. */
    public static final long RESERVATION_TTL_TICKS = 100L;

    private ItemStack docked = ItemStack.EMPTY;
    private boolean active;
    private boolean lastActiveSync;
    private java.util.UUID reservedAutomatonUuid;
    private long reservationExpireTick;

    public SteamChargingStandBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_CHARGING_STAND.get(), pos, state);
    }

    public MoltaFluidTank getSteamTank() {
        return steamTank;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public ItemStack getDocked() {
        return docked;
    }

    public void setDocked(ItemStack stack) {
        this.docked = stack == null ? ItemStack.EMPTY : stack;
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean hasDocked() {
        return docked != null && !docked.isEmpty();
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F,
                (float) steamTank.getFluidAmount() / STEAM_CAPACITY_MB));
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return externalHandler;
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        if (hasDocked()) {
            ItemStack drop = docked.copy();
            docked = ItemStack.EMPTY;
            ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (IMoltaMachine.shouldDropOnRemoval(pos)) {
            dropMachineContents(level, pos);
        }
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean charging = false;
        if (hasDocked() && docked.getItem() instanceof SteamBacktankItem) {
            charging = chargeInto(docked);
        } else {
            // Player standing next to the stand gets their worn backtank filled.
            List<Player> nearby = serverLevel.getEntitiesOfClass(Player.class,
                    new net.minecraft.world.phys.AABB(worldPosition).inflate(1.5));
            for (Player player : nearby) {
                ItemStack worn = SteamBacktankItem.wornBacktank(player);
                if (worn != null) {
                    charging |= chargeInto(worn);
                }
            }
        }
        // Near a steam buggy, top up its boiler from this stand's tank.
        List<SteamBuggyEntity> buggies = serverLevel.getEntitiesOfClass(SteamBuggyEntity.class,
                new net.minecraft.world.phys.AABB(worldPosition).inflate(2.5));
        for (SteamBuggyEntity buggy : buggies) {
            int space = BuggyPhysicsLogic.BOILER_CAPACITY_MB - buggy.getSteamMb();
            int moved = Math.min(space,
                    Math.min(SteamGearLogic.CHARGE_RATE_MB_PER_TICK, steamTank.getFluidAmount()));
            if (moved > 0) {
                MoltaFluidStack drained = steamTank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty()) {
                    buggy.setSteamMb(buggy.getSteamMb() + drained.getAmount());
                    charging = true;
                }
            }
        }
        active = charging;
        if (active != lastActiveSync) {
            lastActiveSync = active;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private boolean chargeInto(ItemStack backtank) {
        int moved = SteamBacktankItem.chargeAmount(backtank, steamTank.getFluidAmount(),
                SteamGearLogic.CHARGE_RATE_MB_PER_TICK);
        if (moved <= 0) {
            return false;
        }
        MoltaFluidStack drained = steamTank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return false;
        }
        SteamBacktankItem.fillSteam(backtank, drained.getAmount());
        setChanged();
        return true;
    }

    /**
     * Reserves this stand for one automaton. Succeeds when the stand is free,
     * held by the same automaton, or the previous reservation has expired.
     */
    public boolean tryReserve(java.util.UUID id, long nowTick) {
        if (id == null) {
            return false;
        }
        if (reservedAutomatonUuid != null && !reservedAutomatonUuid.equals(id)
                && nowTick < reservationExpireTick) {
            return false;
        }
        reservedAutomatonUuid = id;
        reservationExpireTick = nowTick + RESERVATION_TTL_TICKS;
        setChanged();
        return true;
    }

    /** Releases the reservation when it still belongs to {@code id}. */
    public void releaseReservation(java.util.UUID id) {
        if (id != null && id.equals(reservedAutomatonUuid)) {
            reservedAutomatonUuid = null;
            reservationExpireTick = 0L;
            setChanged();
        }
    }

    /** True when another automaton holds an unexpired reservation. */
    public boolean isReservedByOther(java.util.UUID id, long nowTick) {
        return reservedAutomatonUuid != null && !reservedAutomatonUuid.equals(id)
                && nowTick < reservationExpireTick;
    }

    @javax.annotation.Nullable
    public java.util.UUID getReservedAutomatonUuid() {
        return reservedAutomatonUuid;
    }

    public long getReservationExpireTick() {
        return reservationExpireTick;
    }

    /** Drains up to {@code maxMb} steam from the internal tank for an automaton refill. */
    public int drainForAutomaton(int maxMb) {
        if (maxMb <= 0) {
            return 0;
        }
        int before = steamTank.getFluidAmount();
        MoltaFluidStack drained = steamTank.drain(maxMb, MoltaFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty() || drained.getAmount() <= 0) {
            return 0;
        }
        if (steamTank.getFluidAmount() != before) {
            setChanged();
        }
        return drained.getAmount();
    }

    /** Charges {@code player}'s worn backtank for one tick; returns steam moved. */
    public int chargeWorn(Player player) {
        ItemStack worn = SteamBacktankItem.wornBacktank(player);
        if (worn == null) {
            return 0;
        }
        int before = SteamBacktankItem.getSteam(worn);
        return chargeInto(worn) ? SteamBacktankItem.getSteam(worn) - before : 0;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<SteamChargingStandBlockEntity> animation() {
        return animation;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        steamTank.save(tag.child("SteamTank"));
        if (hasDocked()) {
            tag.store("Docked", ItemStack.CODEC, docked);
        }
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("SteamTank").ifPresent(steamTank::load);
        docked = tag.read("Docked", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        active = tag.getBooleanOr("Active", false);
        lastActiveSync = active;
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
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final class ChargingStandHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return steamTank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return STEAM_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return steamTank.isFluidValid(0, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            return steamTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.STEAM.get()) {
                return MoltaFluidStack.EMPTY;
            }
            return steamTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return steamTank.drain(maxDrain, action);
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
}
