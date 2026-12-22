package com.kuronami.molta.forge.mixin;

import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.registry.item.MetalCrateBlockItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Prevents non-empty metal crates from stacking on Forge 1.20.1 by overriding
 * {@code IForgeItem#getMaxStackSize(ItemStack)}.
 */
@Mixin(value = MetalCrateBlockItem.class, remap = false)
public abstract class ForgeMetalCrateStackMixin {

    @SuppressWarnings("deprecation")
    public int getMaxStackSize(ItemStack stack) {
        if (MoltaItemData.getBlockEntityData(stack) != null) {
            return 1;
        }
        return ((BlockItem) (Object) this).getMaxStackSize();
    }
}
