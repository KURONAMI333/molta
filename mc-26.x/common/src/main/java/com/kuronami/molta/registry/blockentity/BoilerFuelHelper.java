package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;

/**
 * Shared fuel handling for the four boilers (steam, magma, high-pressure
 * controller, auxiliary burner). Slot 0 of each boiler inventory is the fuel
 * slot; the single-slot {@code containerOutput} inventory collects the empty
 * crafting container left behind when a fuel item is consumed (for example an
 * empty bucket after a lava bucket burns), so slot 0 is never blocked by it.
 */
public final class BoilerFuelHelper {

    private BoilerFuelHelper() {
    }

    /** True when the stack burns in a furnace, including loader-registered fuels from other mods. */
    public static boolean isFuel(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && MoltaPlatform.get().getBurnTime(stack, RecipeType.SMELTING) > 0;
    }

    /**
     * Consumes one fuel item from slot 0 and routes its crafting remainder
     * (if any) into {@code containerOutput}, dropping whatever does not fit
     * above the block. Returns a copy of the consumed fuel stack, or
     * {@link ItemStack#EMPTY} when slot 0 held none.
     */
    public static ItemStack consumeOneFuel(Level level, BlockPos pos, MoltaItemInventory inventory,
            MoltaItemInventory containerOutput) {
        ItemStack fuel = inventory.getStackInSlot(0);
        if (fuel.isEmpty() || !isFuel(fuel)) {
            return ItemStack.EMPTY;
        }
        ItemStack consumed = fuel.copy();
        ItemStack remainder = MoltaPlatform.get().getCraftingRemainingItem(fuel);
        inventory.extractItem(0, 1, false);
        if (!remainder.isEmpty()) {
            routeRemainder(level, pos, containerOutput, remainder);
        }
        return consumed;
    }

    /** Inserts the remainder into the container-output slot; overflow drops as an item entity. */
    public static void routeRemainder(Level level, BlockPos pos, MoltaItemInventory containerOutput,
            ItemStack remainder) {
        ItemStack left = containerOutput.insertItem(0, remainder.copy(), false);
        if (!left.isEmpty() && level != null) {
            ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    left.copy());
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
        }
    }

    /**
     * Two-slot external view: slot 0 accepts fuel only and never yields its
     * contents; slot 1 is the container output (extract-only).
     */
    public static MoltaItemHandler createExternalHandler(MoltaItemInventory inventory,
            MoltaItemInventory containerOutput) {
        return new BoilerItemHandler(inventory, containerOutput);
    }

    private static final class BoilerItemHandler implements MoltaItemHandler {
        private final MoltaItemInventory inventory;
        private final MoltaItemInventory containerOutput;

        private BoilerItemHandler(MoltaItemInventory inventory, MoltaItemInventory containerOutput) {
            this.inventory = inventory;
            this.containerOutput = containerOutput;
        }

        @Override
        public int getSlots() {
            return 2;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot == 0 ? inventory.getStackInSlot(0) : containerOutput.getStackInSlot(0);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot == 0) {
                return inventory.insertItem(0, stack, simulate);
            }
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot == 0) {
                return ItemStack.EMPTY;
            }
            return containerOutput.extractItem(0, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? inventory.getSlotLimit(0) : containerOutput.getSlotLimit(0);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && inventory.isItemValid(0, stack);
        }

        @Override
        public Object captureSnapshot() {
            return MoltaItemSnapshots.capture(inventory, containerOutput);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaItemSnapshots.restore(snapshot, inventory, containerOutput);
        }

        @Override
        public void onFinalCommit() {
            MoltaItemSnapshots.commit(inventory, containerOutput);
        }
    }
}
