package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

/**
 * Exposes a NeoForge {@link IFluidHandlerItem} as a {@link MoltaFluidHandlerItem}.
 */
public class ForgeToMoltaFluidHandlerItem extends ForgeToMoltaFluidHandler implements MoltaFluidHandlerItem {
    public ForgeToMoltaFluidHandlerItem(IFluidHandlerItem delegate) {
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
