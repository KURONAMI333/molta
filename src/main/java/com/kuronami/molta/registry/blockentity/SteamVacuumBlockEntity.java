package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.PipeConnection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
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

/**
 * Steam suction hopper: pulls item entities within 3.5 blocks (7.0 blocks
 * while spending 2 mB/t of steam) toward itself, absorbs them into a 9-slot
 * buffer and pushes them to adjacent item pipes or the inventory below.
 * External item access is extract-only so hoppers and pipes can pull output.
 */
public class SteamVacuumBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int CAPACITY_MB = 2000;
    public static final int STEAM_PER_TICK = 2;
    public static final double IDLE_RADIUS = 3.5;
    public static final double ACTIVE_RADIUS = 7.0;
    public static final int BUFFER_SLOTS = 9;
    public static final int PULL_INTERVAL = 5;
    public static final int PUSH_INTERVAL = 10;
    public static final double ABSORB_DISTANCE = 1.75;
    private static final double ABSORB_DIST_SQ = ABSORB_DISTANCE * ABSORB_DISTANCE;

    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "steam"));

    private final FluidTank tank = new FluidTank(CAPACITY_MB, SteamVacuumBlockEntity::isSteamFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final ItemStackHandler inventory = new ItemStackHandler(BUFFER_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IFluidHandler externalFluidHandler = new FillOnlyFluidHandler();
    private final IItemHandler externalItemHandler = new ExtractOnlyItemHandler();

    private final MachineAnimation<SteamVacuumBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    private boolean active;
    private boolean lastSyncedActive;
    private int tickCount;

    public SteamVacuumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_VACUUM.get(), pos, state);
    }

    public static boolean isSteamFluid(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid.is(STEAM_TAG);
    }

    public FluidTank getSteamTank() {
        return tank;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public IFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    public IItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    public boolean isActive() {
        return active;
    }

    /** Drops buffered items at {@code pos}; called when the block is broken. */
    public void dropMachineContents(net.minecraft.world.level.Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                net.minecraft.world.entity.item.ItemEntity entity = new net.minecraft.world.entity.item.ItemEntity(
                        level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        active = canBoost(serverLevel);
        if (active) {
            tank.drain(STEAM_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
        }
        if (tickCount % PULL_INTERVAL == 0) {
            pullItems(serverLevel, active ? ACTIVE_RADIUS : IDLE_RADIUS);
        }
        if (tickCount % PUSH_INTERVAL == 0) {
            pushOutputs(serverLevel);
        }
        if (active != lastSyncedActive) {
            lastSyncedActive = active;
            setChanged();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private boolean canBoost(ServerLevel serverLevel) {
        if (tank.getFluidAmount() < STEAM_PER_TICK) {
            return false;
        }
        Vec3 center = Vec3.atCenterOf(worldPosition);
        double radiusSq = ACTIVE_RADIUS * ACTIVE_RADIUS;
        AABB area = new AABB(worldPosition).inflate(ACTIVE_RADIUS);
        for (ItemEntity item : serverLevel.getEntitiesOfClass(ItemEntity.class, area)) {
            if (!item.isAlive() || item.hasPickUpDelay() || item.getItem().isEmpty()) {
                continue;
            }
            if (item.position().distanceToSqr(center) > radiusSq) {
                continue;
            }
            if (hasOutputSpaceFor(item.getItem())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasOutputSpaceFor(ItemStack stack) {
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(inventory, stack.copy(), true);
        return remainder.getCount() < stack.getCount();
    }

    private void pullItems(ServerLevel serverLevel, double radius) {
        Vec3 center = Vec3.atCenterOf(worldPosition);
        AABB area = new AABB(worldPosition).inflate(radius);
        for (ItemEntity item : serverLevel.getEntitiesOfClass(ItemEntity.class, area)) {
            if (!item.isAlive() || item.hasPickUpDelay()) {
                continue;
            }
            double distSq = item.position().distanceToSqr(center);
            if (distSq > radius * radius) {
                continue;
            }
            if (distSq <= ABSORB_DIST_SQ) {
                absorb(item);
            } else {
                Vec3 delta = center.subtract(item.position());
                if (delta.lengthSqr() > 1.0E-6) {
                    Vec3 dir = delta.normalize();
                    double speed = active ? 0.55 : 0.30;
                    item.setDeltaMovement(dir.x * speed, Math.max(dir.y * speed, 0.06), dir.z * speed);
                    item.hurtMarked = true;
                    item.resetFallDistance();
                }
            }
        }
    }

    private void absorb(ItemEntity item) {
        ItemStack stack = item.getItem();
        if (stack.isEmpty()) {
            return;
        }
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(inventory, stack.copy(), false);
        if (remainder.getCount() == stack.getCount()) {
            return;
        }
        if (remainder.isEmpty()) {
            item.discard();
        } else {
            item.setItem(remainder);
        }
        setChanged();
    }

    private void pushOutputs(ServerLevel serverLevel) {
        boolean movedAny = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (Direction dir : Direction.values()) {
                if (remaining.isEmpty()) {
                    break;
                }
                BlockPos neighborPos = worldPosition.relative(dir);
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
            if (!remaining.isEmpty()) {
                BlockPos belowPos = worldPosition.relative(Direction.DOWN);
                if (serverLevel.isLoaded(belowPos)) {
                    IItemHandler below = serverLevel.getCapability(Capabilities.ItemHandler.BLOCK,
                            belowPos, Direction.UP);
                    if (below != null) {
                        ItemStack left = ItemHandlerHelper.insertItem(below, remaining.copy(), false);
                        int moved = remaining.getCount() - left.getCount();
                        if (moved > 0) {
                            remaining.shrink(moved);
                            movedAny = true;
                        }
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

    @Override
    public void onLoad() {
        super.onLoad();
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("SteamTank", tank.writeToNBT(provider, new CompoundTag()));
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
            tank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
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

    /** Fill-only external view: pipes push steam in, never pull it out. */
    private final class FillOnlyFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? SteamVacuumBlockEntity.this.tank.getFluidInTank(0) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && isSteamFluid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isSteamFluid(resource)) {
                return 0;
            }
            return SteamVacuumBlockEntity.this.tank.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    /** Extract-only external view: pipes and hoppers pull output, never insert. */
    private final class ExtractOnlyItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return inventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }
}
