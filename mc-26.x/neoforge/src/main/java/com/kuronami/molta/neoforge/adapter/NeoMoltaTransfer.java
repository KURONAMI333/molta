package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.registry.MoltaFluids;
import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.BlockItemCache;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

/**
 * NeoForge 26.x implementation of {@link MoltaTransfer}. Wraps the resource
 * handler capabilities, block capability caches and fluid utilities behind the
 * loader-neutral boundary.
 */
public final class NeoMoltaTransfer implements MoltaTransfer {
    public static final NeoMoltaTransfer INSTANCE = new NeoMoltaTransfer();

    private NeoMoltaTransfer() {
    }

    private static MoltaFluidHandler wrapFluid(@Nullable ResourceHandler<FluidResource> handler) {
        if (handler == null) {
            return null;
        }
        if (handler instanceof NeoFluidHandlerAdapter adapter) {
            return adapter.getMoltaDelegate();
        }
        return new NeoToMoltaFluidHandler(handler);
    }

    private static MoltaItemHandler wrapItem(@Nullable ResourceHandler<ItemResource> handler) {
        if (handler == null) {
            return null;
        }
        if (handler instanceof NeoItemHandlerAdapter adapter) {
            return adapter.getMoltaDelegate();
        }
        return new NeoToMoltaItemHandler(handler);
    }

    /**
     * Creates an {@link ItemAccess} backed by a one-slot handler instead of
     * {@link ItemAccess#forStack}, because a stack-backed access refuses to
     * swap the item (empty bucket to filled bucket and back). The handler is
     * kept alive by the returned access, and its slot 0 always holds the
     * current item.
     */
    private static ItemAccess exchangeableAccess(ItemStack stack) {
        ItemStacksResourceHandler holder = new ItemStacksResourceHandler(1);
        holder.set(0, ItemResource.of(stack), stack.getCount());
        return ItemAccess.forHandlerIndex(holder, 0);
    }

    @Override
    public @Nullable MoltaFluidHandler findBlockFluid(Level level, BlockPos pos, @Nullable Direction side) {
        return wrapFluid(level.getCapability(Capabilities.Fluid.BLOCK, pos, side));
    }

    @Override
    public @Nullable MoltaItemHandler findBlockItem(Level level, BlockPos pos, @Nullable Direction side) {
        return wrapItem(level.getCapability(Capabilities.Item.BLOCK, pos, side));
    }

    @Override
    public @Nullable MoltaFluidHandler findEntityFluid(Entity entity, @Nullable Direction side) {
        return wrapFluid(entity.getCapability(Capabilities.Fluid.ENTITY, side));
    }

    @Override
    public @Nullable MoltaFluidHandlerItem findItemFluid(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ItemAccess itemAccess = exchangeableAccess(stack);
        ResourceHandler<FluidResource> handler = Capabilities.Fluid.ITEM.getCapability(stack, itemAccess);
        if (handler == null) {
            return null;
        }
        if (handler instanceof NeoFluidHandlerItemAdapter adapter) {
            return adapter.getMoltaItemDelegate();
        }
        return new NeoToMoltaFluidHandlerItem(handler, itemAccess);
    }

    @Override
    public BlockFluidCache createFluidCache(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        BlockCapabilityCache<ResourceHandler<FluidResource>, Direction> cache =
                BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, level, pos, side);
        return new BlockFluidCache() {
            @Override
            public @Nullable MoltaFluidHandler getCapability() {
                return wrapFluid(cache.getCapability());
            }

            @Override
            public ServerLevel level() {
                return cache.level();
            }

            @Override
            public BlockPos pos() {
                return cache.pos();
            }

            @Override
            public @Nullable Object context() {
                return cache.context();
            }
        };
    }

    @Override
    public BlockItemCache createItemCache(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        BlockCapabilityCache<ResourceHandler<ItemResource>, Direction> cache =
                BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, pos, side);
        return new BlockItemCache() {
            @Override
            public @Nullable MoltaItemHandler getCapability() {
                return wrapItem(cache.getCapability());
            }

            @Override
            public ServerLevel level() {
                return cache.level();
            }

            @Override
            public BlockPos pos() {
                return cache.pos();
            }

            @Override
            public @Nullable Object context() {
                return cache.context();
            }
        };
    }

    @Override
    public boolean hasFluidHandler(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && Capabilities.Fluid.ITEM.getCapability(stack, ItemAccess.forStack(stack)) != null;
    }

    @Override
    public MoltaFluidStack getFluidContained(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        return NeoFluidConverters.toMolta(FluidUtil.getFirstStackContained(stack));
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, Level level, BlockPos pos,
            @Nullable Direction face) {
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, face, null);
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, MoltaFluidHandler target) {
        if (target == null) {
            return false;
        }
        return FluidUtil.interactWithFluidHandler(player, hand, null,
                new NeoFluidHandlerAdapter(target), null);
    }

    @Override
    public Optional<ItemStack> tryFillContainer(ItemStack container, MoltaFluidHandler source,
            int maxAmount, @Nullable Player player, boolean doFill) {
        if (container == null || container.isEmpty() || source == null) {
            return Optional.empty();
        }
        ItemAccess itemAccess = exchangeableAccess(container.copyWithCount(1));
        ResourceHandler<FluidResource> itemHandler = itemAccess.getCapability(Capabilities.Fluid.ITEM);
        if (itemHandler == null) {
            return Optional.empty();
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int moved = ResourceHandlerUtil.move(new NeoFluidHandlerAdapter(source), itemHandler,
                    resource -> true, maxAmount, transaction);
            if (moved <= 0) {
                return Optional.empty();
            }
            if (doFill) {
                transaction.commit();
            }
            return Optional.of(itemAccess.getResource().toStack(itemAccess.getAmount()));
        }
    }

    @Override
    public Optional<ItemStack> tryEmptyContainer(ItemStack container, MoltaFluidHandler destination,
            int maxAmount, @Nullable Player player, boolean doDrain) {
        if (container == null || container.isEmpty() || destination == null) {
            return Optional.empty();
        }
        ItemAccess itemAccess = exchangeableAccess(container.copyWithCount(1));
        ResourceHandler<FluidResource> itemHandler = itemAccess.getCapability(Capabilities.Fluid.ITEM);
        if (itemHandler == null) {
            return Optional.empty();
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int moved = ResourceHandlerUtil.move(itemHandler, new NeoFluidHandlerAdapter(destination),
                    resource -> true, maxAmount, transaction);
            if (moved <= 0) {
                return Optional.empty();
            }
            if (doDrain) {
                transaction.commit();
            }
            return Optional.of(itemAccess.getResource().toStack(itemAccess.getAmount()));
        }
    }

    @Override
    public ItemStack getFilledBucket(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return MoltaFluids.bucketOf(fluidStack.getFluid()).getDefaultInstance();
    }

    @Override
    public Component getFluidDisplayName(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return Component.empty();
        }
        return NeoFluidConverters.toResource(fluidStack).getHoverName();
    }

    @Override
    public int getFluidTemperature(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return 300;
        }
        var def = NeoFluidRegistrar.findDef(fluidStack.getFluid());
        if (def != null) {
            return def.temperature();
        }
        return 300;
    }
}
