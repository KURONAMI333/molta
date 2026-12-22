package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

/**
 * Exposes a {@link MoltaFluidHandlerItem} as a NeoForge {@link IFluidHandlerItem}.
 */
public class ForgeFluidHandlerItemAdapter extends ForgeFluidHandlerAdapter implements IFluidHandlerItem {
    public ForgeFluidHandlerItemAdapter(MoltaFluidHandlerItem delegate) {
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
