package com.kuronami.molta.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * Fluid handler backed by an item container (buckets, tanks in items, ...).
 */
public interface MoltaFluidHandlerItem extends MoltaFluidHandler {
    ItemStack getContainer();
}
