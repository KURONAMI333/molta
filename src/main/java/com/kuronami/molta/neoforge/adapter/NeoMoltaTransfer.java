package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.BlockItemCache;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * NeoForge 1.21.1 implementation of {@link MoltaTransfer}. Wraps capabilities,
 * block capability caches and fluid utilities behind the loader-neutral
 * boundary.
 */
public final class NeoMoltaTransfer implements MoltaTransfer {
    public static final NeoMoltaTransfer INSTANCE = new NeoMoltaTransfer();

    private NeoMoltaTransfer() {
    }

    private static MoltaFluidHandler wrapFluid(@Nullable IFluidHandler handler) {
        if (handler == null) {
            return null;
        }
        if (handler instanceof NeoFluidHandlerAdapter adapter) {
            return adapter.getMoltaDelegate();
        }
        return new NeoToMoltaFluidHandler(handler);
    }

    private static MoltaItemHandler wrapItem(@Nullable IItemHandler handler) {
        if (handler == null) {
            return null;
        }
        if (handler instanceof NeoItemHandlerAdapter adapter) {
            return adapter.getMoltaDelegate();
        }
        return new NeoToMoltaItemHandler(handler);
    }

    @Override
    public @Nullable MoltaFluidHandler findBlockFluid(Level level, BlockPos pos, @Nullable Direction side) {
        return wrapFluid(level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side));
    }

    @Override
    public @Nullable MoltaItemHandler findBlockItem(Level level, BlockPos pos, @Nullable Direction side) {
        return wrapItem(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side));
    }

    @Override
    public @Nullable MoltaFluidHandler findEntityFluid(Entity entity, @Nullable Direction side) {
        return wrapFluid(entity.getCapability(Capabilities.FluidHandler.ENTITY, side));
    }

    @Override
    public @Nullable MoltaFluidHandlerItem findItemFluid(ItemStack stack) {
        IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return null;
        }
        if (handler instanceof NeoFluidHandlerItemAdapter adapter) {
            return adapter.getMoltaItemDelegate();
        }
        if (handler instanceof NeoFluidHandlerAdapter adapter && adapter.getMoltaDelegate() instanceof MoltaFluidHandlerItem item) {
            return item;
        }
        return new NeoToMoltaFluidHandlerItem(handler);
    }

    @Override
    public BlockFluidCache createFluidCache(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        BlockCapabilityCache<IFluidHandler, Direction> cache =
                BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, pos, side);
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
        BlockCapabilityCache<IItemHandler, Direction> cache =
                BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, pos, side);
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
        return stack != null && !stack.isEmpty() && FluidUtil.getFluidHandler(stack).isPresent();
    }

    @Override
    public MoltaFluidStack getFluidContained(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        return FluidUtil.getFluidContained(stack).map(NeoFluidConverters::toMolta).orElse(MoltaFluidStack.EMPTY);
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, Level level, BlockPos pos,
            @Nullable Direction face) {
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, face);
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, MoltaFluidHandler target) {
        return FluidUtil.interactWithFluidHandler(player, hand, new NeoFluidHandlerAdapter(target));
    }
}
