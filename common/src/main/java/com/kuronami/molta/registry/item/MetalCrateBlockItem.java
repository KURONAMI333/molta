package com.kuronami.molta.registry.item;

import com.kuronami.molta.registry.block.MetalCrateBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * Block item for the metal crates. It never fits inside another container
 * (so crates cannot be nested in a crate or vault) and shows the stored slot
 * usage plus the first few stored stacks as a tooltip.
 */
public class MetalCrateBlockItem extends BlockItem {
    private static final int MAX_SHOWN_STACKS = 5;

    public MetalCrateBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        CustomData data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) {
            return;
        }
        CompoundTag inventory = data.copyTag().getCompound("Inventory");
        if (inventory.isEmpty()) {
            return;
        }
        ListTag items = inventory.getList("Items", Tag.TAG_COMPOUND);
        if (items.isEmpty()) {
            return;
        }
        HolderLookup.Provider registries = context.registries();
        int used = 0;
        List<Component> shown = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompound(i);
            Component name = null;
            int count = 1;
            if (registries != null) {
                ItemStack stored = ItemStack.parseOptional(registries, entry);
                if (!stored.isEmpty()) {
                    name = stored.getHoverName();
                    count = stored.getCount();
                }
            } else {
                ResourceLocation id = ResourceLocation.tryParse(entry.getString("id"));
                if (id != null) {
                    Item item = BuiltInRegistries.ITEM.get(id);
                    if (item != net.minecraft.world.item.Items.AIR) {
                        name = item.getDescription();
                        count = entry.contains("count", Tag.TAG_INT) ? entry.getInt("count") : 1;
                    }
                }
            }
            if (name == null || count <= 0) {
                continue;
            }
            used++;
            if (shown.size() < MAX_SHOWN_STACKS) {
                shown.add(Component.empty().append(name.copy()).append(" x" + count));
            }
        }
        if (used == 0) {
            return;
        }
        int total = this.getBlock() instanceof MetalCrateBlock crate
                ? crate.tier().totalSlots() : used;
        tooltipComponents.add(Component.translatable("tooltip.molta.crate_slots", used, total)
                .withStyle(ChatFormatting.GRAY));
        for (Component line : shown) {
            tooltipComponents.add(line.copy().withStyle(ChatFormatting.GRAY));
        }
        int remaining = used - shown.size();
        if (remaining > 0) {
            tooltipComponents.add(Component.translatable("tooltip.molta.crate_more", remaining)
                    .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        }
    }
}
