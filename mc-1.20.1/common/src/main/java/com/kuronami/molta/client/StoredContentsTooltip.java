package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Marks picked-up Molta machine items that carry stored block-entity contents. */
public final class StoredContentsTooltip {

    private StoredContentsTooltip() {
    }

    public static void onItemTooltip(ItemStack stack, List<Component> tooltip) {
        if (MoltaItemData.getBlockEntityData(stack) != null
                && Molta.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
            tooltip.add(Component.translatable("tooltip.molta.stored_contents")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
