package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.machine.MachineVisualState;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.menu.SteamDronePortMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.kuronami.molta.transfer.MoltaItemInventory;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Steam drone port: holds 8,000 mB steam, 16,000 mB cargo fluid and 18 cargo
 * slots (served in a 6x3 grid). A linked port (targetPos != null) is a sender that dispatches cargo
 * through an OriTech-style timer flight: the port itself plays the GeckoLib
 * takeoff / away / landing clips and the receiver receives an
 * {@link IncomingTransfer} that lands with a matching GeckoLib clip. No
 * {@code SteamDroneEntity} is spawned, so long routes no longer stutter or
 * lose cargo to chunk unloads. An unlinked port pushes delivered cargo into
 * adjacent NORMAL-connected pipes.
 */
public class SteamDronePortBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int STEAM_CAPACITY_MB = 8000;
    public static final int CARGO_CAPACITY_MB = 16000;
    public static final int INVENTORY_SLOTS = 18;
    public static final int EXPORT_INTERVAL = 10;
    public static final int MAX_CARGO_FLUID_MB = 8000;
    public static final int BATCH_MIN_SLOTS = 4;
    public static final int BATCH_MIN_ITEMS = 192;
    public static final int BATCH_MIN_FLUID_MB = 4000;
    public static final int BATCH_QUIET_TICKS = 40;
    public static final int BATCH_MAX_WAIT_TICKS = 120;
    public static final int TAKEOFF_TICKS = 100;
    public static final int LANDING_TICKS = 100;
    public static final int FLIGHT_TICKS = 200;
    public static final double SHORT_RANGE_MAX_DISTANCE = 36.0;
    public static final int SHORT_DWELL_TICKS = 14;
    public static final int MAX_PENDING_INCOMING_TRANSFERS = 4;

    /** Drone state machine for the port's built-in GeckoLib drone. */
    public enum DroneFlightState {
        PARKED,
        TAKING_OFF,
        AWAY,
        LANDING
    }

    /** Cargo queued at a receiver port with its scheduled arrival time. */
    public static final class IncomingTransfer {
        private long arrivesAt;
        private final BlockPos senderPos;
        private final boolean shortRange;
        private List<ItemStack> items;
        private MoltaFluidStack fluid;

        public IncomingTransfer(List<ItemStack> items, MoltaFluidStack fluid, long arrivesAt, BlockPos senderPos) {
            this(items, fluid, arrivesAt, senderPos, false);
        }

        public IncomingTransfer(List<ItemStack> items, MoltaFluidStack fluid, long arrivesAt, BlockPos senderPos,
                boolean shortRange) {
            this.arrivesAt = arrivesAt;
            this.senderPos = senderPos.immutable();
            this.shortRange = shortRange;
            this.items = new ArrayList<>();
            if (items != null) {
                for (ItemStack stack : items) {
                    if (stack != null && !stack.isEmpty()) {
                        this.items.add(stack.copy());
                    }
                }
            }
            this.fluid = fluid == null || fluid.isEmpty() ? MoltaFluidStack.EMPTY : fluid.copy();
        }

        public long getArrivesAt() {
            return arrivesAt;
        }

        public BlockPos getSenderPos() {
            return senderPos;
        }

        /** True when the sender's own drone flies directly to this port over a short low-altitude route. */
        public boolean isShortRange() {
            return shortRange;
        }

        public List<ItemStack> getItems() {
            return items;
        }

        public MoltaFluidStack getFluid() {
            return fluid;
        }

        public boolean isEmpty() {
            if (!fluid.isEmpty()) {
                return false;
            }
            for (ItemStack stack : items) {
                if (!stack.isEmpty()) {
                    return false;
                }
            }
            return true;
        }
    }

    private final MoltaFluidTank steamTank = new MoltaFluidTank(STEAM_CAPACITY_MB, ModFluids::isAnySteam) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaFluidTank cargoFluidTank = new MoltaFluidTank(CARGO_CAPACITY_MB, SteamDronePortBlockEntity::isCargoFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaItemInventory inventory = new MoltaItemInventory(INVENTORY_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (MoltaItemData.getBlockEntityData(stack) != null) {
                return false;
            }
            return stack.getItem().canFitInsideContainerItems() && super.isItemValid(slot, stack);
        }
    };
    private final MoltaFluidHandler externalFluidHandler = new CombinedFluidHandler();
    private final MoltaFluidHandler bucketFluidHandler = new BucketFluidHandler();

    private final MachineAnimation<SteamDronePortBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0) {
                @Override
                public String animationNameForCurrentPhase() {
                    if (flightState != DroneFlightState.PARKED) {
                        if (shortRangeFlight) {
                            return "animation." + machineId() + ".short_flight";
                        }
                        return switch (flightState) {
                            case PARKED -> "animation." + machineId() + ".idle";
                            case TAKING_OFF -> "animation." + machineId() + ".takeoff";
                            case AWAY -> "animation." + machineId() + ".idle_empty";
                            case LANDING -> "animation." + machineId() + ".landing";
                        };
                    }
                    long now = level != null ? level.getGameTime() : 0L;
                    if (isShortRangePadReserved(now)) {
                        return "animation." + machineId() + ".idle_empty";
                    }
                    return super.animationNameForCurrentPhase();
                }

                @Override
                public MachineVisualState.Phase currentPhase() {
                    if (flightState != DroneFlightState.PARKED) {
                        if (shortRangeFlight) {
                            // Short-range flight loops the continuous rotor clip for both legs
                            // and the dwell on the receiver pad.
                            return MachineVisualState.Phase.IDLE;
                        }
                        // Takeoff and landing use play-and-hold clips and unthrottled,
                        // clearly audible sound keyframes (steam puff, lock, whooshes).
                        return switch (flightState) {
                            case TAKING_OFF, LANDING -> MachineVisualState.Phase.DEPLOY;
                            case AWAY -> MachineVisualState.Phase.IDLE;
                            case PARKED -> MachineVisualState.Phase.IDLE;
                        };
                    }
                    return super.currentPhase();
                }

                @Override
                public double speedForCurrentPhase() {
                    return 1.0;
                }
            };

    @Nullable
    private BlockPos targetPos;
    private DroneFlightState flightState = DroneFlightState.PARKED;
    private int stateTicks;
    private long flightArrivalTick;
    private boolean shortRangeFlight;
    private int shortRangeLegTicks;
    private boolean shortRangeReceiving;
    private long shortRangeHiddenUntilTick;
    private long flightStartGameTime;
    private double targetPadX;
    private double targetPadY;
    private double targetPadZ;
    private final List<IncomingTransfer> incomingTransfers = new ArrayList<>();
    private int tickCount;
    private boolean cargoSnapshotValid;
    private long batchStartTick = -1L;
    private long lastCargoChangeTick = -1L;
    private int lastCargoSlotCount;
    private int lastCargoItemCount;
    private int lastCargoFluidMb;

    public SteamDronePortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_DRONE_PORT.get(), pos, state);
    }

    /** Cargo tank accepts every fluid except steam and superheated steam. */
    public static boolean isCargoFluid(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return !ModFluids.isAnySteam(stack)
                && fluid != ModFluids.SUPERHEATED_STEAM.get()
                && fluid != ModFluids.SUPERHEATED_STEAM_FLOWING.get();
    }

    /** Steam consumed by a flight of {@code distance} blocks. */
    public static int flightSteamCost(double distance) {
        return Math.min(1600, 200 + (int) Math.round(Math.sqrt(Math.max(0.0, distance)) * 40.0));
    }

    /** One-way tick count for a direct short-range leg: 44 to 110 ticks. */
    public static int computeShortRangeLegTicks(double distance) {
        return Math.max(44, Math.min(110, 32 + (int) Math.round(Math.max(0.0, distance) * 2.4)));
    }

    /**
     * Converts a world-space horizontal displacement into the port model's local
     * X/Z, inverting GeckoLib's {@code rotateBlock} for the controller facing
     * (NORTH 0, WEST 90, SOUTH 180, EAST 270 degrees around Y).
     */
    public static double[] worldDeltaToModel(Direction facing, double worldDx, double worldDz) {
        return switch (facing) {
            case NORTH -> new double[] { worldDx, worldDz };
            case SOUTH -> new double[] { -worldDx, -worldDz };
            case WEST -> new double[] { -worldDz, worldDx };
            case EAST -> new double[] { worldDz, -worldDx };
            default -> new double[] { worldDx, worldDz };
        };
    }

    /**
     * World-space centre of the 2x2 pad surface. Matches the GeckoLib model offset
     * ({@code SteamDronePortRenderer.render} shift + GeoBlockRenderer 0.5 block centring)
     * so the short-range drone lands exactly on the receiving port's pad regardless of
     * either port's facing.
     */
    public Vec3 getPadWorldCenter() {
        Direction facing = getBlockState().getValue(SteamDronePortBlock.FACING);
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        return new Vec3(
                worldPosition.getX() + 0.5 + 0.5 * right.getStepX() + 0.5 * back.getStepX(),
                worldPosition.getY(),
                worldPosition.getZ() + 0.5 + 0.5 * right.getStepZ() + 0.5 * back.getStepZ());
    }

    public MoltaFluidTank getSteamTank() {
        return steamTank;
    }

    public MoltaFluidTank getCargoFluidTank() {
        return cargoFluidTank;
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public int getSlots() {
        return inventory.getSlots();
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getCargoFluidAmount() {
        return cargoFluidTank.getFluidAmount();
    }

    public MoltaItemHandler externalItemHandler() {
        return inventory;
    }

    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    /** Direct player bucket handler: steam fill-only, cargo fill and drain regardless of mode. */
    public MoltaFluidHandler bucketFluidHandler() {
        return bucketFluidHandler;
    }

    @Nullable
    public BlockPos getTargetPos() {
        return targetPos;
    }

    public void setTargetPos(@Nullable BlockPos pos) {
        BlockPos next = pos == null ? null : pos.immutable();
        if (next == null ? targetPos == null : next.equals(targetPos)) {
            return;
        }
        targetPos = next;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public boolean isSenderMode() {
        return targetPos != null;
    }

    public boolean hasActiveDrone() {
        return flightState != DroneFlightState.PARKED || !incomingTransfers.isEmpty();
    }

    /** Legacy hook kept for the retired entity flight class; port flights are state-machine driven. */
    public void clearActiveDrone(UUID droneUuid) {
        // No-op: the port's own GeckoLib drone finishes its cycle through DroneFlightState.
    }

    public DroneFlightState getFlightState() {
        return flightState;
    }

    public int getStateTicks() {
        return stateTicks;
    }

    public long getFlightArrivalTick() {
        return flightArrivalTick;
    }

    /** True while the current flight is a direct low-altitude short-range flight. */
    public boolean isShortRangeFlight() {
        return shortRangeFlight;
    }

    /** True while the port's drone is flying a short-range leg or dwelling on the receiver pad. */
    public boolean isShortRangeFlightActive() {
        return shortRangeFlight && flightState != DroneFlightState.PARKED;
    }

    public int getShortRangeLegTicks() {
        return shortRangeLegTicks;
    }

    /** Server game time at which the current flight's TAKING_OFF leg started. */
    public long getFlightStartGameTime() {
        return flightStartGameTime;
    }

    /** True while a short-range transfer addressed to this port is still in flight or unloading. */
    public boolean isShortRangeReceiving() {
        return shortRangeReceiving;
    }

    public long getShortRangeHiddenUntilTick() {
        return shortRangeHiddenUntilTick;
    }

    public double getTargetPadX() {
        return targetPadX;
    }

    public double getTargetPadY() {
        return targetPadY;
    }

    public double getTargetPadZ() {
        return targetPadZ;
    }

    /** True when this port's own parked drone must stay hidden for a visiting short-range drone. */
    public boolean isShortRangePadReserved(long gameTime) {
        return shortRangeReceiving || gameTime < shortRangeHiddenUntilTick;
    }

    public boolean hasShortRangeIncoming() {
        for (IncomingTransfer transfer : incomingTransfers) {
            if (transfer.shortRange) {
                return true;
            }
        }
        return false;
    }

    /** True while a short-range transfer addressed to this port has not arrived yet. */
    public boolean hasUpcomingShortRangeIncoming(long now) {
        for (IncomingTransfer transfer : incomingTransfers) {
            if (transfer.shortRange && transfer.arrivesAt > now) {
                return true;
            }
        }
        return false;
    }

    public List<IncomingTransfer> getIncomingTransfers() {
        return List.copyOf(incomingTransfers);
    }

    public boolean isActive() {
        return flightState != DroneFlightState.PARKED;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, steamTank.getFluidAmount() / (float) STEAM_CAPACITY_MB));
    }

    /**
     * Inserts delivered items into the cargo slots.
     *
     * @return the stacks that could not be inserted (empty when all fit)
     */
    public List<ItemStack> receiveItems(List<ItemStack> incoming) {
        ReceiveItemsResult result = receiveItemsInternal(incoming);
        if (result.moved) {
            setChanged();
            syncToClient();
        }
        return result.leftover;
    }

    private record ReceiveItemsResult(List<ItemStack> leftover, boolean moved) {
    }

    private ReceiveItemsResult receiveItemsInternal(List<ItemStack> incoming) {
        List<ItemStack> leftover = new ArrayList<>();
        if (incoming == null) {
            return new ReceiveItemsResult(leftover, false);
        }
        boolean moved = false;
        for (ItemStack stack : incoming) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = MoltaTransfer.insertItemStacked(inventory, stack.copy(), false);
            if (remainder.getCount() != stack.getCount()) {
                moved = true;
            }
            if (!remainder.isEmpty()) {
                leftover.add(remainder);
            }
        }
        return new ReceiveItemsResult(leftover, moved);
    }

    /**
     * Fills the cargo tank with delivered fluid.
     *
     * @return the fluid that did not fit (empty when all was accepted)
     */
    public MoltaFluidStack receiveFluid(MoltaFluidStack incoming) {
        ReceiveFluidResult result = receiveFluidInternal(incoming);
        if (result.moved) {
            setChanged();
            syncToClient();
        }
        return result.leftover;
    }

    private record ReceiveFluidResult(MoltaFluidStack leftover, boolean moved) {
    }

    private ReceiveFluidResult receiveFluidInternal(MoltaFluidStack incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return new ReceiveFluidResult(MoltaFluidStack.EMPTY, false);
        }
        int filled = cargoFluidTank.fill(incoming, MoltaFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) {
            return new ReceiveFluidResult(incoming.copy(), false);
        }
        if (filled >= incoming.getAmount()) {
            return new ReceiveFluidResult(MoltaFluidStack.EMPTY, true);
        }
        MoltaFluidStack rest = incoming.copy();
        rest.setAmount(incoming.getAmount() - filled);
        return new ReceiveFluidResult(rest, true);
    }

    /**
     * True when the port can accept the entire incoming cargo (all items and fluid)
     * alongside any already queued {@link #incomingTransfers}.
     */
    public boolean canAcceptCargo(List<ItemStack> incomingItems, MoltaFluidStack fluid) {
        if (incomingTransfers.size() >= MAX_PENDING_INCOMING_TRANSFERS) {
            return false;
        }
        if (incomingItems != null && !incomingItems.isEmpty()) {
            MoltaItemInventory simulated = new MoltaItemInventory(INVENTORY_SLOTS);
            for (int slot = 0; slot < INVENTORY_SLOTS; slot++) {
                simulated.setStackInSlot(slot, inventory.getStackInSlot(slot).copy());
            }
            for (IncomingTransfer pending : incomingTransfers) {
                for (ItemStack pendingStack : pending.items) {
                    if (pendingStack == null || pendingStack.isEmpty()) {
                        continue;
                    }
                    if (!MoltaTransfer.insertItemStacked(simulated, pendingStack.copy(), false).isEmpty()) {
                        return false;
                    }
                }
            }
            for (ItemStack stack : incomingItems) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                if (!inventory.isItemValid(0, stack)) {
                    return false;
                }
                if (!MoltaTransfer.insertItemStacked(simulated, stack.copy(), false).isEmpty()) {
                    return false;
                }
            }
        }
        if (fluid != null && !fluid.isEmpty()) {
            if (!isCargoFluid(fluid)) {
                return false;
            }
            long pendingFluid = 0L;
            for (IncomingTransfer pending : incomingTransfers) {
                if (!pending.fluid.isEmpty()) {
                    if (!pending.fluid.isFluidEqual(fluid)) {
                        return false;
                    }
                    pendingFluid += pending.fluid.getAmount();
                }
            }
            long totalNeeded = pendingFluid + fluid.getAmount();
            if (totalNeeded > Integer.MAX_VALUE) {
                return false;
            }
            MoltaFluidStack simOffer = fluid.copyWithAmount((int) totalNeeded);
            if (cargoFluidTank.fill(simOffer, MoltaFluidHandler.FluidAction.SIMULATE) < simOffer.getAmount()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Sender launch: consumes steam and cargo, registers an
     * {@link IncomingTransfer} at the target port and starts the port's own
     * takeoff animation. Nothing is spawned in the world.
     */
    public boolean tryLaunchDrone(ServerLevel serverLevel) {
        if (targetPos == null || flightState != DroneFlightState.PARKED) {
            return false;
        }
        if (!serverLevel.isLoaded(targetPos)
                || !(serverLevel.getBlockEntity(targetPos) instanceof SteamDronePortBlockEntity targetPort)
                || targetPort == this) {
            return false;
        }
        List<ItemStack> cargoItems = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                cargoItems.add(stack.copy());
            }
        }
        MoltaFluidStack cargoFluid = cargoFluidTank.getFluid().copy();
        if (cargoFluid.getAmount() > MAX_CARGO_FLUID_MB) {
            cargoFluid.setAmount(MAX_CARGO_FLUID_MB);
        }
        if (cargoItems.isEmpty() && cargoFluid.isEmpty()) {
            return false;
        }
        double distance = Math.sqrt(worldPosition.distSqr(targetPos));
        int cost = flightSteamCost(distance);
        if (steamTank.getFluidAmount() < cost) {
            return false;
        }
        if (!targetPort.canAcceptCargo(cargoItems, cargoFluid)) {
            // The receiver cannot fit the full cargo: do not burn steam on an undeliverable flight.
            return false;
        }
        boolean shortRange = distance <= SHORT_RANGE_MAX_DISTANCE;
        if (shortRange && (targetPort.getFlightState() != DroneFlightState.PARKED
                || targetPort.isShortRangePadReserved(serverLevel.getGameTime()))) {
            // The receiver is landing its own drone or already reserved for another visiting
            // short-range drone; wait so two drones never overlap on the same pad.
            return false;
        }
        int legTicks = shortRange ? computeShortRangeLegTicks(distance) : 0;
        long departureTick = serverLevel.getGameTime();
        long arrivalTick = departureTick + (shortRange ? legTicks : FLIGHT_TICKS);
        steamTank.drain(cost, MoltaFluidHandler.FluidAction.EXECUTE);
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
        if (!cargoFluid.isEmpty()) {
            cargoFluidTank.drain(cargoFluid.getAmount(), MoltaFluidHandler.FluidAction.EXECUTE);
        }
        shortRangeFlight = shortRange;
        shortRangeLegTicks = legTicks;
        flightStartGameTime = departureTick;
        if (shortRange) {
            Vec3 targetPad = targetPort.getPadWorldCenter();
            targetPadX = targetPad.x;
            targetPadY = targetPad.y;
            targetPadZ = targetPad.z;
        } else {
            targetPadX = 0.0;
            targetPadY = 0.0;
            targetPadZ = 0.0;
        }
        targetPort.addIncomingTransfer(new IncomingTransfer(
                cargoItems, cargoFluid, arrivalTick, worldPosition, shortRange));
        if (shortRange) {
            targetPort.noteShortRangeArrival(arrivalTick, legTicks);
            playShortRangeSound(serverLevel, worldPosition, ModSounds.STEAM_PUFF.get(), 0.45F, 1.05F);
        }
        flightArrivalTick = arrivalTick;
        setFlightState(DroneFlightState.TAKING_OFF);
        resetCargoBatchState();
        setChanged();
        return true;
    }

    private void resetCargoBatchState() {
        cargoSnapshotValid = false;
        batchStartTick = -1L;
        lastCargoChangeTick = -1L;
        lastCargoSlotCount = 0;
        lastCargoItemCount = 0;
        lastCargoFluidMb = 0;
    }

    /** Reserves the receiver pad for a visiting short-range drone and schedules when it may reappear. */
    private void noteShortRangeArrival(long arrivalTick, int legTicks) {
        // Keep the pad hidden through the dwell and the early climb of the return leg, so the
        // receiver's own drone does not pop in while the visitor is still above the pad.
        shortRangeHiddenUntilTick = Math.max(shortRangeHiddenUntilTick,
                arrivalTick + SHORT_DWELL_TICKS + Math.max(12L, Math.round(legTicks * 0.25D)));
        shortRangeReceiving = true;
        setChanged();
        syncToClient();
    }

    private static void playShortRangeSound(ServerLevel level, BlockPos pos, SoundEvent sound,
            float volume, float pitch) {
        if (pos == null || sound == null) {
            return;
        }
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void addIncomingTransfer(IncomingTransfer transfer) {
        incomingTransfers.add(transfer);
        setChanged();
        syncToClient();
    }

    /** Removes (and returns) pending transfers sent by {@code sender} for safe break handling. */
    private List<IncomingTransfer> removeIncomingFrom(BlockPos sender) {
        List<IncomingTransfer> removed = new ArrayList<>();
        incomingTransfers.removeIf(transfer -> {
            if (transfer.senderPos.equals(sender)) {
                removed.add(transfer);
                return true;
            }
            return false;
        });
        if (!removed.isEmpty()) {
            long now = level != null ? level.getGameTime() : 0L;
            shortRangeReceiving = hasUpcomingShortRangeIncoming(now);
            if (!shortRangeReceiving) {
                shortRangeHiddenUntilTick = 0L;
            }
            setChanged();
            syncToClient();
        }
        return removed;
    }

    private void setFlightState(DroneFlightState next) {
        if (flightState == next) {
            return;
        }
        flightState = next;
        stateTicks = 0;
        if (next == DroneFlightState.PARKED) {
            flightArrivalTick = 0L;
            shortRangeFlight = false;
        } else {
            // A launching or landing port should not wait for the placement deploy clip.
            animation.markDeployed();
        }
        setChanged();
        syncToClient();
    }

    private void advanceFlightState(ServerLevel serverLevel) {
        switch (flightState) {
            case PARKED -> stateTicks = 0;
            case TAKING_OFF -> {
                stateTicks++;
                if (shortRangeFlight) {
                    if (stateTicks >= shortRangeLegTicks) {
                        // Touchdown on the receiver pad: cargo arrives at this exact game time.
                        playShortRangeSound(serverLevel, receiverSoundPos(),
                                ModSounds.DEPLOY_LOCK.get(), 0.5F, 1.05F);
                        setFlightState(DroneFlightState.AWAY);
                    }
                } else if (stateTicks >= TAKEOFF_TICKS) {
                    setFlightState(DroneFlightState.AWAY);
                }
            }
            case AWAY -> {
                if (shortRangeFlight) {
                    stateTicks++;
                    if (stateTicks >= SHORT_DWELL_TICKS) {
                        // Lift off from the receiver pad for the low-altitude return leg.
                        playShortRangeSound(serverLevel, receiverSoundPos(),
                                ModSounds.TUBE_WHOOSH.get(), 0.35F, 1.15F);
                        setFlightState(DroneFlightState.LANDING);
                    }
                } else if (flightArrivalTick > 0L && serverLevel.getGameTime() >= flightArrivalTick) {
                    setFlightState(DroneFlightState.LANDING);
                }
            }
            case LANDING -> {
                stateTicks++;
                int landingTicks = shortRangeFlight ? shortRangeLegTicks : LANDING_TICKS;
                if (stateTicks >= landingTicks) {
                    boolean returnedFromShortRange = shortRangeFlight;
                    setFlightState(DroneFlightState.PARKED);
                    if (returnedFromShortRange) {
                        playShortRangeSound(serverLevel, worldPosition,
                                ModSounds.DEPLOY_LOCK.get(), 0.45F, 0.95F);
                    }
                }
            }
        }
    }

    private BlockPos receiverSoundPos() {
        return targetPos != null ? targetPos : worldPosition;
    }

    private void startReceiverLandingIfDue(ServerLevel serverLevel) {
        if (flightState != DroneFlightState.PARKED) {
            return;
        }
        long now = serverLevel.getGameTime();
        for (IncomingTransfer transfer : incomingTransfers) {
            if (transfer.shortRange) {
                // The sender's own drone lands directly on this pad; no receiver-local clip.
                continue;
            }
            long untilArrival = transfer.arrivesAt - now;
            if (untilArrival > 0L && untilArrival <= LANDING_TICKS) {
                setFlightState(DroneFlightState.LANDING);
                return;
            }
        }
    }

    private void processArrivedTransfers(ServerLevel serverLevel) {
        if (incomingTransfers.isEmpty()) {
            return;
        }
        long now = serverLevel.getGameTime();
        boolean changed = false;
        for (int i = incomingTransfers.size() - 1; i >= 0; i--) {
            IncomingTransfer transfer = incomingTransfers.get(i);
            if (transfer.arrivesAt > now) {
                continue;
            }
            if (!transfer.items.isEmpty()) {
                ReceiveItemsResult res = receiveItemsInternal(transfer.items);
                transfer.items = res.leftover;
                changed |= res.moved;
            }
            if (!transfer.fluid.isEmpty()) {
                ReceiveFluidResult res = receiveFluidInternal(transfer.fluid);
                transfer.fluid = res.leftover;
                changed |= res.moved;
            }
            if (transfer.isEmpty()) {
                incomingTransfers.remove(i);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
            syncToClient();
        }
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        // A short-range flight unloaded with the sender chunk can resume with absolute game time
        // far past its drawn timeline. Retire it instead of leaving the state machine stuck.
        // Strict '>' lets a normally ticking flight finish its final LANDING tick (and its lock
        // sound) inside advanceFlightState instead of being pre-empted one tick early.
        if (shortRangeFlight && flightState != DroneFlightState.PARKED && shortRangeLegTicks > 0
                && flightStartGameTime > 0L
                && serverLevel.getGameTime() - flightStartGameTime
                        > shortRangeLegTicks * 2L + SHORT_DWELL_TICKS) {
            setFlightState(DroneFlightState.PARKED);
        }
        advanceFlightState(serverLevel);
        startReceiverLandingIfDue(serverLevel);
        processArrivedTransfers(serverLevel);
        long now = serverLevel.getGameTime();
        boolean receivingNow = hasUpcomingShortRangeIncoming(now);
        if (receivingNow != shortRangeReceiving) {
            shortRangeReceiving = receivingNow;
            setChanged();
            syncToClient();
        }
        if (isSenderMode()) {
            // Batch thresholds and quiet windows are multiples of EXPORT_INTERVAL, so evaluating
            // on that cadence keeps launch timing exact without retrying canAcceptCargo every tick.
            if (tickCount % EXPORT_INTERVAL == 0) {
                tickSenderBatchLaunch(serverLevel, now);
            }
        } else {
            resetCargoBatchState();
            if (tickCount % EXPORT_INTERVAL == 0) {
                pushItemsToAdjacentPipes(serverLevel);
            }
            pushFluidToAdjacentPipes(serverLevel);
        }
    }

    /**
     * Delay a sender's automatic launch so a burst of pipe deliveries can board the
     * same drone. The batch launches at once when it is large enough, after
     * {@link #BATCH_QUIET_TICKS} without new cargo, or after
     * {@link #BATCH_MAX_WAIT_TICKS} of waiting, whichever comes first.
     */
    private void tickSenderBatchLaunch(ServerLevel serverLevel, long now) {
        int occupiedSlots = 0;
        int totalItems = 0;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                occupiedSlots++;
                totalItems += stack.getCount();
            }
        }
        int fluidMb = cargoFluidTank.getFluidAmount();
        boolean hasCargo = totalItems > 0 || fluidMb > 0;
        if (!hasCargo) {
            resetCargoBatchState();
            lastCargoChangeTick = now;
            return;
        }
        boolean cargoIncreased = !cargoSnapshotValid
                || totalItems > lastCargoItemCount
                || fluidMb > lastCargoFluidMb
                || occupiedSlots > lastCargoSlotCount;
        cargoSnapshotValid = true;
        lastCargoSlotCount = occupiedSlots;
        lastCargoItemCount = totalItems;
        lastCargoFluidMb = fluidMb;
        if (cargoIncreased || batchStartTick < 0L) {
            lastCargoChangeTick = now;
            if (batchStartTick < 0L) {
                batchStartTick = now;
            }
        }
        if (flightState != DroneFlightState.PARKED) {
            return;
        }
        boolean thresholdReached = occupiedSlots >= BATCH_MIN_SLOTS
                || totalItems >= BATCH_MIN_ITEMS
                || fluidMb >= BATCH_MIN_FLUID_MB;
        boolean quiet = now - lastCargoChangeTick >= BATCH_QUIET_TICKS;
        boolean maxWait = now - batchStartTick >= BATCH_MAX_WAIT_TICKS;
        if (thresholdReached || quiet || maxWait) {
            tryLaunchDrone(serverLevel);
        }
    }

    private void syncToClient() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private List<BlockPos> occupiedCells() {
        Direction facing = getBlockState().getValue(SteamDronePortBlock.FACING);
        return MachinePlacementSupport.occupiedPositions(worldPosition, facing, SteamDronePortBlock.FOOTPRINT);
    }

    private void pushItemsToAdjacentPipes(ServerLevel serverLevel) {
        boolean movedAny = false;
        List<BlockPos> cells = occupiedCells();
        Set<BlockPos> ownCells = new HashSet<>(cells);
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            Set<BlockPos> visitedPipes = new HashSet<>();
            for (BlockPos cell : cells) {
                for (Direction dir : Direction.values()) {
                    if (remaining.isEmpty()) {
                        break;
                    }
                    BlockPos neighborPos = cell.relative(dir);
                    if (ownCells.contains(neighborPos) || visitedPipes.contains(neighborPos)) {
                        continue;
                    }
                    if (!serverLevel.isLoaded(neighborPos)) {
                        continue;
                    }
                    if (!(serverLevel.getBlockEntity(neighborPos) instanceof ItemPipeBlockEntity pipe)) {
                        continue;
                    }
                    Direction pipeSide = dir.getOpposite();
                    if (pipe.connection(pipeSide) != PipeConnection.NORMAL) {
                        continue;
                    }
                    visitedPipes.add(neighborPos);
                    ItemStack simulated = pipe.pushIntoNetwork(remaining.copy(), pipeSide, true);
                    int insertable = remaining.getCount() - simulated.getCount();
                    if (insertable <= 0) {
                        continue;
                    }
                    ItemStack offer = remaining.copyWithCount(insertable);
                    ItemStack left = pipe.pushIntoNetwork(offer, pipeSide, false);
                    int moved = insertable - left.getCount();
                    if (moved > 0) {
                        remaining.shrink(moved);
                        movedAny = true;
                    }
                }
            }
            if (remaining.getCount() != stack.getCount()) {
                inventory.setStackInSlot(slot, remaining);
            }
        }
        if (movedAny) {
            setChanged();
        }
    }

    private void pushFluidToAdjacentPipes(ServerLevel serverLevel) {
        MoltaFluidStack fluid = cargoFluidTank.getFluidInTank(0);
        if (fluid.isEmpty()) {
            return;
        }
        int remaining = Math.min(FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK, fluid.getAmount());
        List<BlockPos> cells = occupiedCells();
        Set<BlockPos> ownCells = new HashSet<>(cells);
        Set<BlockPos> visitedPipes = new HashSet<>();
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) {
                    break;
                }
                BlockPos neighborPos = cell.relative(dir);
                if (ownCells.contains(neighborPos) || visitedPipes.contains(neighborPos)) {
                    continue;
                }
                if (!serverLevel.isLoaded(neighborPos)) {
                    continue;
                }
                if (!(serverLevel.getBlockEntity(neighborPos) instanceof FluidPipeBlockEntity pipe)) {
                    continue;
                }
                Direction pipeSide = dir.getOpposite();
                if (pipe.connection(pipeSide) != PipeConnection.NORMAL) {
                    continue;
                }
                visitedPipes.add(neighborPos);
                MoltaFluidStack poolFluid = pipe.getPoolFluid();
                if (!poolFluid.isEmpty() && !poolFluid.isFluidEqual(fluid)) {
                    continue;
                }
                MoltaFluidStack offer = fluid.copyWithAmount(remaining);
                if (!pipe.canCarry(offer)) {
                    continue;
                }
                MoltaFluidHandler dest = pipe.handler(pipeSide);
                int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
                if (accepted <= 0) {
                    continue;
                }
                offer.setAmount(accepted);
                int moved = dest.fill(offer, MoltaFluidHandler.FluidAction.EXECUTE);
                if (moved > 0) {
                    cargoFluidTank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
                    remaining -= moved;
                    setChanged();
                }
            }
            if (remaining <= 0) {
                break;
            }
        }
    }

    /** Drops the cargo inventory and any in-transit cargo at {@code pos}; called when the block is broken. */
    public void dropMachineContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                spawnItemDrop(level, pos, stack.copy());
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        // A departing drone's cargo lives on the receiver as an IncomingTransfer.
        // Cancelling it here and dropping the payload at this port keeps losses at zero.
        if (targetPos != null && flightState != DroneFlightState.PARKED
                && level instanceof ServerLevel serverLevel && serverLevel.isLoaded(targetPos)
                && serverLevel.getBlockEntity(targetPos) instanceof SteamDronePortBlockEntity target
                && target != this) {
            for (IncomingTransfer canceled : target.removeIncomingFrom(worldPosition)) {
                dropTransfer(level, pos, canceled);
            }
        }
        // Transfers held here (including full-receiver leftovers) go back to the
        // sender when possible, otherwise they are dropped at this port.
        for (IncomingTransfer transfer : incomingTransfers) {
            if (level instanceof ServerLevel serverLevel && serverLevel.isLoaded(transfer.senderPos)
                    && serverLevel.getBlockEntity(transfer.senderPos) instanceof SteamDronePortBlockEntity sender
                    && sender != this) {
                List<ItemStack> leftoverItems = sender.receiveItems(transfer.items);
                for (ItemStack leftover : leftoverItems) {
                    spawnItemDrop(level, pos, leftover);
                }
                MoltaFluidStack leftoverFluid = sender.receiveFluid(transfer.fluid);
                dropOrPushFluid(level, pos, leftoverFluid);
            } else {
                dropTransfer(level, pos, transfer);
            }
        }
        incomingTransfers.clear();
        shortRangeReceiving = false;
        MoltaFluidStack cargoFluid = cargoFluidTank.getFluid().copy();
        if (!cargoFluid.isEmpty()) {
            cargoFluidTank.drain(cargoFluid.getAmount(), MoltaFluidHandler.FluidAction.EXECUTE);
            dropOrPushFluid(level, pos, cargoFluid);
        }
    }

    private void dropTransfer(Level level, BlockPos pos, IncomingTransfer transfer) {
        for (ItemStack stack : transfer.items) {
            if (stack != null && !stack.isEmpty()) {
                spawnItemDrop(level, pos, stack.copy());
            }
        }
        dropOrPushFluid(level, pos, transfer.fluid);
    }

    private void dropOrPushFluid(Level level, BlockPos pos, MoltaFluidStack fluid) {
        if (fluid == null || fluid.isEmpty()) {
            return;
        }
        MoltaFluidStack remaining = fluid.copy();
        if (level instanceof ServerLevel serverLevel) {
            List<BlockPos> cells = occupiedCells();
            Set<BlockPos> ownCells = new HashSet<>(cells);
            for (BlockPos cell : cells) {
                for (Direction dir : Direction.values()) {
                    if (remaining.isEmpty()) {
                        return;
                    }
                    BlockPos neighbor = cell.relative(dir);
                    if (ownCells.contains(neighbor) || !serverLevel.isLoaded(neighbor)) {
                        continue;
                    }
                    MoltaFluidHandler dest = MoltaTransfer.get().findBlockFluid(serverLevel, neighbor, dir.getOpposite());
                    if (dest == null || dest == externalFluidHandler) {
                        continue;
                    }
                    int filled = dest.fill(remaining.copy(), MoltaFluidHandler.FluidAction.EXECUTE);
                    if (filled > 0) {
                        remaining.shrink(filled);
                    }
                }
            }
        }
        dropFluidAsBuckets(level, pos, remaining);
    }

    private static void spawnItemDrop(Level level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    /**
     * Drops whole 1,000 mB portions as filled buckets when a bucket form exists.
     * Sub-1,000 mB remainders (and bucketless fluids) that could not be pushed
     * into adjacent fluid handlers are discarded on break; sneak-hammer pickup
     * preserves the full tank.
     */
    private static void dropFluidAsBuckets(Level level, BlockPos pos, MoltaFluidStack fluid) {
        if (fluid == null || fluid.isEmpty()) {
            return;
        }
        int remaining = fluid.getAmount();
        while (remaining >= 1000) {
            MoltaFluidStack portion = fluid.copyWithAmount(1000);
            ItemStack bucket = MoltaTransfer.get().getFilledBucket(portion);
            if (bucket.isEmpty()) {
                return;
            }
            spawnItemDrop(level, pos, bucket);
            remaining -= 1000;
        }
    }

    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new SteamDronePortMenu(windowId, playerInventory, SteamDronePortBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.put("SteamTank", steamTank.writeToNBT(new CompoundTag()));
        tag.put("CargoTank", cargoFluidTank.writeToNBT(new CompoundTag()));
        if (targetPos != null) {
            tag.putLong("TargetPos", targetPos.asLong());
        }
        tag.putString("FlightState", flightState.name());
        tag.putInt("StateTicks", stateTicks);
        tag.putLong("FlightArrivalTick", flightArrivalTick);
        tag.putBoolean("ShortRangeFlight", shortRangeFlight);
        tag.putInt("ShortRangeLegTicks", shortRangeLegTicks);
        tag.putBoolean("ShortRangeReceiving", shortRangeReceiving);
        tag.putLong("ShortRangeHiddenUntilTick", shortRangeHiddenUntilTick);
        tag.putLong("FlightStartTick", flightStartGameTime);
        tag.putDouble("TargetPadX", targetPadX);
        tag.putDouble("TargetPadY", targetPadY);
        tag.putDouble("TargetPadZ", targetPadZ);
        tag.put("IncomingTransfers", saveIncomingTransfers());
        tag.putBoolean("Active", isActive());
        tag.putBoolean("Deployed", true);
    }

    private ListTag saveIncomingTransfers() {
        ListTag transfersTag = new ListTag();
        for (IncomingTransfer transfer : incomingTransfers) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("ArrivesAt", transfer.arrivesAt);
            entry.putLong("SenderPos", transfer.senderPos.asLong());
            entry.putBoolean("ShortRange", transfer.shortRange);
            ListTag itemsTag = new ListTag();
            for (ItemStack stack : transfer.items) {
                if (stack != null && !stack.isEmpty()) {
                    itemsTag.add(stack.save(new CompoundTag()));
                }
            }
            entry.put("Items", itemsTag);
            entry.put("Fluid", transfer.fluid.saveOptional());
            transfersTag.add(entry);
        }
        return transfersTag;
    }

    private void loadIncomingTransfers(CompoundTag tag) {
        incomingTransfers.clear();
        ListTag transfersTag = tag.getList("IncomingTransfers", Tag.TAG_COMPOUND);
        for (int i = 0; i < transfersTag.size(); i++) {
            CompoundTag entry = transfersTag.getCompound(i);
            if (!entry.contains("SenderPos") || !entry.contains("ArrivesAt")) {
                continue;
            }
            List<ItemStack> items = new ArrayList<>();
            ListTag itemsTag = entry.getList("Items", Tag.TAG_COMPOUND);
            for (int j = 0; j < itemsTag.size(); j++) {
                ItemStack stack = ItemStack.of(itemsTag.getCompound(j));
                if (!stack.isEmpty()) {
                    items.add(stack);
                }
            }
            MoltaFluidStack fluid = entry.contains("Fluid")
                    ? MoltaFluidStack.parseOptional(entry.getCompound("Fluid"))
                    : MoltaFluidStack.EMPTY;
            IncomingTransfer transfer = new IncomingTransfer(items, fluid, entry.getLong("ArrivesAt"),
                    BlockPos.of(entry.getLong("SenderPos")), entry.getBoolean("ShortRange"));
            if (!transfer.isEmpty()) {
                incomingTransfers.add(transfer);
            }
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            deserializeInventoryCompat(tag.getCompound("Inventory"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(tag.getCompound("SteamTank"));
        }
        if (tag.contains("CargoTank")) {
            cargoFluidTank.readFromNBT(tag.getCompound("CargoTank"));
        }
        targetPos = tag.contains("TargetPos") ? BlockPos.of(tag.getLong("TargetPos")) : null;
        flightState = DroneFlightState.PARKED;
        if (tag.contains("FlightState")) {
            try {
                flightState = DroneFlightState.valueOf(tag.getString("FlightState"));
            } catch (IllegalArgumentException ignored) {
                flightState = DroneFlightState.PARKED;
            }
        }
        stateTicks = tag.getInt("StateTicks");
        flightArrivalTick = tag.getLong("FlightArrivalTick");
        shortRangeFlight = tag.getBoolean("ShortRangeFlight");
        shortRangeLegTicks = tag.getInt("ShortRangeLegTicks");
        shortRangeReceiving = tag.getBoolean("ShortRangeReceiving");
        shortRangeHiddenUntilTick = tag.getLong("ShortRangeHiddenUntilTick");
        flightStartGameTime = tag.getLong("FlightStartTick");
        targetPadX = tag.getDouble("TargetPadX");
        targetPadY = tag.getDouble("TargetPadY");
        targetPadZ = tag.getDouble("TargetPadZ");
        loadIncomingTransfers(tag);
        animation.loadDeployTag(tag);
    }

    /** Loads old 9-slot saves into the full 18-slot inventory without shrinking the handler. */
    private void deserializeInventoryCompat(CompoundTag inventoryTag) {
        CompoundTag compat = inventoryTag.copy();
        compat.putInt("Size", INVENTORY_SLOTS);
        inventory.deserializeNBT(compat);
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

    public MachineAnimation<SteamDronePortBlockEntity> animation() {
        return animation;
    }

    private static boolean canFillCargoMode(SteamDronePortBlockEntity port) {
        return port.isSenderMode();
    }

    private static boolean canDrainCargoMode(SteamDronePortBlockEntity port) {
        return !port.isSenderMode();
    }

    /** Pipe-facing view: tank 0 steam fill-only, tank 1 cargo mode-restricted. */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> cargoFluidTank.getFluidInTank(0);
                default -> MoltaFluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : CARGO_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return switch (tank) {
                case 0 -> ModFluids.isAnySteam(stack);
                case 1 -> isCargoFluid(stack);
                default -> false;
            };
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty()) {
                return 0;
            }
            if (ModFluids.isAnySteam(resource)) {
                return steamTank.fill(resource, action);
            }
            if (!isCargoFluid(resource) || !canFillCargoMode(SteamDronePortBlockEntity.this)) {
                return 0;
            }
            return cargoFluidTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty() || !isCargoFluid(resource)
                    || !canDrainCargoMode(SteamDronePortBlockEntity.this)) {
                return MoltaFluidStack.EMPTY;
            }
            return cargoFluidTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            if (!canDrainCargoMode(SteamDronePortBlockEntity.this)) {
                return MoltaFluidStack.EMPTY;
            }
            return cargoFluidTank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, cargoFluidTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, cargoFluidTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, cargoFluidTank);
        }
    }

    /** Player bucket view: steam fill-only, cargo fill and drain in either mode. */
    private final class BucketFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> cargoFluidTank.getFluidInTank(0);
                default -> MoltaFluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : CARGO_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return switch (tank) {
                case 0 -> ModFluids.isAnySteam(stack);
                case 1 -> isCargoFluid(stack);
                default -> false;
            };
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty()) {
                return 0;
            }
            if (ModFluids.isAnySteam(resource)) {
                return steamTank.fill(resource, action);
            }
            if (!isCargoFluid(resource)) {
                return 0;
            }
            return cargoFluidTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty() || !isCargoFluid(resource)) {
                return MoltaFluidStack.EMPTY;
            }
            return cargoFluidTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return cargoFluidTank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, cargoFluidTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, cargoFluidTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, cargoFluidTank);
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
            for (Vec3i offset : SteamDronePortBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        BlockPos target = this.getTargetPos();
        if (target != null && pos.distSqr(target) <= SteamDronePortBlockEntity.SHORT_RANGE_MAX_DISTANCE
                * SteamDronePortBlockEntity.SHORT_RANGE_MAX_DISTANCE) {
            // Cover the whole short-range route so neither port's frame culls the drone in flight.
            double routeMinX = Math.min(minX, target.getX() - 1.0);
            double routeMinY = Math.min(minY, target.getY());
            double routeMinZ = Math.min(minZ, target.getZ() - 1.0);
            double routeMaxX = Math.max(maxX + 1.0, target.getX() + 2.0);
            double routeMaxY = Math.max(maxY + 1.0, target.getY() + 1.0);
            double routeMaxZ = Math.max(maxZ + 1.0, target.getZ() + 2.0);
            // Low cruise alone peaks 6.4 blocks up (lift + arch), so inflate past that.
            return new AABB(routeMinX, routeMinY, routeMinZ, routeMaxX, routeMaxY, routeMaxZ).inflate(8.0);
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(32.0);
    }
}
