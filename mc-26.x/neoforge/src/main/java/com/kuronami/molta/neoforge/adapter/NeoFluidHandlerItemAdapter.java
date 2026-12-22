package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.Function;

/**
 * Exposes a fluid-container item as a NeoForge {@link ResourceHandler} of
 * {@link FluidResource}. The Molta handler is created from the current stack of
 * the {@link ItemAccess}; when an operation changes the container, the new item
 * resource is written back through {@link ItemAccess#exchange} inside the
 * caller's transaction so a rollback restores the original item.
 */
public class NeoFluidHandlerItemAdapter implements ResourceHandler<FluidResource> {
    private final ItemAccess itemAccess;
    private final Function<ItemStack, MoltaFluidHandlerItem> factory;

    public NeoFluidHandlerItemAdapter(ItemAccess itemAccess, Function<ItemStack, MoltaFluidHandlerItem> factory) {
        if (itemAccess == null) {
            throw new IllegalArgumentException("itemAccess must not be null");
        }
        if (factory == null) {
            throw new IllegalArgumentException("factory must not be null");
        }
        this.itemAccess = itemAccess;
        this.factory = factory;
    }

    public ItemAccess getItemAccess() {
        return this.itemAccess;
    }

    public MoltaFluidHandlerItem getMoltaItemDelegate() {
        return currentHandler();
    }

    private MoltaFluidHandlerItem currentHandler() {
        return this.factory.apply(this.itemAccess.getResource().toStack(this.itemAccess.getAmount()));
    }

    @Override
    public int size() {
        return currentHandler().getTanks();
    }

    @Override
    public FluidResource getResource(int index) {
        return NeoFluidConverters.toResource(currentHandler().getFluidInTank(index));
    }

    @Override
    public long getAmountAsLong(int index) {
        return currentHandler().getFluidInTank(index).getAmount();
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        return currentHandler().getTankCapacity(index);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return !resource.isEmpty()
                && currentHandler().isFluidValid(index, NeoFluidConverters.toMolta(resource, 1));
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0) {
            return 0;
        }
        MoltaFluidHandlerItem handler = currentHandler();
        int filled = handler.fill(NeoFluidConverters.toMolta(resource, amount),
                MoltaFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) {
            return 0;
        }
        return commitContainer(handler, transaction) ? filled : 0;
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0) {
            return 0;
        }
        MoltaFluidHandlerItem handler = currentHandler();
        MoltaFluidStack drained = handler.drain(NeoFluidConverters.toMolta(resource, amount),
                MoltaFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return 0;
        }
        return commitContainer(handler, transaction) ? drained.getAmount() : 0;
    }

    private boolean commitContainer(MoltaFluidHandlerItem handler, TransactionContext transaction) {
        ItemStack updated = handler.getContainer();
        ItemStack current = this.itemAccess.getResource().toStack(this.itemAccess.getAmount());
        if (ItemStack.matches(updated, current)) {
            return true;
        }
        return this.itemAccess.exchange(ItemResource.of(updated), 1, transaction) > 0;
    }
}
