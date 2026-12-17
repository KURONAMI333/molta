package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Marks picked-up Molta machine items that carry stored block-entity contents. */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class StoredContentsTooltip {

    private StoredContentsTooltip() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.has(DataComponents.BLOCK_ENTITY_DATA)
                && Molta.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
            event.getToolTip().add(Component.translatable("tooltip.molta.stored_contents")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
