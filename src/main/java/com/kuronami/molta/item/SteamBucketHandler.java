package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModFluids;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Item capability for the steam bucket: one full 1,000 mB steam tank.
 * The bucket is always full, so fill() accepts nothing and drain() hands
 * out the whole bucket of steam.
 */
public final class SteamBucketHandler implements IFluidHandlerItem {
    private final ItemStack stack;

    public SteamBucketHandler(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    public ItemStack getContainer() {
        return stack;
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
        return tank == 0 ? fullStack() : FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return 1000;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0 && stack.getFluid() == ModFluids.STEAM.get();
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return 0;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.getFluid() == ModFluids.STEAM.get() && resource.getAmount() >= 1000) {
            return fullStack();
        }
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return maxDrain >= 1000 ? fullStack() : FluidStack.EMPTY;
    }
}
