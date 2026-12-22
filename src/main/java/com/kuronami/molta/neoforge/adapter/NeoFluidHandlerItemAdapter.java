package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Exposes a {@link MoltaFluidHandlerItem} as a NeoForge {@link IFluidHandlerItem}.
 */
public class NeoFluidHandlerItemAdapter extends NeoFluidHandlerAdapter implements IFluidHandlerItem {
    public NeoFluidHandlerItemAdapter(MoltaFluidHandlerItem delegate) {
        super(delegate);
    }

    public MoltaFluidHandlerItem getMoltaItemDelegate() {
        return (MoltaFluidHandlerItem) this.delegate;
    }

    @Override
    public ItemStack getContainer() {
        return this.getMoltaItemDelegate().getContainer();
    }
}
