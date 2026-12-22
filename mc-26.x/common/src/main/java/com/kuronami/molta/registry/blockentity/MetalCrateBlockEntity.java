package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.menu.MetalCrateMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Inventory block entity shared by both crate tiers. The tier is read from
 * the block state, so cast iron exposes 54 slots and bronze 108 (two pages of
 * 54). Stored contents are saved into the dropped crate item via
 * {@link #saveInto} and restored through {@link #loadAdditional}, keeping the
 * tier's slot count even when the saved tag carries a different size.
 */
public class MetalCrateBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOTS_PER_PAGE = 54;

    private final MetalCrateBlock.Tier tier;
    private final MoltaItemInventory inventory;
    private ItemStack displayItem = ItemStack.EMPTY;
    private boolean dropHandledByPlayerDestroy;

    public MetalCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.METAL_CRATE.get(), pos, state);
        this.tier = state.getBlock() instanceof MetalCrateBlock crate
                ? crate.tier() : MetalCrateBlock.Tier.CAST_IRON;
        this.inventory = new MoltaItemInventory(tier.totalSlots()) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
                    return false;
                }
                if (!stack.getItem().canFitInsideContainerItems()) {
                    return false;
                }
                ItemContainerContents container = stack.get(DataComponents.CONTAINER);
                if (container != null && container.nonEmptyItemCopyStream().findAny().isPresent()) {
                    return false;
                }
                return true;
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                refreshDisplayItem(true);
                if (level != null && !level.isClientSide() && !isRemoved()) {
                    level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
                }
            }
        };
    }

    public MetalCrateBlock.Tier tier() {
        return tier;
    }

    public int pageCount() {
        return tier.pageCount();
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public MoltaItemHandler externalItemHandler() {
        return inventory;
    }

    /**
     * Representative item rendered on the crate's front display face: the item
     * with the largest total count across all slots (ties broken by first-seen
     * slot order), or {@link ItemStack#EMPTY} when the crate is empty.
     */
    public ItemStack getDisplayItem() {
        return displayItem;
    }

    public static ItemStack computeMostAbundantDisplay(MoltaItemInventory handler) {
        Map<Item, Long> totals = new LinkedHashMap<>();
        Map<Item, ItemStack> samples = new LinkedHashMap<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Item item = stack.getItem();
            totals.merge(item, (long) stack.getCount(), Long::sum);
            samples.putIfAbsent(item, stack);
        }
        Item bestItem = null;
        long bestCount = 0L;
        for (Map.Entry<Item, Long> entry : totals.entrySet()) {
            if (entry.getValue() > bestCount) {
                bestItem = entry.getKey();
                bestCount = entry.getValue();
            }
        }
        if (bestItem == null) {
            return ItemStack.EMPTY;
        }
        ItemStack sample = samples.get(bestItem);
        return sample == null || sample.isEmpty() ? ItemStack.EMPTY : sample.copyWithCount(1);
    }

    private void refreshDisplayItem(boolean syncToClient) {
        ItemStack previous = this.displayItem;
        ItemStack next = computeMostAbundantDisplay(this.inventory);
        this.displayItem = next;
        if (syncToClient && level != null && !level.isClientSide() && !isRemoved()
                && !sameDisplayStack(previous, next)) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private static boolean sameDisplayStack(ItemStack a, ItemStack b) {
        if (a.isEmpty() && b.isEmpty()) {
            return true;
        }
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        return ItemStack.isSameItemSameComponents(a, b);
    }

    public int getUsedSlots() {
        int used = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) {
                used++;
            }
        }
        return used;
    }

    public boolean isEmpty() {
        return getUsedSlots() == 0;
    }

    public int comparatorOutput() {
        int used = getUsedSlots();
        if (used <= 0) {
            return 0;
        }
        int total = tier.totalSlots();
        return Math.max(1, Math.min(15, (int) Math.round(15.0 * used / total)));
    }

    public void openMenu(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, this, worldPosition);
        }
    }

    public void saveInto(ItemStack stack, HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        BlockItem.setBlockEntityData(stack, getType(), output);
        if (!isEmpty()) {
            stack.set(DataComponents.MAX_STACK_SIZE, 1);
        }
    }

    /** Marks that the block's own destroy path already handled the item drop for this removal. */
    public void markDropHandledByPlayerDestroy() {
        this.dropHandledByPlayerDestroy = true;
    }

    public boolean isDropHandledByPlayerDestroy() {
        return dropHandledByPlayerDestroy;
    }

    /** Empties the stored stacks and scatters them at {@code pos}. */
    public void dropContents(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                inventory.setStackInSlot(i, ItemStack.EMPTY);
                Block.popResource(level, pos, stack);
            }
        }
    }

    public void clearContents() {
        for (int i = 0; i < inventory.getSlots(); i++) {
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
        return new MetalCrateMenu(windowId, playerInventory, this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null || HammerPickupHelper.isSuppressingDrop(pos) || dropHandledByPlayerDestroy) {
            return;
        }
        ItemStack drop = new ItemStack(state.getBlock());
        if (!isEmpty()) {
            saveInto(drop, level.registryAccess());
            if (HammerPickupHelper.serializedBlockEntityDataBytes(drop)
                    > HammerPickupHelper.MAX_SERIALIZED_NBT_BYTES) {
                drop = new ItemStack(state.getBlock());
                dropContents(level, pos);
            }
        }
        Block.popResource(level, pos, drop);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.save(output.child("Inventory"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (input.child("Inventory").isPresent()) {
            ValueInput inventoryInput = input.childOrEmpty("Inventory");
            TagValueOutput inventoryOutput = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
            ValueOutput.TypedOutputList<ItemStackWithSlot> itemsOut =
                    inventoryOutput.list("Items", ItemStackWithSlot.CODEC);
            inventoryInput.listOrEmpty("Items", ItemStackWithSlot.CODEC).forEach(itemsOut::add);
            inventoryOutput.putInt("Size", tier.totalSlots());
            ValueInput sized = TagValueInput.create(ProblemReporter.DISCARDING, input.lookup(),
                    inventoryOutput.buildResult());
            inventory.load(sized);
            refreshDisplayItem(false);
        } else if (input.child("DisplayItem").isPresent()) {
            this.displayItem = input.read("DisplayItem", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        } else {
            this.displayItem = ItemStack.EMPTY;
        }
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        TagValueOutput output = MoltaUpdateTags.createOutput(ProblemReporter.DISCARDING, provider);
        if (!displayItem.isEmpty()) {
            output.store("DisplayItem", ItemStack.CODEC, displayItem);
        }
        return output.buildResult();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // NeoForge IBlockEntityExtension hook (no @Override for pure-vanilla common compile).
    public void handleUpdateTag(ValueInput input) {
        loadAdditional(input);
    }
}
