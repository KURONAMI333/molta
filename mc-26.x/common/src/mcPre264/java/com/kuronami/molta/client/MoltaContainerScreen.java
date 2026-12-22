package com.kuronami.molta.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

/** 26.3 shape: the extract methods and slot access already match what the screens expect. */
public abstract class MoltaContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    protected MoltaContainerScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    protected MoltaContainerScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
    }

    protected void extractSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractSlots(graphics, mouseX, mouseY);
    }

    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    protected @org.jetbrains.annotations.Nullable Slot moltaHoveredSlot(int mouseX, int mouseY) {
        return this.hoveredSlot;
    }

    protected void moltaSlotClicked(int slotId, int button, ContainerInput input) {
        slotClicked(menu.getSlot(slotId), slotId, button, input);
    }
}
