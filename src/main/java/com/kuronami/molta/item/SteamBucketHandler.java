package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Item capability for the steam bucket: one full 1,000 mB steam tank.
 * Draining the whole bucket (EXECUTE) consumes it: the container becomes an
 * empty bucket and no further fluid can be drawn from this stack.
 */
public final class SteamBucketHandler implements IFluidHandlerItem {
    private ItemStack container;
    private boolean drained;

    public SteamBucketHandler(ItemStack stack) {
        this.container = stack;
    }

    @Override
    public ItemStack getContainer() {
        return container;
    }

    private boolean isFull() {
        return !drained && container.is(ModItems.STEAM_BUCKET.get());
    }

    private FluidStack fullStack() {
        return new FluidStack(ModFluids.STEAM.get(), 1000);
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return tank == 0 && isFull() ? fullStack() : FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return 1000;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0 && isFull() && stack.getFluid() == ModFluids.STEAM.get();
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return 0;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (!isFull() || resource.getFluid() != ModFluids.STEAM.get() || resource.getAmount() < 1000) {
            return FluidStack.EMPTY;
        }
        if (action == FluidAction.EXECUTE) {
            drained = true;
            container = new ItemStack(Items.BUCKET);
        }
        return fullStack();
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (!isFull() || maxDrain < 1000) {
            return FluidStack.EMPTY;
        }
        if (action == FluidAction.EXECUTE) {
            drained = true;
            container = new ItemStack(Items.BUCKET);
        }
        return fullStack();
    }
}
