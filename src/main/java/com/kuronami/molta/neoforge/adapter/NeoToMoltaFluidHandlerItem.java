package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Exposes a NeoForge {@link IFluidHandlerItem} as a {@link MoltaFluidHandlerItem}.
 */
public class NeoToMoltaFluidHandlerItem extends NeoToMoltaFluidHandler implements MoltaFluidHandlerItem {
    public NeoToMoltaFluidHandlerItem(IFluidHandlerItem delegate) {
        super(delegate);
    }

    public IFluidHandlerItem getNeoItemDelegate() {
        return (IFluidHandlerItem) this.delegate;
    }

    @Override
    public ItemStack getContainer() {
        return this.getNeoItemDelegate().getContainer();
    }
}
