package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.entity.SteamDroneEntity;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.menu.SteamDronePortMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Steam drone port: holds 8,000 mB steam, 8,000 mB cargo fluid and 9 cargo
 * slots. A linked port (targetPos != null) is a sender that dispatches a
 * steam drone carrying its cargo; an unlinked port is a receiver that
 * accepts delivered cargo and pushes items every 10 ticks and fluid every
 * tick into adjacent NORMAL-connected pipes.
 */
public class SteamDronePortBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int STEAM_CAPACITY_MB = 8000;
    public static final int CARGO_CAPACITY_MB = 8000;
    public static final int INVENTORY_SLOTS = 9;
    public static final int EXPORT_INTERVAL = 10;

    private final FluidTank steamTank = new FluidTank(STEAM_CAPACITY_MB, ModFluids::isAnySteam) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank cargoFluidTank = new FluidTank(CARGO_CAPACITY_MB, SteamDronePortBlockEntity::isCargoFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final ItemStackHandler inventory = new ItemStackHandler(INVENTORY_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
                return false;
            }
            return stack.canFitInsideContainerItems() && super.isItemValid(slot, stack);
        }
    };
    private final IFluidHandler externalFluidHandler = new CombinedFluidHandler();
    private final IFluidHandler bucketFluidHandler = new BucketFluidHandler();

    private final MachineAnimation<SteamDronePortBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    @Nullable
    private BlockPos targetPos;
    @Nullable
    private UUID activeDroneUuid;
    private int activeDroneAgeTicks;
    private boolean active;
    private boolean lastSyncedActive;
    private int tickCount;

    public SteamDronePortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_DRONE_PORT.get(), pos, state);
    }

    /** Cargo tank accepts every fluid except steam and superheated steam. */
    public static boolean isCargoFluid(FluidStack stack) {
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

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public FluidTank getCargoFluidTank() {
        return cargoFluidTank;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getCargoFluidAmount() {
        return cargoFluidTank.getFluidAmount();
    }

    public IItemHandler externalItemHandler() {
        return inventory;
    }

    public IFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    /** Direct player bucket handler: steam fill-only, cargo fill and drain regardless of mode. */
    public IFluidHandler bucketFluidHandler() {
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

    @Nullable
    public UUID getActiveDroneUuid() {
        return activeDroneUuid;
    }

    public boolean hasActiveDrone() {
        return activeDroneUuid != null;
    }

    /** Clears the active drone marker when the given drone finishes its flight. */
    public void clearActiveDrone(UUID droneUuid) {
        if (droneUuid != null && droneUuid.equals(activeDroneUuid)) {
            activeDroneUuid = null;
            activeDroneAgeTicks = 0;
            setChanged();
        }
    }

    public boolean isActive() {
        return active;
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
        List<ItemStack> leftover = new ArrayList<>();
        if (incoming == null) {
            return leftover;
        }
        boolean changed = false;
        for (ItemStack stack : incoming) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(inventory, stack.copy(), false);
            if (remainder.getCount() != stack.getCount()) {
                changed = true;
            }
            if (!remainder.isEmpty()) {
                leftover.add(remainder);
            }
        }
        if (changed) {
            setChanged();
            syncToClient();
        }
        return leftover;
    }

    /**
     * Fills the cargo tank with delivered fluid.
     *
     * @return the fluid that did not fit (empty when all was accepted)
     */
    public FluidStack receiveFluid(FluidStack incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return FluidStack.EMPTY;
        }
        int filled = cargoFluidTank.fill(incoming, IFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) {
            return incoming.copy();
        }
        setChanged();
        syncToClient();
        if (filled >= incoming.getAmount()) {
            return FluidStack.EMPTY;
        }
        FluidStack rest = incoming.copy();
        rest.setAmount(incoming.getAmount() - filled);
        return rest;
    }

    /** True when the port has room for the given incoming cargo. */
    public boolean canAcceptCargo(boolean hasItems, FluidStack fluid) {
        if (hasItems && !hasItemSpace()) {
            return false;
        }
        if (fluid != null && !fluid.isEmpty()) {
            if (!isCargoFluid(fluid)) {
                return false;
            }
            if (cargoFluidTank.fill(fluid, IFluidHandler.FluidAction.SIMULATE) <= 0) {
                return false;
            }
        }
        return true;
    }

    private boolean hasItemSpace() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                return true;
            }
            if (stack.getCount() < Math.min(stack.getMaxStackSize(), inventory.getSlotLimit(slot))) {
                return true;
            }
        }
        return false;
    }

    /** Sender launch: consumes steam and cargo and spawns a flight to {@link #targetPos}. */
    public boolean tryLaunchDrone(ServerLevel serverLevel) {
        if (targetPos == null || activeDroneUuid != null) {
            return false;
        }
        List<ItemStack> cargoItems = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                cargoItems.add(stack.copy());
            }
        }
        FluidStack cargoFluid = cargoFluidTank.getFluid().copy();
        if (cargoFluid.getAmount() > SteamDroneEntity.MAX_CARGO_FLUID_MB) {
            cargoFluid.setAmount(SteamDroneEntity.MAX_CARGO_FLUID_MB);
        }
        if (cargoItems.isEmpty() && cargoFluid.isEmpty()) {
            return false;
        }
        if (serverLevel.isLoaded(targetPos)
                && serverLevel.getBlockEntity(targetPos) instanceof SteamDronePortBlockEntity targetPort
                && !targetPort.canAcceptCargo(!cargoItems.isEmpty(), cargoFluid)) {
            // The receiver is full: do not burn steam on a flight that cannot deliver.
            return false;
        }
        double distance = Math.sqrt(worldPosition.distSqr(targetPos));
        int cost = flightSteamCost(distance);
        if (steamTank.getFluidAmount() < cost) {
            return false;
        }
        SteamDroneEntity drone = SteamDroneEntity.spawnForFlight(serverLevel, worldPosition, targetPos,
                cargoItems, cargoFluid);
        if (drone == null) {
            return false;
        }
        steamTank.drain(cost, IFluidHandler.FluidAction.EXECUTE);
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
        if (!cargoFluid.isEmpty()) {
            cargoFluidTank.drain(cargoFluid.getAmount(), IFluidHandler.FluidAction.EXECUTE);
        }
        activeDroneUuid = drone.getUUID();
        activeDroneAgeTicks = 0;
        active = true;
        setChanged();
        serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        return true;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        if (activeDroneUuid != null) {
            activeDroneAgeTicks++;
            // Liveness sweep: a drone lost to an unloaded chunk or a crash must
            // not lock the port forever. Only clear once the drone's own maximum
            // flight time has passed and the entity is really gone.
            if (activeDroneAgeTicks % 60 == 0
                    && activeDroneAgeTicks > SteamDroneEntity.MAX_FLIGHT_TICKS + 200
                    && serverLevel.getEntity(activeDroneUuid) == null) {
                activeDroneUuid = null;
                activeDroneAgeTicks = 0;
                setChanged();
            }
        } else {
            activeDroneAgeTicks = 0;
        }
        if (isSenderMode()) {
            if (tickCount % EXPORT_INTERVAL == 0 && activeDroneUuid == null) {
                tryLaunchDrone(serverLevel);
            }
        } else {
            if (tickCount % EXPORT_INTERVAL == 0) {
                pushItemsToAdjacentPipes(serverLevel);
            }
            pushFluidToAdjacentPipes(serverLevel);
        }
        boolean nowActive = activeDroneUuid != null;
        if (active != nowActive) {
            active = nowActive;
            setChanged();
        }
        if (active != lastSyncedActive) {
            lastSyncedActive = active;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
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
        FluidStack fluid = cargoFluidTank.getFluidInTank(0);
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
                FluidStack poolFluid = pipe.getPoolFluid();
                if (!poolFluid.isEmpty() && !poolFluid.isFluidEqual(fluid)) {
                    continue;
                }
                FluidStack offer = fluid.copyWithAmount(remaining);
                if (!pipe.canCarry(offer)) {
                    continue;
                }
                IFluidHandler dest = pipe.handler(pipeSide);
                int accepted = dest.fill(offer, IFluidHandler.FluidAction.SIMULATE);
                if (accepted <= 0) {
                    continue;
                }
                offer.setAmount(accepted);
                int moved = dest.fill(offer, IFluidHandler.FluidAction.EXECUTE);
                if (moved > 0) {
                    cargoFluidTank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
                    remaining -= moved;
                    setChanged();
                }
            }
            if (remaining <= 0) {
                break;
            }
        }
    }

    /** Drops the cargo inventory at {@code pos}; called when the block is broken. */
    public void dropMachineContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
            }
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
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CargoTank", cargoFluidTank.writeToNBT(provider, new CompoundTag()));
        if (targetPos != null) {
            tag.putLong("TargetPos", targetPos.asLong());
        }
        if (activeDroneUuid != null) {
            tag.putUUID("ActiveDrone", activeDroneUuid);
        }
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        if (tag.contains("CargoTank")) {
            cargoFluidTank.readFromNBT(provider, tag.getCompound("CargoTank"));
        }
        targetPos = tag.contains("TargetPos") ? BlockPos.of(tag.getLong("TargetPos")) : null;
        activeDroneUuid = tag.hasUUID("ActiveDrone") ? tag.getUUID("ActiveDrone") : null;
        active = tag.getBoolean("Active");
        lastSyncedActive = active;
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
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
    private final class CombinedFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> cargoFluidTank.getFluidInTank(0);
                default -> FluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : CARGO_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return switch (tank) {
                case 0 -> ModFluids.isAnySteam(stack);
                case 1 -> isCargoFluid(stack);
                default -> false;
            };
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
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
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty() || !isCargoFluid(resource)
                    || !canDrainCargoMode(SteamDronePortBlockEntity.this)) {
                return FluidStack.EMPTY;
            }
            return cargoFluidTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!canDrainCargoMode(SteamDronePortBlockEntity.this)) {
                return FluidStack.EMPTY;
            }
            return cargoFluidTank.drain(maxDrain, action);
        }
    }

    /** Player bucket view: steam fill-only, cargo fill and drain in either mode. */
    private final class BucketFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> cargoFluidTank.getFluidInTank(0);
                default -> FluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : CARGO_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return switch (tank) {
                case 0 -> ModFluids.isAnySteam(stack);
                case 1 -> isCargoFluid(stack);
                default -> false;
            };
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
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
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty() || !isCargoFluid(resource)) {
                return FluidStack.EMPTY;
            }
            return cargoFluidTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return cargoFluidTank.drain(maxDrain, action);
        }
    }
}
