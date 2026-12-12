package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.VaultMultiblockLogic;
import com.kuronami.molta.logic.VaultMultiblockLogic.Pos3i;
import com.kuronami.molta.logic.VaultMultiblockLogic.Prism;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.CastIronVaultBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One block of the variable cuboid vault ({@code 1x1x1} to {@code 3x3x9},
 * 20 item slots per block, max 1620). Items live only on the controller
 * (the cuboid's minimum corner) in a slot list with a {@link BitSet}
 * free-slot index; parts delegate to it. Client sync carries only the
 * dimensions, offsets and used/total slot counts, never the inventory.
 */
public class CastIronVaultBlockEntity extends BlockEntity {
    private Vec3i controllerOffset = Vec3i.ZERO;
    private int width = 1;
    private int height = 1;
    private final List<ItemStack> stacks = new ArrayList<>();
    private final BitSet freeSlots = new BitSet();
    private boolean dirty;
    private int syncTicks;
    private final IItemHandler handler = new VaultHandler();

    /** Zero-capacity handler returned while the controller chunk is unloaded. */
    private static final IItemHandler ZERO_CAPACITY = new IItemHandler() {
        @Override
        public int getSlots() {
            return 0;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    };

    public CastIronVaultBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAST_IRON_VAULT.get(), pos, state);
        resizeStacks(slotCapacityInternal());
    }

    public boolean isController() {
        return controllerOffset.equals(Vec3i.ZERO);
    }

    public Vec3i controllerOffset() {
        return controllerOffset;
    }

    public BlockPos getControllerPos() {
        return worldPosition.subtract(controllerOffset);
    }

    public int getWidth() {
        CastIronVaultBlockEntity controller = isController() ? this : resolveController();
        return controller != null ? controller.width : 1;
    }

    public int getHeight() {
        CastIronVaultBlockEntity controller = isController() ? this : resolveController();
        return controller != null ? controller.height : 1;
    }

    /** Total slots of the whole structure this block belongs to. */
    public int getTotalSlots() {
        CastIronVaultBlockEntity controller = isController() ? this : resolveController();
        return controller != null ? controller.slotCapacityInternal() : VaultMultiblockLogic.SLOTS_PER_BLOCK;
    }

    /** Occupied slots of the whole structure this block belongs to. */
    public int getUsedSlots() {
        CastIronVaultBlockEntity controller = isController() ? this : resolveController();
        return controller != null ? controller.usedSlotsInternal() : 0;
    }

    /**
     * The item handler exposed to neighbours and the world. Parts delegate
     * to their controller; when the controller position is not loaded a
     * zero-capacity handler is returned without forcing a chunk load.
     */
    public IItemHandler getItemHandler() {
        if (isController()) {
            if (level != null && !level.isLoaded(worldPosition)) {
                return ZERO_CAPACITY;
            }
            return handler;
        }
        CastIronVaultBlockEntity controller = resolveController();
        return controller != null ? controller.handler : ZERO_CAPACITY;
    }

    @Nullable
    private CastIronVaultBlockEntity resolveController() {
        if (level == null) {
            return null;
        }
        BlockPos controllerPos = getControllerPos();
        if (!level.isLoaded(controllerPos)) {
            return null;
        }
        BlockEntity entity = level.getBlockEntity(controllerPos);
        return entity instanceof CastIronVaultBlockEntity vault ? vault : null;
    }

    private int slotCapacityInternal() {
        return VaultMultiblockLogic.capacitySlots(width * width * height);
    }

    private int usedSlotsInternal() {
        int used = 0;
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                used++;
            }
        }
        return used;
    }

    private void resizeStacks(int capacity) {
        while (stacks.size() < capacity) {
            stacks.add(ItemStack.EMPTY);
        }
        while (stacks.size() > capacity) {
            stacks.remove(stacks.size() - 1);
        }
        rebuildFreeSlots();
    }

    private void rebuildFreeSlots() {
        freeSlots.clear();
        for (int i = 0; i < stacks.size(); i++) {
            if (stacks.get(i).isEmpty()) {
                freeSlots.set(i);
            }
        }
    }

    private void markDirtyInternal(boolean notifyComparators) {
        dirty = true;
        setChanged();
        if (notifyComparators && level instanceof ServerLevel serverLevel) {
            serverLevel.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    /** Server tick: client sync is thinned to every 8 ticks while dirty. */
    public void serverTick() {
        if (level == null || level.isClientSide() || !isController() || !dirty) {
            return;
        }
        syncTicks++;
        if (syncTicks % 8 != 0) {
            return;
        }
        dirty = false;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /**
     * Inserts as much of {@code stack} as fits (merging into partial stacks
     * first, then the first free slot). Returns the remainder.
     */
    private ItemStack insertIntoController(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();
        int capacity = stacks.size();
        // Merge into existing partial stacks of the same item.
        for (int i = 0; i < capacity && !remaining.isEmpty(); i++) {
            ItemStack existing = stacks.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int space = Math.min(64, existing.getMaxStackSize()) - existing.getCount();
                if (space > 0) {
                    int moved = Math.min(space, remaining.getCount());
                    if (!simulate) {
                        existing.grow(moved);
                    }
                    remaining.shrink(moved);
                }
            }
        }
        // Place the rest into free slots, splitting across slots as needed.
        while (!remaining.isEmpty()) {
            int free = VaultMultiblockLogic.firstFreeSlot(freeSlots, capacity);
            if (free < 0) {
                break;
            }
            int moved = Math.min(Math.min(64, remaining.getMaxStackSize()), remaining.getCount());
            if (!simulate) {
                ItemStack placed = remaining.copy();
                placed.setCount(moved);
                stacks.set(free, placed);
                freeSlots.clear(free);
            }
            remaining.shrink(moved);
        }
        if (!simulate && remaining.getCount() != stack.getCount()) {
            markDirtyInternal(true);
        }
        return remaining;
    }

    /** Collects copies of every non-empty stack held by this controller. */
    private List<ItemStack> collectStacksInternal() {
        List<ItemStack> collected = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                collected.add(stack.copy());
            }
        }
        return collected;
    }

    private void clearStacksInternal() {
        for (int i = 0; i < stacks.size(); i++) {
            stacks.set(i, ItemStack.EMPTY);
        }
        rebuildFreeSlots();
    }

    // ------------------------------------------------------------------
    // Placement merge / break dissolve (shared by the block hooks)
    // ------------------------------------------------------------------

    /**
     * Attempts to merge the vault block at {@code pos} with its connected
     * neighbours. Only a valid single cuboid through the pure logic merges;
     * anything else leaves every existing structure exactly as it was.
     *
     * @return whether a merge happened
     */
    public static boolean tryMergeAt(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return false;
        }
        CastIronVaultBlockEntity placed = vaultAt(level, pos);
        if (placed == null || !placed.isController()) {
            return false;
        }
        Set<BlockPos> component = connectedComponent(level, pos);
        if (component.size() <= 1) {
            return false;
        }

        // Partition the component by the structure each block belongs to.
        Map<BlockPos, Set<Pos3i>> blocksByController = new LinkedHashMap<>();
        Map<BlockPos, List<ItemStack>> stacksByController = new LinkedHashMap<>();
        for (BlockPos blockPos : component) {
            CastIronVaultBlockEntity blockBe = vaultAt(level, blockPos);
            if (blockBe == null) {
                return false;
            }
            BlockPos controllerPos = blockBe.getControllerPos();
            blocksByController.computeIfAbsent(controllerPos, key -> new LinkedHashSet<>())
                    .add(toLogic(blockPos));
            if (!stacksByController.containsKey(controllerPos)) {
                CastIronVaultBlockEntity controllerBe = vaultAt(level, controllerPos);
                if (controllerBe == null || !controllerBe.isController()) {
                    return false;
                }
                stacksByController.put(controllerPos, controllerBe.collectStacksInternal());
            }
        }

        List<CollectionHolder> neighbours = new ArrayList<>();
        for (Map.Entry<BlockPos, Set<Pos3i>> entry : blocksByController.entrySet()) {
            if (entry.getKey().equals(pos)) {
                continue;
            }
            neighbours.add(new CollectionHolder(new ArrayList<>(entry.getValue())));
        }
        Optional<VaultMultiblockLogic.MergePlan> plan;
        try {
            plan = VaultMultiblockLogic.planMergeAll(toLogic(pos),
                    neighbours.stream().map(CollectionHolder::blocks).toList());
        } catch (IllegalArgumentException invalid) {
            return false;
        }
        if (plan.isEmpty()) {
            return false;
        }
        Prism prism = plan.get().prism();
        BlockPos newControllerPos = toBlockPos(prism.min());
        // Already one structure with exactly these bounds: nothing to do.
        if (blocksByController.size() == 1 && blocksByController.containsKey(newControllerPos)
                && blocksByController.get(newControllerPos).size() == component.size()) {
            CastIronVaultBlockEntity existing = vaultAt(level, newControllerPos);
            if (existing != null && existing.width == prism.width() && existing.height == prism.height()) {
                return false;
            }
        }

        // Collect every stack from every old controller before mutating.
        List<ItemStack> allStacks = new ArrayList<>();
        for (List<ItemStack> stacks : stacksByController.values()) {
            for (ItemStack stack : stacks) {
                allStacks.add(stack.copy());
            }
        }

        for (Pos3i logicPos : prism.blocks()) {
            BlockPos blockPos = toBlockPos(logicPos);
            CastIronVaultBlockEntity blockBe = vaultAt(level, blockPos);
            if (blockBe == null) {
                continue;
            }
            blockBe.controllerOffset = new Vec3i(
                    logicPos.x() - prism.min().x(),
                    logicPos.y() - prism.min().y(),
                    logicPos.z() - prism.min().z());
            blockBe.clearStacksInternal();
            if (blockPos.equals(newControllerPos)) {
                blockBe.width = prism.width();
                blockBe.height = prism.height();
                blockBe.resizeStacks(blockBe.slotCapacityInternal());
            } else {
                blockBe.width = 1;
                blockBe.height = 1;
            }
            blockBe.markDirtyInternal(false);
            level.sendBlockUpdated(blockPos, blockBe.getBlockState(), blockBe.getBlockState(), 3);
        }

        // Re-place all collected stacks into the new controller, counts kept.
        CastIronVaultBlockEntity newController = vaultAt(level, newControllerPos);
        if (newController != null) {
            for (ItemStack stack : allStacks) {
                ItemStack remainder = newController.insertIntoController(stack, false);
                if (!remainder.isEmpty()) {
                    // Cannot happen: the merged capacity covers every old
                    // slot. Keep the remainder so nothing is silently lost.
                    newController.stacks.add(remainder);
                    newController.rebuildFreeSlots();
                }
            }
            newController.markDirtyInternal(true);
        }
        return true;
    }

    private record CollectionHolder(List<Pos3i> blocks) {
    }

    /**
     * Dissolves the structure containing {@code brokenPos} after that block
     * was removed: the remaining blocks are regrouped into valid cuboids
     * (or single blocks) and the items are redistributed into them.
     *
     * @return stacks that no longer fit anywhere, to be dropped by the caller
     */
    public static List<ItemStack> dissolveOnBreak(Level level, BlockPos brokenPos) {
        if (level.isClientSide()) {
            return List.of();
        }
        // During onRemove the broken position's state may already be air, but
        // its block entity is still present until the level removes it.
        if (!level.isLoaded(brokenPos)) {
            return List.of();
        }
        CastIronVaultBlockEntity brokenBe = level.getBlockEntity(brokenPos) instanceof CastIronVaultBlockEntity vault
                ? vault : null;
        if (brokenBe == null) {
            return List.of();
        }
        BlockPos controllerPos = brokenBe.getControllerPos();
        CastIronVaultBlockEntity controller = controllerPos.equals(brokenPos) ? brokenBe
                : vaultAt(level, controllerPos);
        if (controller == null || !controller.isController()) {
            return brokenBe.collectStacksInternal();
        }
        List<ItemStack> pool = controller.collectStacksInternal();
        Prism oldPrism = new Prism(toLogic(controllerPos), controller.width, controller.height);
        Set<BlockPos> remaining = new LinkedHashSet<>();
        for (Pos3i logicPos : oldPrism.blocks()) {
            BlockPos blockPos = toBlockPos(logicPos);
            if (!blockPos.equals(brokenPos) && vaultAt(level, blockPos) != null) {
                remaining.add(blockPos);
            }
        }
        if (remaining.isEmpty()) {
            controller.clearStacksInternal();
            return pool;
        }

        // Regroup: each connected component stays whole when it is a valid
        // prism, otherwise its blocks become independent 1x1 vaults.
        List<Set<BlockPos>> targets = new ArrayList<>();
        for (Set<BlockPos> component : connectedComponents(remaining)) {
            Set<Pos3i> componentLogic = new LinkedHashSet<>();
            for (BlockPos blockPos : component) {
                componentLogic.add(toLogic(blockPos));
            }
            if (VaultMultiblockLogic.prismOf(componentLogic).isPresent()) {
                targets.add(component);
            } else {
                for (BlockPos blockPos : component) {
                    targets.add(Set.of(blockPos));
                }
            }
        }
        // Deterministic order: by controller position (y, x, z).
        targets.sort((a, b) -> {
            BlockPos pa = controllerPosOfTarget(a);
            BlockPos pb = controllerPosOfTarget(b);
            int cmp = Integer.compare(pa.getY(), pb.getY());
            if (cmp == 0) {
                cmp = Integer.compare(pa.getX(), pb.getX());
            }
            if (cmp == 0) {
                cmp = Integer.compare(pa.getZ(), pb.getZ());
            }
            return cmp;
        });

        List<ItemStack> excess = new ArrayList<>();
        for (Set<BlockPos> target : targets) {
            Prism targetPrism = VaultMultiblockLogic.prismOf(toLogicSet(target))
                    .orElseGet(() -> new Prism(toLogic(target.iterator().next()), 1, 1));
            BlockPos targetController = toBlockPos(targetPrism.min());
            for (BlockPos blockPos : target) {
                CastIronVaultBlockEntity blockBe = vaultAt(level, blockPos);
                if (blockBe == null) {
                    continue;
                }
                blockBe.controllerOffset = new Vec3i(
                        blockPos.getX() - targetController.getX(),
                        blockPos.getY() - targetController.getY(),
                        blockPos.getZ() - targetController.getZ());
                blockBe.clearStacksInternal();
                if (blockPos.equals(targetController)) {
                    blockBe.width = targetPrism.width();
                    blockBe.height = targetPrism.height();
                    blockBe.resizeStacks(blockBe.slotCapacityInternal());
                } else {
                    blockBe.width = 1;
                    blockBe.height = 1;
                }
                blockBe.markDirtyInternal(false);
                level.sendBlockUpdated(blockPos, blockBe.getBlockState(), blockBe.getBlockState(), 3);
            }
            CastIronVaultBlockEntity targetBe = vaultAt(level, targetController);
            if (targetBe == null) {
                continue;
            }
            // Fill this target from the shared pool until it is full.
            List<ItemStack> leftover = new ArrayList<>();
            for (ItemStack stack : pool) {
                ItemStack remainder = targetBe.insertIntoController(stack, false);
                if (!remainder.isEmpty()) {
                    leftover.add(remainder);
                }
            }
            pool = leftover;
        }
        excess.addAll(pool);
        // The broken controller keeps nothing; its BE is being removed anyway.
        // A surviving controller must keep the stacks redistributed into it above.
        if (brokenPos.equals(controllerPos)) {
            controller.clearStacksInternal();
        }
        return excess;
    }

    private static BlockPos controllerPosOfTarget(Set<BlockPos> target) {
        BlockPos min = null;
        for (BlockPos pos : target) {
            if (min == null || pos.getY() < min.getY()
                    || (pos.getY() == min.getY() && pos.getX() < min.getX())
                    || (pos.getY() == min.getY() && pos.getX() == min.getX() && pos.getZ() < min.getZ())) {
                min = pos;
            }
        }
        return min;
    }

    private static Set<BlockPos> connectedComponent(Level level, BlockPos start) {
        Set<BlockPos> seen = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (!seen.contains(next) && level.isLoaded(next) && vaultAt(level, next) != null) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    private static List<Set<BlockPos>> connectedComponents(Set<BlockPos> blocks) {
        List<Set<BlockPos>> components = new ArrayList<>();
        Set<BlockPos> unvisited = new LinkedHashSet<>(blocks);
        while (!unvisited.isEmpty()) {
            BlockPos start = unvisited.iterator().next();
            Set<BlockPos> component = new LinkedHashSet<>();
            Deque<BlockPos> queue = new ArrayDeque<>();
            component.add(start);
            queue.add(start);
            unvisited.remove(start);
            while (!queue.isEmpty()) {
                BlockPos current = queue.poll();
                for (Direction dir : Direction.values()) {
                    BlockPos next = current.relative(dir);
                    if (unvisited.remove(next)) {
                        component.add(next);
                        queue.add(next);
                    }
                }
            }
            components.add(component);
        }
        return components;
    }

    private static Set<Pos3i> toLogicSet(Set<BlockPos> blocks) {
        Set<Pos3i> logic = new LinkedHashSet<>();
        for (BlockPos blockPos : blocks) {
            logic.add(toLogic(blockPos));
        }
        return logic;
    }

    private static Pos3i toLogic(BlockPos pos) {
        return new Pos3i(pos.getX(), pos.getY(), pos.getZ());
    }

    private static BlockPos toBlockPos(Pos3i pos) {
        return new BlockPos(pos.x(), pos.y(), pos.z());
    }

    @Nullable
    private static CastIronVaultBlockEntity vaultAt(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        if (!(level.getBlockState(pos).getBlock() instanceof CastIronVaultBlock)) {
            return null;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        return entity instanceof CastIronVaultBlockEntity vault ? vault : null;
    }

    // ------------------------------------------------------------------
    // Item handler (controller view over the slot list)
    // ------------------------------------------------------------------

    private final class VaultHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return stacks.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (slot < 0 || slot >= stacks.size()) {
                return ItemStack.EMPTY;
            }
            return stacks.get(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot < 0 || slot >= stacks.size() || stack.isEmpty()) {
                return stack;
            }
            ItemStack existing = stacks.get(slot);
            if (existing.isEmpty()) {
                int moved = Math.min(Math.min(64, stack.getMaxStackSize()), stack.getCount());
                if (!simulate) {
                    ItemStack placed = stack.copy();
                    placed.setCount(moved);
                    stacks.set(slot, placed);
                    freeSlots.clear(slot);
                    markDirtyInternal(true);
                }
                ItemStack remainder = stack.copy();
                remainder.shrink(moved);
                return remainder;
            }
            if (!ItemStack.isSameItemSameComponents(existing, stack)) {
                return stack;
            }
            int space = Math.min(64, existing.getMaxStackSize()) - existing.getCount();
            if (space <= 0) {
                return stack;
            }
            int moved = Math.min(space, stack.getCount());
            if (!simulate) {
                existing.grow(moved);
                markDirtyInternal(true);
            }
            ItemStack remainder = stack.copy();
            remainder.shrink(moved);
            return remainder;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < 0 || slot >= stacks.size() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack existing = stacks.get(slot);
            if (existing.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int extracted = Math.min(amount, existing.getCount());
            ItemStack result = existing.copy();
            result.setCount(extracted);
            if (!simulate) {
                existing.shrink(extracted);
                if (existing.isEmpty()) {
                    stacks.set(slot, ItemStack.EMPTY);
                    freeSlots.set(slot);
                }
                markDirtyInternal(true);
            }
            return result;
        }

        @Override
        public int getSlotLimit(int slot) {
            if (slot < 0 || slot >= stacks.size()) {
                return 64;
            }
            ItemStack existing = stacks.get(slot);
            return existing.isEmpty() ? 64 : Math.min(64, existing.getMaxStackSize());
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= 0 && slot < stacks.size() && !stack.isEmpty();
        }
    }

    // ------------------------------------------------------------------
    // Persistence / client sync
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Width", width);
        tag.putInt("Height", height);
        tag.putInt("OffsetX", controllerOffset.getX());
        tag.putInt("OffsetY", controllerOffset.getY());
        tag.putInt("OffsetZ", controllerOffset.getZ());
        if (isController()) {
            tag.putInt("Used", usedSlotsInternal());
            tag.putInt("Total", slotCapacityInternal());
            ListTag inventory = new ListTag();
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty()) {
                    inventory.add(stack.save(provider));
                }
            }
            tag.putInt("ItemCount", inventory.size());
            tag.put("Inventory", inventory);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        width = Math.max(1, tag.getInt("Width"));
        height = Math.max(1, tag.getInt("Height"));
        controllerOffset = new Vec3i(tag.getInt("OffsetX"), tag.getInt("OffsetY"), tag.getInt("OffsetZ"));
        if (width == 0 || height == 0) {
            width = 1;
            height = 1;
        }
        resizeStacks(slotCapacityInternal());
        // Client sync tags carry no inventory: keep whatever is already here.
        if (tag.contains("Inventory")) {
            clearStacksInternal();
            ListTag inventory = tag.getList("Inventory", Tag.TAG_COMPOUND);
            int capacity = stacks.size();
            for (int i = 0; i < inventory.size() && i < capacity; i++) {
                ItemStack parsed = ItemStack.parse(provider, inventory.get(i)).orElse(ItemStack.EMPTY);
                stacks.set(i, parsed);
            }
            rebuildFreeSlots();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Width", width);
        tag.putInt("Height", height);
        tag.putInt("OffsetX", controllerOffset.getX());
        tag.putInt("OffsetY", controllerOffset.getY());
        tag.putInt("OffsetZ", controllerOffset.getZ());
        CastIronVaultBlockEntity controller = isController() ? this : resolveController();
        if (controller != null) {
            tag.putInt("Used", controller.usedSlotsInternal());
            tag.putInt("Total", controller.slotCapacityInternal());
        }
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
