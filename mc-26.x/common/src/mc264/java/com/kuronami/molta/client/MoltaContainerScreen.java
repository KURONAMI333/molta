package com.kuronami.molta.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * 26.4 bridge: vanilla's extract methods lost the mouse and partial-tick arguments,
 * and slots became widgets. The mod's screens keep the 26.3 method shapes as
 * overloads; this class forwards the one-argument vanilla calls into them.
 */
public abstract class MoltaContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    protected MoltaContainerScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    protected MoltaContainerScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        extractBackground(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }

    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        extractLabels(graphics, graphics.mouseX(), graphics.mouseY());
    }

    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics);
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor graphics) {
        extractSlots(graphics, graphics.mouseX(), graphics.mouseY());
    }

    protected void extractSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractSlots(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        extractRenderState(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
        extractTooltip(graphics, graphics.mouseX(), graphics.mouseY());
    }

    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics);
    }

    /** 26.3 hook with no 26.4 vanilla counterpart; tooltips queued here are drawn deferred. */
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    /** The slot under the pointer; slots are widgets from 26.4, so it is resolved by position. */
    protected @Nullable Slot moltaHoveredSlot(int mouseX, int mouseY) {
        for (var child : this.children()) {
            if (child instanceof SlotGroup group) {
                for (SlotWidget widget : group.children()) {
                    if (widget.isMouseOver(mouseX, mouseY)) {
                        return widget.slot();
                    }
                }
            }
        }
        return null;
    }

    /** 26.3 slotClicked(Slot, ...) shape, resolving the slot widget from the slot id. */
    protected void moltaSlotClicked(int slotId, int button, ContainerInput input) {
        SlotWidget target = null;
        for (var child : this.children()) {
            if (child instanceof SlotGroup group) {
                for (SlotWidget widget : group.children()) {
                    if (widget.slot().index == slotId) {
                        target = widget;
                        break;
                    }
                }
            }
        }
        slotClicked(target, slotId, button, input);
    }
}
