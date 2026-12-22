package com.kuronami.molta.transfer;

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
import org.jetbrains.annotations.Nullable;

/**
 * Loader-neutral boundary for external capability lookups, caches and fluid/item
 * transfer helpers. Implementations wrap the concrete loader APIs.
 */
public interface MoltaTransfer {
    @Nullable
    MoltaFluidHandler findBlockFluid(Level level, BlockPos pos, @Nullable Direction side);

    @Nullable
    MoltaItemHandler findBlockItem(Level level, BlockPos pos, @Nullable Direction side);

    @Nullable
    MoltaFluidHandler findEntityFluid(Entity entity, @Nullable Direction side);

    @Nullable
    MoltaFluidHandlerItem findItemFluid(ItemStack stack);

    BlockFluidCache createFluidCache(ServerLevel level, BlockPos pos, @Nullable Direction side);

    BlockItemCache createItemCache(ServerLevel level, BlockPos pos, @Nullable Direction side);

    boolean hasFluidHandler(ItemStack stack);

    MoltaFluidStack getFluidContained(ItemStack stack);

    boolean interactWithFluidHandler(Player player, InteractionHand hand, Level level, BlockPos pos, @Nullable Direction face);

    boolean interactWithFluidHandler(Player player, InteractionHand hand, MoltaFluidHandler target);

    /**
     * Attempts to fill an item container from {@code source}. Returns the
     * resulting item stack on success, or {@link Optional#empty()} if no fluid
     * could be transferred.
     */
    Optional<ItemStack> tryFillContainer(ItemStack container, MoltaFluidHandler source,
            int maxAmount, @Nullable Player player, boolean doFill);

    /**
     * Attempts to empty an item container into {@code destination}. Returns the
     * resulting item stack on success, or {@link Optional#empty()} if no fluid
     * could be transferred.
     */
    Optional<ItemStack> tryEmptyContainer(ItemStack container, MoltaFluidHandler destination,
            int maxAmount, @Nullable Player player, boolean doDrain);

    /**
     * Returns a filled bucket stack representing {@code fluidStack}, or
     * {@link ItemStack#EMPTY} if no bucket form exists.
     */
    ItemStack getFilledBucket(MoltaFluidStack fluidStack);

    /**
     * Returns the display name for {@code fluidStack} using the loader's fluid
     * attributes (or a vanilla translation fallback).
     */
    Component getFluidDisplayName(MoltaFluidStack fluidStack);

    /**
     * Returns the temperature of {@code fluidStack} in Kelvin (room temperature
     * is 300 K, lava is 1300 K).
     */
    int getFluidTemperature(MoltaFluidStack fluidStack);

    /**
     * Inserts a stack into an item handler, filling existing matching stacks
     * first and then empty slots.
     */
    static ItemStack insertItemStacked(MoltaItemHandler dest, ItemStack stack, boolean simulate) {
        if (dest == null || stack.isEmpty()) {
            return stack;
        }
        if (!stack.isStackable()) {
            return insertItem(dest, stack, simulate);
        }
        int slots = dest.getSlots();
        for (int i = 0; i < slots; i++) {
            ItemStack existing = dest.getStackInSlot(i);
            if (canItemStacksStack(existing, stack)) {
                stack = dest.insertItem(i, stack, simulate);
                if (stack.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }
        }
        if (!stack.isEmpty()) {
            for (int i = 0; i < slots; i++) {
                if (dest.getStackInSlot(i).isEmpty()) {
                    stack = dest.insertItem(i, stack, simulate);
                    if (stack.isEmpty()) {
                        return ItemStack.EMPTY;
                    }
                }
            }
        }
        return stack;
    }

    static ItemStack insertItem(MoltaItemHandler dest, ItemStack stack, boolean simulate) {
        if (dest == null || stack.isEmpty()) {
            return stack;
        }
        for (int i = 0; i < dest.getSlots(); i++) {
            stack = dest.insertItem(i, stack, simulate);
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }
        }
        return stack;
    }

    static boolean canItemStacksStack(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        return ItemStack.isSameItemSameComponents(a, b);
    }

    @Nullable
    static MoltaTransfer get() {
        return ServiceHolder.INSTANCE;
    }

    static void init(MoltaTransfer transfer) {
        if (transfer == null) {
            throw new IllegalArgumentException("MoltaTransfer implementation must not be null");
        }
        ServiceHolder.INSTANCE = transfer;
    }

    final class ServiceHolder {
        private static volatile MoltaTransfer INSTANCE;

        private ServiceHolder() {
        }
    }
}
