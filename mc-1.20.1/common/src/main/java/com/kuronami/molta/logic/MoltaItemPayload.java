package com.kuronami.molta.logic;

import com.kuronami.molta.registry.bridge.MoltaComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * Direct access to the arbitrary per-stack payload stored under the item's
 * custom data tag key on 1.20.1. Mirrors the item data helper without
 * depending on 1.21 data components.
 */
public final class MoltaItemPayload {

    private MoltaItemPayload() {
    }

    /** Returns the payload stored on an item, or null when absent. */
    @Nullable
    public static CompoundTag get(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.getTagElement(MoltaComponents.CUSTOM_DATA);
    }

    /** Stores or clears the payload on an item. */
    public static void set(ItemStack stack, @Nullable CompoundTag data) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (data == null || data.isEmpty()) {
            CompoundTag tag = stack.getTag();
            if (tag != null) {
                tag.remove(MoltaComponents.CUSTOM_DATA);
                if (tag.isEmpty()) {
                    stack.setTag(null);
                }
            }
        } else {
            stack.getOrCreateTag().put(MoltaComponents.CUSTOM_DATA, data.copy());
        }
    }
}
