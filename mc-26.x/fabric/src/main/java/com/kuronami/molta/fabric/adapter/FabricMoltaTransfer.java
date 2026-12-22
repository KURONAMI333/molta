package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.SteamBucketHandler;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.MoltaFluids;
import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.BlockItemCache;
import com.kuronami.molta.transfer.FluidUnits;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiCache;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Fabric 1.21.1 implementation of {@link MoltaTransfer} backed by Fabric
 * Transfer API v1 ({@link FluidStorage}, {@link ItemStorage},
 * {@link BlockApiCache}, {@link FluidStorageUtil}, {@link ContainerItemContext}).
 */
public final class FabricMoltaTransfer implements MoltaTransfer {

    public static final FabricMoltaTransfer INSTANCE = new FabricMoltaTransfer();

    private FabricMoltaTransfer() {
    }

    @Nullable
    private static MoltaFluidHandler wrapFluid(@Nullable Storage<FluidVariant> storage) {
        if (storage == null) {
            return null;
        }
        if (storage instanceof FabricFluidStorage adapter) {
            return adapter.getMoltaDelegate();
        }
        return new FabricToMoltaFluidHandler(storage);
    }

    @Nullable
    private static MoltaItemHandler wrapItem(@Nullable Storage<ItemVariant> storage) {
        if (storage == null) {
            return null;
        }
        if (storage instanceof FabricItemStorage adapter) {
            return adapter.getMoltaDelegate();
        }
        return new FabricToMoltaItemHandler(storage);
    }

    @Override
    public @Nullable MoltaFluidHandler findBlockFluid(Level level, BlockPos pos, @Nullable Direction side) {
        if (level == null || pos == null) {
            return null;
        }
        return wrapFluid(FluidStorage.SIDED.find(level, pos, side));
    }

    @Override
    public @Nullable MoltaItemHandler findBlockItem(Level level, BlockPos pos, @Nullable Direction side) {
        if (level == null || pos == null) {
            return null;
        }
        return wrapItem(ItemStorage.SIDED.find(level, pos, side));
    }

    @Override
    public @Nullable MoltaFluidHandler findEntityFluid(Entity entity, @Nullable Direction side) {
        if (entity instanceof SteamBuggyEntity buggy) {
            return buggy.getTankFluidHandler();
        }
        return null;
    }

    @Override
    public @Nullable MoltaFluidHandlerItem findItemFluid(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        if (stack.is(ModItems.STEAM_BUCKET.get())) {
            return new SteamBucketHandler(stack);
        }
        if (stack.is(ModItems.SUPERHEATED_STEAM_BUCKET.get())) {
            return new SteamBucketHandler(stack, ModFluids.SUPERHEATED_STEAM,
                    ModItems.SUPERHEATED_STEAM_BUCKET.get());
        }
        MutableSingleSlot slot = new MutableSingleSlot(stack.copyWithCount(1));
        ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(slot);
        Storage<FluidVariant> itemStorage = FluidStorage.ITEM.find(slot.getStack(), ctx);
        if (itemStorage == null) {
            return null;
        }
        return new FabricFluidHandlerItemAdapter(slot, itemStorage);
    }

    @Override
    public BlockFluidCache createFluidCache(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        BlockApiCache<Storage<FluidVariant>, Direction> cache =
                BlockApiCache.create(FluidStorage.SIDED, level, pos);
        return new BlockFluidCache() {
            @Override
            public @Nullable MoltaFluidHandler getCapability() {
                return wrapFluid(cache.find(side));
            }

            @Override
            public ServerLevel level() {
                return level;
            }

            @Override
            public BlockPos pos() {
                return pos;
            }

            @Override
            public @Nullable Object context() {
                return side;
            }
        };
    }

    @Override
    public BlockItemCache createItemCache(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        BlockApiCache<Storage<ItemVariant>, Direction> cache =
                BlockApiCache.create(ItemStorage.SIDED, level, pos);
        return new BlockItemCache() {
            @Override
            public @Nullable MoltaItemHandler getCapability() {
                return wrapItem(cache.find(side));
            }

            @Override
            public ServerLevel level() {
                return level;
            }

            @Override
            public BlockPos pos() {
                return pos;
            }

            @Override
            public @Nullable Object context() {
                return side;
            }
        };
    }

    @Override
    public boolean hasFluidHandler(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return FluidStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)) != null;
    }

    @Override
    public MoltaFluidStack getFluidContained(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        Storage<FluidVariant> storage = FluidStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack));
        if (storage == null) {
            return MoltaFluidStack.EMPTY;
        }
        for (StorageView<FluidVariant> view : storage) {
            if (!view.isResourceBlank() && view.getAmount() >= FluidUnits.DROPLETS_PER_MB) {
                return FabricFluidConverters.toMolta(
                        view.getResource(),
                        FluidUnits.dropletsToMbFloor(view.getAmount()));
            }
        }
        return MoltaFluidStack.EMPTY;
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, Level level, BlockPos pos,
            @Nullable Direction face) {
        if (player == null || level == null || pos == null) {
            return false;
        }
        Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, pos, face);
        if (storage == null) {
            return false;
        }
        return FluidStorageUtil.interactWithFluidStorage(storage, player, hand);
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, MoltaFluidHandler target) {
        if (player == null || target == null) {
            return false;
        }
        return FluidStorageUtil.interactWithFluidStorage(new FabricFluidStorage(target), player, hand);
    }

    @Override
    public Optional<ItemStack> tryFillContainer(ItemStack container, MoltaFluidHandler source,
            int maxAmount, @Nullable Player player, boolean doFill) {
        if (container == null || container.isEmpty() || source == null || maxAmount <= 0) {
            return Optional.empty();
        }
        MutableSingleSlot slot = new MutableSingleSlot(container.copyWithCount(1));
        ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(slot);
        Storage<FluidVariant> itemStorage = FluidStorage.ITEM.find(slot.getStack(), ctx);
        if (itemStorage == null) {
            return Optional.empty();
        }
        FabricFluidStorage sourceStorage = new FabricFluidStorage(source);
        long maxDroplets = FluidUnits.mbToDroplets(maxAmount);
        try (Transaction tx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            long moved = StorageUtil.move(sourceStorage, itemStorage, v -> true, maxDroplets, tx);
            if (moved <= 0L) {
                return Optional.empty();
            }
            ItemStack result = slot.getStack().copy();
            if (doFill) {
                tx.commit();
            }
            return Optional.of(result);
        }
    }

    @Override
    public Optional<ItemStack> tryEmptyContainer(ItemStack container, MoltaFluidHandler destination,
            int maxAmount, @Nullable Player player, boolean doDrain) {
        if (container == null || container.isEmpty() || destination == null || maxAmount <= 0) {
            return Optional.empty();
        }
        MutableSingleSlot slot = new MutableSingleSlot(container.copyWithCount(1));
        ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(slot);
        Storage<FluidVariant> itemStorage = FluidStorage.ITEM.find(slot.getStack(), ctx);
        if (itemStorage == null) {
            return Optional.empty();
        }
        FabricFluidStorage destStorage = new FabricFluidStorage(destination);
        long maxDroplets = FluidUnits.mbToDroplets(maxAmount);
        try (Transaction tx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            long moved = StorageUtil.move(itemStorage, destStorage, v -> true, maxDroplets, tx);
            if (moved <= 0L) {
                return Optional.empty();
            }
            ItemStack result = slot.getStack().copy();
            if (doDrain) {
                tx.commit();
            }
            return Optional.of(result);
        }
    }

    @Override
    public ItemStack getFilledBucket(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Item bucket = MoltaFluids.bucketOf(fluidStack.getFluid());
        return bucket == null || bucket == Items.AIR ? ItemStack.EMPTY : new ItemStack(bucket);
    }

    @Override
    public Component getFluidDisplayName(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return Component.empty();
        }
        return FluidVariantAttributes.getName(FabricFluidConverters.toVariant(fluidStack));
    }

    @Override
    public int getFluidTemperature(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return 300;
        }
        return FluidVariantAttributes.getTemperature(FabricFluidConverters.toVariant(fluidStack));
    }

    /** Single-item mutable slot backing {@link ContainerItemContext} for container fill/empty operations. */
    private static final class MutableSingleSlot extends SingleStackStorage {
        private ItemStack stack;

        private MutableSingleSlot(ItemStack initial) {
            this.stack = initial;
        }

        @Override
        protected ItemStack getStack() {
            return stack;
        }

        @Override
        protected void setStack(ItemStack stack) {
            this.stack = stack;
        }
    }

    /** Wraps a Fabric item fluid storage + its mutable container slot as {@link MoltaFluidHandlerItem}. */
    private static final class FabricFluidHandlerItemAdapter implements MoltaFluidHandlerItem {
        private final MutableSingleSlot slot;
        private final FabricToMoltaFluidHandler fluidDelegate;

        private FabricFluidHandlerItemAdapter(MutableSingleSlot slot, Storage<FluidVariant> storage) {
            this.slot = slot;
            this.fluidDelegate = new FabricToMoltaFluidHandler(storage);
        }

        @Override
        public ItemStack getContainer() {
            return slot.getStack();
        }

        @Override
        public int getTanks() {
            return fluidDelegate.getTanks();
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return fluidDelegate.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return fluidDelegate.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return fluidDelegate.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            return fluidDelegate.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return fluidDelegate.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return fluidDelegate.drain(maxDrain, action);
        }
    }
}
