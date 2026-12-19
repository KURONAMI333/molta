package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class SteamCrafterScreen extends AbstractSteamMachineScreen<SteamCrafterMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_crafter_gui.png");
    private static final int MACHINE_HEIGHT = 105;
    private static final int STEAM_X = 10;
    private static final int STEAM_Y = 18;
    private static final int STEAM_U = 176;
    private static final int ARROW_X = 86;
    private static final int ARROW_Y = 37;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;
    private static final int LOCK_X = 90;
    private static final int LOCK_Y = 18;
    private static final int LOCK_SIZE = 14;

    private boolean ghostDragging;
    private int ghostDragButton;
    private int lastGhostDragSlot = -1;

    public SteamCrafterScreen(SteamCrafterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageHeight = 196;
        this.inventoryLabelY = 105;
    }

    @Override
    protected ResourceLocation guiTexture() {
        return TEXTURE;
    }

    @Override
    protected int steamBarX() {
        return STEAM_X;
    }

    @Override
    protected int steamBarY() {
        return STEAM_Y;
    }

    @Override
    protected int steamBarU() {
        return STEAM_U;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        IntSplitContainerData data = menu.data();
        if (data != null && data.value(4) > 0) {
            return data.value(4);
        }
        return AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB;
    }

    private ItemStack currentPreview() {
        return minecraft != null && minecraft.level != null
                ? menu.getPreviewStack(minecraft.level)
                : ItemStack.EMPTY;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        guiGraphics.blit(guiTexture(), leftPos, topPos, 0, 0, imageWidth, MACHINE_HEIGHT, 256, 256);
        guiGraphics.blit(VANILLA_INVENTORY, leftPos, topPos + MACHINE_HEIGHT, 0, 131,
                imageWidth, imageHeight - MACHINE_HEIGHT, 256, 256);
        boolean locked = menu.isPatternLocked();
        if (locked) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    int sx = leftPos + SteamCrafterMenu.PATTERN_ORIGIN_X + col * 18;
                    int sy = topPos + SteamCrafterMenu.PATTERN_ORIGIN_Y + row * 18;
                    guiGraphics.fill(sx, sy, sx + 16, sy + 16, 0x2678A8D8);
                }
            }
        }
        ItemStack outputStack = menu.slots.get(SteamCrafterMenu.OUTPUT_MENU_SLOT).getItem();
        ItemStack preview = outputStack.isEmpty() ? currentPreview() : ItemStack.EMPTY;
        if (!preview.isEmpty()) {
            int ox = leftPos + SteamCrafterMenu.OUTPUT_X;
            int oy = topPos + SteamCrafterMenu.OUTPUT_Y;
            guiGraphics.fill(ox, oy, ox + 16, oy + 16, 0x20E8B54A);
        }
        IntSplitContainerData data = menu.data();
        int steam = 0;
        if (data != null) {
            steam = data.value(0);
            int progress = data.value(1);
            int effectiveTicks = data.value(2);
            int capacity = Math.max(1, data.value(4) > 0
                    ? data.value(4)
                    : AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            int pressureMbar = data.value(5);
            boolean superheated = data.value(6) != 0;
            SteamCrafterBlockEntity machine = menu.machine();
            if (machine != null) {
                machine.setClientSyncedTelemetry(pressureMbar, superheated);
            }
            renderSteamBar(guiGraphics, mouseX, mouseY, steam, capacity);
            drawArrow(guiGraphics, progress, effectiveTicks);
        } else {
            drawArrow(guiGraphics, 0, 0);
        }
        drawLockButton(guiGraphics, locked, mouseX, mouseY);
        renderPressureReadout(guiGraphics, menu.machine(), steam, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (menu.isPatternLocked()) {
            for (int i = 0; i < SteamCrafterMenu.GHOST_SLOTS; i++) {
                Slot slot = menu.slots.get(i);
                if (slot.hasItem()) {
                    guiGraphics.pose().pushPose();
                    guiGraphics.pose().translate(0.0F, 0.0F, 260.0F);
                    guiGraphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x5514181E);
                    guiGraphics.pose().popPose();
                }
            }
        }
        ItemStack outputStack = menu.slots.get(SteamCrafterMenu.OUTPUT_MENU_SLOT).getItem();
        if (outputStack.isEmpty()) {
            ItemStack preview = currentPreview();
            if (!preview.isEmpty()) {
                int ox = SteamCrafterMenu.OUTPUT_X;
                int oy = SteamCrafterMenu.OUTPUT_Y;
                guiGraphics.renderItem(preview, ox, oy);
                guiGraphics.renderItemDecorations(font, preview, ox, oy);
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(0.0F, 0.0F, 260.0F);
                guiGraphics.fill(ox, oy, ox + 16, oy + 16, 0x8814181E);
                guiGraphics.pose().popPose();
            }
        }
        super.renderLabels(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderTooltip(guiGraphics, mouseX, mouseY);
        if (menu.getCarried().isEmpty()
                && menu.slots.get(SteamCrafterMenu.OUTPUT_MENU_SLOT).getItem().isEmpty()) {
            int ox = leftPos + SteamCrafterMenu.OUTPUT_X;
            int oy = topPos + SteamCrafterMenu.OUTPUT_Y;
            if (mouseX >= ox && mouseX < ox + 16 && mouseY >= oy && mouseY < oy + 16) {
                ItemStack preview = currentPreview();
                if (!preview.isEmpty()) {
                    guiGraphics.renderTooltip(font, preview, mouseX, mouseY);
                }
            }
        }
    }

    private void drawArrow(GuiGraphics guiGraphics, int progress, int effectiveTicks) {
        RenderSystem.enableBlend();
        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 0.22F);
        guiGraphics.blit(guiTexture(), leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                ARROW_W, ARROW_H, 256, 256);
        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        if (progress <= 0 || effectiveTicks <= 0) {
            return;
        }
        int width = Math.max(0, Math.min(ARROW_W,
                Math.round(ARROW_W * (progress / (float) effectiveTicks))));
        if (width <= 0) {
            return;
        }
        guiGraphics.blit(guiTexture(), leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                width, ARROW_H, 256, 256);
    }

    private void drawLockButton(GuiGraphics guiGraphics, boolean locked, int mouseX, int mouseY) {
        int x = leftPos + LOCK_X;
        int y = topPos + LOCK_Y;
        boolean hovered = mouseX >= x && mouseX < x + LOCK_SIZE && mouseY >= y && mouseY < y + LOCK_SIZE;
        int rim = locked
                ? (hovered ? 0xFFF3C665 : 0xFFD8A03C)
                : (hovered ? 0xFFD8A03C : 0xFF6E6250);
        int bg = locked ? 0xFF362714 : 0xFF1B1610;
        guiGraphics.fill(x, y, x + LOCK_SIZE, y + LOCK_SIZE, 0xFF2B2118);
        guiGraphics.fill(x + 1, y + 1, x + LOCK_SIZE - 1, y + LOCK_SIZE - 1, rim);
        guiGraphics.fill(x + 2, y + 2, x + LOCK_SIZE - 2, y + LOCK_SIZE - 2, bg);

        int shackleColor = locked ? 0xFFE8DFC8 : 0xFF9A9A9A;
        int bodyColor = locked ? 0xFFE8B54A : 0xFF8C8C8C;
        int keyholeColor = 0xFF2B2118;

        // 8x9 padlock centered inside 14x14 (3px left/right padding, 2px top / 3px bottom)
        if (locked) {
            guiGraphics.fill(x + 5, y + 2, x + 9, y + 3, shackleColor);
            guiGraphics.fill(x + 4, y + 3, x + 5, y + 6, shackleColor);
            guiGraphics.fill(x + 9, y + 3, x + 10, y + 6, shackleColor);
        } else {
            guiGraphics.fill(x + 3, y + 2, x + 7, y + 3, shackleColor);
            guiGraphics.fill(x + 2, y + 3, x + 3, y + 5, shackleColor);
            guiGraphics.fill(x + 7, y + 3, x + 8, y + 6, shackleColor);
        }
        guiGraphics.fill(x + 4, y + 6, x + 10, y + 11, bodyColor);
        guiGraphics.fill(x + 6, y + 7, x + 8, y + 10, keyholeColor);
    }

    private Slot findGridSlot(double mouseX, double mouseY) {
        for (int i = 0; i < SteamCrafterMenu.GHOST_SLOTS; i++) {
            Slot slot = menu.slots.get(i);
            if (isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
                return slot;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int lx = leftPos + LOCK_X;
        int ly = topPos + LOCK_Y;
        if (button == 0 && mouseX >= lx && mouseX < lx + LOCK_SIZE && mouseY >= ly && mouseY < ly + LOCK_SIZE) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                        SteamCrafterMenu.BUTTON_TOGGLE_LOCK);
                playToggleClick();
            }
            return true;
        }
        if (menu.isPatternLocked() && (button == 0 || button == 1)) {
            Slot slot = findGridSlot(mouseX, mouseY);
            if (slot != null) {
                ghostDragging = true;
                ghostDragButton = button;
                lastGhostDragSlot = slot.index;
                slotClicked(slot, slot.index, button, ClickType.PICKUP);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (ghostDragging) {
            Slot slot = findGridSlot(mouseX, mouseY);
            if (slot != null && slot.index != lastGhostDragSlot) {
                lastGhostDragSlot = slot.index;
                slotClicked(slot, slot.index, ghostDragButton, ClickType.PICKUP);
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (ghostDragging) {
            ghostDragging = false;
            lastGhostDragSlot = -1;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
