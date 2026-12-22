package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.BlockItemCache;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidActionResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Forge 1.20.1 implementation of {@link MoltaTransfer}. Wraps Forge
 * capabilities, multi-cell {@link MachinePartBlock} proxies, and fluid
 * utilities behind the loader-neutral boundary.
 */
public final class ForgeMoltaTransfer implements MoltaTransfer {
    public static final ForgeMoltaTransfer INSTANCE = new ForgeMoltaTransfer();

    private ForgeMoltaTransfer() {
    }

    private static @Nullable MoltaFluidHandler wrapFluid(@Nullable IFluidHandler handler) {
        if (handler == null) {
            return null;
        }
        if (handler instanceof ForgeFluidHandlerAdapter adapter) {
            return adapter.getMoltaDelegate();
        }
        return new ForgeToMoltaFluidHandler(handler);
    }

    private static @Nullable MoltaItemHandler wrapItem(@Nullable IItemHandler handler) {
        if (handler == null) {
            return null;
        }
        if (handler instanceof ForgeItemHandlerAdapter adapter) {
            return adapter.getMoltaDelegate();
        }
        return new ForgeToMoltaItemHandler(handler);
    }

    @Override
    public @Nullable MoltaFluidHandler findBlockFluid(Level level, BlockPos pos, @Nullable Direction side) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachinePartBlock) {
            BlockPos masterPos = MachineFootprint.masterPos(pos, state);
            if (!level.isLoaded(masterPos)) {
                return null;
            }
            BlockEntity master = level.getBlockEntity(masterPos);
            return master instanceof IMoltaMachine machine ? machine.externalFluidHandler() : null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return null;
        }
        return wrapFluid(be.getCapability(ForgeCapabilities.FLUID_HANDLER, side).resolve().orElse(null));
    }

    @Override
    public @Nullable MoltaItemHandler findBlockItem(Level level, BlockPos pos, @Nullable Direction side) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachinePartBlock) {
            BlockPos masterPos = MachineFootprint.masterPos(pos, state);
            if (!level.isLoaded(masterPos)) {
                return null;
            }
            BlockEntity master = level.getBlockEntity(masterPos);
            return master instanceof IMoltaMachine machine ? machine.externalItemHandler() : null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return null;
        }
        return wrapItem(be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).resolve().orElse(null));
    }

    @Override
    public @Nullable MoltaFluidHandler findEntityFluid(Entity entity, @Nullable Direction side) {
        if (entity == null) {
            return null;
        }
        return wrapFluid(entity.getCapability(ForgeCapabilities.FLUID_HANDLER, side).resolve().orElse(null));
    }

    @Override
    public @Nullable MoltaFluidHandlerItem findItemFluid(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        IFluidHandlerItem handler = stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve().orElse(null);
        if (handler == null) {
            return null;
        }
        if (handler instanceof ForgeFluidHandlerItemAdapter adapter) {
            return adapter.getMoltaItemDelegate();
        }
        if (handler instanceof ForgeFluidHandlerAdapter adapter
                && adapter.getMoltaDelegate() instanceof MoltaFluidHandlerItem item) {
            return item;
        }
        return new ForgeToMoltaFluidHandlerItem(handler);
    }

    @Override
    public BlockFluidCache createFluidCache(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        BlockPos immutablePos = pos.immutable();
        return new BlockFluidCache() {
            @Override
            public @Nullable MoltaFluidHandler getCapability() {
                return findBlockFluid(level, immutablePos, side);
            }

            @Override
            public ServerLevel level() {
                return level;
            }

            @Override
            public BlockPos pos() {
                return immutablePos;
            }

            @Override
            public @Nullable Object context() {
                return side;
            }
        };
    }

    @Override
    public BlockItemCache createItemCache(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        BlockPos immutablePos = pos.immutable();
        return new BlockItemCache() {
            @Override
            public @Nullable MoltaItemHandler getCapability() {
                return findBlockItem(level, immutablePos, side);
            }

            @Override
            public ServerLevel level() {
                return level;
            }

            @Override
            public BlockPos pos() {
                return immutablePos;
            }

            @Override
            public @Nullable Object context() {
                return side;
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
        return FluidUtil.getFluidContained(stack).map(ForgeFluidConverters::toMolta).orElse(MoltaFluidStack.EMPTY);
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, Level level, BlockPos pos,
            @Nullable Direction face) {
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, face);
    }

    @Override
    public boolean interactWithFluidHandler(Player player, InteractionHand hand, MoltaFluidHandler target) {
        return FluidUtil.interactWithFluidHandler(player, hand, new ForgeFluidHandlerAdapter(target));
    }

    @Override
    public Optional<ItemStack> tryFillContainer(ItemStack container, MoltaFluidHandler source,
            int maxAmount, @Nullable Player player, boolean doFill) {
        if (container == null || container.isEmpty() || source == null) {
            return Optional.empty();
        }
        FluidActionResult result = FluidUtil.tryFillContainer(container, new ForgeFluidHandlerAdapter(source),
                maxAmount, player, doFill);
        return result.isSuccess() ? Optional.of(result.getResult()) : Optional.empty();
    }

    @Override
    public Optional<ItemStack> tryEmptyContainer(ItemStack container, MoltaFluidHandler destination,
            int maxAmount, @Nullable Player player, boolean doDrain) {
        if (container == null || container.isEmpty() || destination == null) {
            return Optional.empty();
        }
        FluidActionResult result = FluidUtil.tryEmptyContainer(container, new ForgeFluidHandlerAdapter(destination),
                maxAmount, player, doDrain);
        return result.isSuccess() ? Optional.of(result.getResult()) : Optional.empty();
    }

    @Override
    public ItemStack getFilledBucket(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return FluidUtil.getFilledBucket(ForgeFluidConverters.toNeo(fluidStack));
    }

    @Override
    public Component getFluidDisplayName(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return Component.empty();
        }
        return ForgeFluidConverters.toNeo(fluidStack).getDisplayName();
    }

    @Override
    public int getFluidTemperature(MoltaFluidStack fluidStack) {
        if (fluidStack == null || fluidStack.isEmpty()) {
            return 300;
        }
        FluidStack forgeStack = ForgeFluidConverters.toNeo(fluidStack);
        return forgeStack.getFluid().getFluidType().getTemperature(forgeStack);
    }
}
