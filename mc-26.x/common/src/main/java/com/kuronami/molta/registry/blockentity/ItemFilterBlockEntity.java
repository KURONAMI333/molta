package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.menu.ItemFilterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockItemCache;
public class ItemFilterBlockEntity extends BlockEntity {
    public static final int BUFFER_SLOT = 9;
    private static final int INTERVAL_TICKS = 10;

    private final MoltaItemInventory inventory = new MoltaItemInventory(10) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final Map<Direction, BlockItemCache> caches =
            new EnumMap<>(Direction.class);
    private boolean whitelist = true;
    private final MoltaItemHandler bufferHandler = new BufferHandler();

    public ItemFilterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ITEM_FILTER.get(), pos, state);
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public boolean isWhitelist() {
        return whitelist;
    }

    public void toggleMode() {
        whitelist = !whitelist;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean passes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        boolean hasTemplate = false;
        boolean matches = false;
        for (int i = 0; i < ItemFilterBlock.TEMPLATE_SLOTS; i++) {
            ItemStack t = inventory.getStackInSlot(i);
            if (!t.isEmpty()) {
                hasTemplate = true;
                if (t.getItem() == stack.getItem()) {
                    matches = true;
                }
            }
        }
        if (!hasTemplate) {
            return true;
        }
        return whitelist ? matches : !matches;
    }

    public MoltaItemHandler handler(@Nullable Direction side) {
        return bufferHandler;
    }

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
                return new ItemFilterMenu(windowId, playerInventory, ItemFilterBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!HammerPickupHelper.isSuppressingDrop(pos)) {
            dropContents(level, pos);
        }
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (serverLevel.getGameTime() % INTERVAL_TICKS != 0) {
            return;
        }
        Direction facing = getBlockState().getValue(ItemFilterBlock.FACING);
        Direction inputSide = facing.getOpposite();
        ItemStack bufferedForPipe = inventory.getStackInSlot(BUFFER_SLOT);
        if (!bufferedForPipe.isEmpty()
                && serverLevel.getBlockEntity(worldPosition.relative(facing)) instanceof ItemPipeBlockEntity pipe) {
            // Inline relay: push straight into the pipe network so a
            // downstream NORMAL inventory receives the item without the
            // downstream pipe needing an EXTRACT face.
            ItemStack simulated = pipe.pushIntoNetwork(bufferedForPipe.copy(), facing.getOpposite(), true);
            int insertable = bufferedForPipe.getCount() - simulated.getCount();
            if (insertable > 0) {
                ItemStack extracted = inventory.extractItem(BUFFER_SLOT, insertable, false);
                ItemStack left = pipe.pushIntoNetwork(extracted, facing.getOpposite(), false);
                if (!left.isEmpty()) {
                    inventory.setStackInSlot(BUFFER_SLOT, left);
                }
                setChanged();
            }
        }
        MoltaItemHandler output = neighborHandler(facing, serverLevel);
        if (output != null) {
            ItemStack buffered = inventory.getStackInSlot(BUFFER_SLOT);
            if (!buffered.isEmpty()) {
                ItemStack remainder = MoltaTransfer.insertItem(output, buffered, true);
                int insertable = buffered.getCount() - remainder.getCount();
                if (insertable > 0) {
                    ItemStack extracted = inventory.extractItem(BUFFER_SLOT, insertable, false);
                    ItemStack left = MoltaTransfer.insertItem(output, extracted, false);
                    if (!left.isEmpty()) {
                        inventory.setStackInSlot(BUFFER_SLOT, left);
                    }
                    setChanged();
                }
            }
        }
        if (!inventory.getStackInSlot(BUFFER_SLOT).isEmpty()
                && inventory.getStackInSlot(BUFFER_SLOT).getCount() >= inventory.getSlotLimit(BUFFER_SLOT)) {
            return;
        }
        MoltaItemHandler input = neighborHandler(inputSide, serverLevel);
        if (input == null || input == bufferHandler) {
            return;
        }
        for (int slot = 0; slot < input.getSlots(); slot++) {
            ItemStack simulated = input.extractItem(slot, 64, true);
            if (simulated.isEmpty() || !passes(simulated)) {
                continue;
            }
            ItemStack remainder = inventory.insertItem(BUFFER_SLOT, simulated, true);
            int insertable = simulated.getCount() - remainder.getCount();
            if (insertable <= 0) {
                continue;
            }
            ItemStack extracted = input.extractItem(slot, insertable, false);
            if (extracted.isEmpty()) {
                continue;
            }
            ItemStack left = inventory.insertItem(BUFFER_SLOT, extracted, false);
            if (!left.isEmpty()) {
                ItemEntity entity = new ItemEntity(serverLevel, worldPosition.getX() + 0.5,
                        worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, left);
                entity.setDefaultPickUpDelay();
                serverLevel.addFreshEntity(entity);
            }
            setChanged();
            break;
        }
    }

    private MoltaItemHandler neighborHandler(Direction dir, ServerLevel serverLevel) {
        BlockItemCache cache = caches.computeIfAbsent(dir,
                d -> MoltaTransfer.get().createItemCache( serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.save(output.child("Inventory"));
        output.putBoolean("Whitelist", whitelist);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::load);
        whitelist = input.getBooleanOr("Whitelist", true);
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final class BufferHandler implements MoltaItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot == 0 ? inventory.getStackInSlot(BUFFER_SLOT) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !passes(stack)) {
                return stack;
            }
            return inventory.insertItem(BUFFER_SLOT, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == 0 ? inventory.extractItem(BUFFER_SLOT, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? inventory.getSlotLimit(BUFFER_SLOT) : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && passes(stack);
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
