package com.kuronami.molta.registry.item;

import com.kuronami.molta.registry.block.MetalCrateBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Block item for the metal crates. It never fits inside another container
 * (so crates cannot be nested in a crate or vault) and shows the stored slot
 * usage plus the first few stored stacks as a tooltip.
 */
public class MetalCrateBlockItem extends BlockItem {
    private static final int MAX_SHOWN_STACKS = 5;

    public MetalCrateBlockItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);
        TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) {
            return;
        }
        CompoundTag inventory = data.copyTagWithoutId().getCompoundOrEmpty("Inventory");
        if (inventory.isEmpty()) {
            return;
        }
        ListTag items = inventory.getListOrEmpty("Items");
        if (items.isEmpty()) {
            return;
        }
        HolderLookup.Provider registries = context.registries();
        int used = 0;
        List<Component> shown = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompoundOrEmpty(i);
            Component name = null;
            int count = 1;
            if (registries != null) {
                RegistryOps<net.minecraft.nbt.Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
                ItemStack stored = ItemStack.CODEC.parse(ops, entry).result().orElse(ItemStack.EMPTY);
                if (!stored.isEmpty()) {
                    name = stored.getHoverName();
                    count = stored.getCount();
                }
            } else {
                Identifier id = Identifier.tryParse(entry.getStringOr("id", ""));
                if (id != null) {
                    DefaultedRegistry<Item> itemRegistry = BuiltInRegistries.ITEM;
                    Item item = itemRegistry.getValue(id);
                    if (item != null && item != net.minecraft.world.item.Items.AIR) {
                        ItemStack entryStack = new ItemStack(item);
                        name = item.getName(entryStack);
                        count = entry.getIntOr("count", 1);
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
        tooltipComponents.accept(Component.translatable("tooltip.molta.crate_slots", used, total)
                .withStyle(ChatFormatting.GRAY));
        for (Component line : shown) {
            tooltipComponents.accept(line.copy().withStyle(ChatFormatting.GRAY));
        }
        int remaining = used - shown.size();
        if (remaining > 0) {
            tooltipComponents.accept(Component.translatable("tooltip.molta.crate_more", remaining)
                    .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        }
    }
}
