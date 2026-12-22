package com.kuronami.molta.neoforge.mixin;

import com.kuronami.molta.item.SmithingHammerItem;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Keeps the smithing hammer in the crafting grid on NeoForge 26.x, where the
 * item-sensitive hook is {@link IItemExtension#getCraftingRemainder(ItemInstance)}.
 */
@Mixin(SmithingHammerItem.class)
public abstract class NeoSmithingHammerRemainderMixin implements IItemExtension {

    @Override
    public ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
        if (instance instanceof ItemStackTemplate template) {
            return template;
        }
        if (instance instanceof ItemStack stack) {
            return ItemStackTemplate.fromNonEmptyStack(stack.copy());
        }
        return new ItemStackTemplate(instance.typeHolder().value(), instance.count());
    }
}
