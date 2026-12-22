package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;

/**
 * Item capability for the steam bucket: one full 1,000 mB steam tank.
 * Draining the whole bucket (EXECUTE) consumes it: the container becomes an
 * empty bucket and no further fluid can be drawn from this stack.
 */
public final class SteamBucketHandler implements MoltaFluidHandlerItem {
    private ItemStack container;
    private boolean drained;
    private final java.util.function.Supplier<? extends net.minecraft.world.level.material.Fluid> fluidSupplier;
    private final net.minecraft.world.item.Item expectedItem;

    public SteamBucketHandler(ItemStack stack) {
        this(stack, ModFluids.STEAM, ModItems.STEAM_BUCKET.get());
    }

    public SteamBucketHandler(ItemStack stack,
            java.util.function.Supplier<? extends net.minecraft.world.level.material.Fluid> fluidSupplier,
            net.minecraft.world.item.Item expectedItem) {
        this.container = stack;
        this.fluidSupplier = fluidSupplier;
        this.expectedItem = expectedItem;
    }

    @Override
    public ItemStack getContainer() {
        return container;
    }

    private boolean isFull() {
        return !drained && container.is(expectedItem);
    }

    private MoltaFluidStack fullStack() {
        return new MoltaFluidStack(fluidSupplier.get(), 1000);
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public MoltaFluidStack getFluidInTank(int tank) {
        return tank == 0 && isFull() ? fullStack() : MoltaFluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return 1000;
    }

    @Override
    public boolean isFluidValid(int tank, MoltaFluidStack stack) {
        return tank == 0 && isFull() && stack.getFluid() == fluidSupplier.get();
    }

    @Override
    public int fill(MoltaFluidStack resource, FluidAction action) {
        return 0;
    }

    @Override
    public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
        if (!isFull() || resource.getFluid() != fluidSupplier.get() || resource.getAmount() < 1000) {
            return MoltaFluidStack.EMPTY;
        }
        if (action == FluidAction.EXECUTE) {
            drained = true;
            container = new ItemStack(Items.BUCKET);
        }
        return fullStack();
    }

    @Override
    public MoltaFluidStack drain(int maxDrain, FluidAction action) {
        if (!isFull() || maxDrain < 1000) {
            return MoltaFluidStack.EMPTY;
        }
        if (action == FluidAction.EXECUTE) {
            drained = true;
            container = new ItemStack(Items.BUCKET);
        }
        return fullStack();
    }

    private record BucketSnapshot(ItemStack container, boolean drained) {
    }

    @Override
    public Object captureSnapshot() {
        return new BucketSnapshot(container.copy(), drained);
    }

    @Override
    public void restoreSnapshot(Object snapshot) {
        if (snapshot instanceof BucketSnapshot snap) {
            this.container = snap.container().copy();
            this.drained = snap.drained();
        }
    }
}
