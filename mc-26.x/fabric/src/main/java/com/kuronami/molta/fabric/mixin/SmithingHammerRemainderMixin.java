package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.item.SmithingHammerItem;
import net.fabricmc.fabric.api.item.v1.FabricItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Implements {@link FabricItem#getCraftingRemainder} on
 * {@link SmithingHammerItem} so crafting recipes retain the smithing hammer
 * on Fabric (mirrors NeoForge's {@code IItemExtension#getCraftingRemainingItem}).
 */
@Mixin(SmithingHammerItem.class)
public abstract class SmithingHammerRemainderMixin implements FabricItem {

    @Override
    public ItemStackTemplate getCraftingRemainder(ItemStack stack) {
        return ItemStackTemplate.fromNonEmptyStack(stack.copy());
    }
}
