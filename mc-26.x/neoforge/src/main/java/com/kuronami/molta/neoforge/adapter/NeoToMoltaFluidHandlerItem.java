package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Exposes a NeoForge {@link ResourceHandler} of {@link FluidResource}, backed by
 * an {@link ItemAccess}, as a {@link MoltaFluidHandlerItem}. The container stack
 * is read back from the item access after every mutation.
 */
public class NeoToMoltaFluidHandlerItem extends NeoToMoltaFluidHandler implements MoltaFluidHandlerItem {
    private final ItemAccess itemAccess;

    public NeoToMoltaFluidHandlerItem(ResourceHandler<FluidResource> delegate, ItemAccess itemAccess) {
        super(delegate);
        if (itemAccess == null) {
            throw new IllegalArgumentException("itemAccess must not be null");
        }
        this.itemAccess = itemAccess;
    }

    public ItemAccess getItemAccess() {
        return this.itemAccess;
    }

    @Override
    public ItemStack getContainer() {
        return this.itemAccess.getResource().toStack(this.itemAccess.getAmount());
    }
}
