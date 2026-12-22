package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachineVisualState;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.menu.SteamDockMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Steam scavenger dock: stores steam (4,000 mB) and a 15-slot recovery
 * buffer, deploys a single {@code scavenger_bot} that gathers dropped items
 * within radius 14 and deposits them back into the dock, and pushes the
 * buffer into adjacent NORMAL-connected item pipes.
 */
public class SteamScavengerDockBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int CAPACITY_MB = 4000;
    public static final int BUFFER_SLOTS = 15;
    public static final int MANAGE_INTERVAL = 20;
    public static final int PUSH_INTERVAL = 10;
    private static final double BOT_SEARCH_RADIUS = 32.0;

    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            Identifier.fromNamespaceAndPath("c", "steam"));

    private final MoltaFluidTank tank = new MoltaFluidTank(CAPACITY_MB, SteamScavengerDockBlockEntity::isSteamFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaItemInventory inventory = new MoltaItemInventory(BUFFER_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
                return false;
            }
            return stack.getItem().canFitInsideContainerItems() && super.isItemValid(slot, stack);
        }
    };
    private final MoltaFluidHandler externalFluidHandler = new FillOnlyFluidHandler();
    private final MoltaItemHandler externalItemHandler = new ExtractOnlyItemHandler();

    private final MachineAnimation<SteamScavengerDockBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0) {
                @Override
                public String animationNameForCurrentPhase() {
                    if (currentPhase() == MachineVisualState.Phase.WORK) {
                        return "animation." + machineId() + ".working";
                    }
                    return super.animationNameForCurrentPhase();
                }
            };

    private boolean active;
    private int tickCount;
    @Nullable
    private UUID botUuid;

    public SteamScavengerDockBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_SCAVENGER_DOCK.get(), pos, state);
    }

    public static boolean isSteamFluid(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid == ModFluids.SUPERHEATED_STEAM.get() || stack.is(STEAM_TAG);
    }

    public MoltaFluidTank getSteamTank() {
        return tank;
    }

    public int getSteamAmount() {
        return tank.getFluidAmount();
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, tank.getFluidAmount() / (float) CAPACITY_MB));
    }

    /** True when the buffer has at least one slot with room for more items. */
    public boolean hasInventoryRoom() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() < Math.min(inventory.getSlotLimit(slot), stack.getMaxStackSize())) {
                return true;
            }
        }
        return false;
    }

    /** True when the buffer contains at least one non-empty stack. */
    public boolean hasBufferedItems() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** True when at least part of {@code stack} fits in the buffer. */
    public boolean canAcceptItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ItemStack remainder = MoltaTransfer.insertItemStacked(inventory, stack.copy(), true);
        return remainder.getCount() < stack.getCount();
    }

    /** Drains {@code amount} mB of steam when the tank holds enough. */
    public boolean consumeSteam(int amount) {
        if (amount <= 0 || tank.getFluidAmount() < amount) {
            return false;
        }
        tank.drain(amount, MoltaFluidHandler.FluidAction.EXECUTE);
        setChanged();
        return true;
    }

    /** Moves as much of {@code cargo} as fits into the buffer; leftovers stay in {@code cargo}. */
    public void depositCargoFrom(MoltaItemInventory cargo) {
        boolean changed = false;
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = MoltaTransfer.insertItemStacked(inventory, stack.copy(), false);
            if (remainder.getCount() != stack.getCount()) {
                changed = true;
            }
            cargo.setStackInSlot(slot, remainder.isEmpty() ? ItemStack.EMPTY : remainder);
        }
        if (changed) {
            setChanged();
        }
    }

    /** Drops buffered items at {@code pos}; called when the block is broken. */
    @Override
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

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (MachineFootprint.isCascadeSuppressed()) {
            return;
        }
        if (level instanceof ServerLevel serverLevel) {
            recallBot(serverLevel);
        }
        if (!HammerPickupHelper.isSuppressingDrop(pos)) {
            dropMachineContents(level, pos);
        }
    }

    /** UUID of the bot currently owned by this dock, if any. */
    @Nullable
    public UUID getBotUuid() {
        return botUuid;
    }

    /** Horizontal facing of the dock, defaulting to north if the property is absent. */
    public Direction getFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(HorizontalDirectionalBlock.FACING)
                ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    /** Bay centre on top of the 3px pedestal in front of the back post. */
    public Vec3 getParkingPos() {
        Direction facing = getFacing();
        return new Vec3(
                worldPosition.getX() + 0.5D + facing.getStepX() * 0.1875D,
                worldPosition.getY() + 0.1875D,
                worldPosition.getZ() + 0.5D + facing.getStepZ() * 0.1875D);
    }

    /** Yaw a docked bot faces, matching the dock facing. */
    public float getParkingYaw() {
        return getFacing().toYRot();
    }

    /** Step-out point a launching bot takes in front of the dock. */
    public Vec3 getLaunchPos() {
        Direction facing = getFacing();
        return new Vec3(
                worldPosition.getX() + 0.5D + facing.getStepX() * 0.85D,
                worldPosition.getY() + 0.1875D,
                worldPosition.getZ() + 0.5D + facing.getStepZ() * 0.85D);
    }

    /** Re-seats the linked bot on the bay after the dock was rotated. */
    public void resyncDockedBot(ServerLevel serverLevel) {
        ScavengerBotEntity bot = findBot(serverLevel);
        if (bot != null && bot.isDocked()) {
            bot.snapToDock(this);
        }
    }

    /** Returns the linked bot's cargo to the dock buffer and discards the bot. */
    public void recallBot(ServerLevel serverLevel) {
        ScavengerBotEntity bot = findBot(serverLevel);
        if (bot != null) {
            depositCargoFrom(bot.getCargo());
            bot.dropCargo();
            bot.discard();
        }
        if (botUuid != null) {
            botUuid = null;
            setChanged();
        }
    }

    @Override
    public void openMenu(Player player) {
        if (level == null || level.isClientSide()) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new SteamDockMenu(windowId, playerInventory, SteamScavengerDockBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        if (tickCount == 1 || tickCount % MANAGE_INTERVAL == 0) {
            ensureBot(serverLevel);
        }
        if (tickCount % PUSH_INTERVAL == 0) {
            pushOutputs(serverLevel);
        }
        setActive(serverLevel, hasBufferedItems() || isLinkedBotWorking(serverLevel));
    }

    private boolean isLinkedBotWorking(ServerLevel serverLevel) {
        if (botUuid == null) {
            return false;
        }
        Entity entity = serverLevel.getEntity(botUuid);
        return entity instanceof ScavengerBotEntity bot && bot.isAlive() && !bot.isRemoved() && bot.isWorking();
    }

    private void setActive(ServerLevel serverLevel, boolean value) {
        if (active == value) {
            return;
        }
        active = value;
        setChanged();
        serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Nullable
    private ScavengerBotEntity ensureBot(ServerLevel serverLevel) {
        ScavengerBotEntity bot = findBot(serverLevel);
        if (bot != null) {
            if (botUuid == null || !bot.getUUID().equals(botUuid)) {
                botUuid = bot.getUUID();
                setChanged();
            }
            return bot;
        }
        ScavengerBotEntity spawned = ModEntities.SCAVENGER_BOT.get()
                .create(serverLevel, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (spawned == null) {
            return null;
        }
        spawned.setDockPos(worldPosition);
        spawned.snapToDock(this);
        serverLevel.addFreshEntity(spawned);
        botUuid = spawned.getUUID();
        setChanged();
        return spawned;
    }

    @Nullable
    private ScavengerBotEntity findBot(ServerLevel serverLevel) {
        if (botUuid != null) {
            Entity entity = serverLevel.getEntity(botUuid);
            if (entity instanceof ScavengerBotEntity bot && bot.isAlive() && !bot.isRemoved()
                    && worldPosition.equals(bot.getDockPos())) {
                return bot;
            }
        }
        AABB area = new AABB(worldPosition).inflate(BOT_SEARCH_RADIUS);
        List<ScavengerBotEntity> bots = serverLevel.getEntitiesOfClass(ScavengerBotEntity.class, area,
                bot -> bot.isAlive() && !bot.isRemoved() && worldPosition.equals(bot.getDockPos()));
        if (bots.isEmpty()) {
            return null;
        }
        Vec3 parking = getParkingPos();
        ScavengerBotEntity nearest = bots.get(0);
        double best = nearest.distanceToSqr(parking.x, parking.y, parking.z);
        for (int i = 1; i < bots.size(); i++) {
            ScavengerBotEntity candidate = bots.get(i);
            double dist = candidate.distanceToSqr(parking.x, parking.y, parking.z);
            if (dist < best) {
                best = dist;
                nearest = candidate;
            }
        }
        return nearest;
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
            if (remaining.getCount() != stack.getCount()) {
                inventory.setStackInSlot(slot, remaining);
            }
        }
        if (movedAny) {
            setChanged();
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        inventory.save(tag.child("Inventory"));
        tank.save(tag.child("SteamTank"));
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
        if (botUuid != null) {
            tag.store("BotUuid", net.minecraft.core.UUIDUtil.CODEC, botUuid);
        }
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("Inventory").ifPresent(inventory::load);
        tag.child("SteamTank").ifPresent(tank::load);
        active = tag.getBooleanOr("Active", false);
        botUuid = tag.read("BotUuid", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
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

    /** Fill-only external view: pipes push steam in, never pull it out. */
    private final class FillOnlyFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? SteamScavengerDockBlockEntity.this.tank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && isSteamFluid(stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isSteamFluid(resource)) {
                return 0;
            }
            return SteamScavengerDockBlockEntity.this.tank.fill(resource, action);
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
            return tank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            tank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            tank.onFinalCommit();
        }
    }

    /** Extract-only external view: pipes and hoppers pull output, never insert. */
    private final class ExtractOnlyItemHandler implements MoltaItemHandler {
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

        @Override
        public Object captureSnapshot() {
            return MoltaItemSnapshots.capture(inventory);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaItemSnapshots.restore(snapshot, inventory);
        }

        @Override
        public void onFinalCommit() {
            MoltaItemSnapshots.commit(inventory);
        }
    }
}
