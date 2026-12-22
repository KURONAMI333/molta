package com.kuronami.molta.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

/** 26.1.2/26.2 shape: the entity portrait helper lives on InventoryScreen. */
public final class MoltaGui {
    private MoltaGui() {
    }

    public static void extractEntityInInventoryFollowsMouse(GuiGraphicsExtractor graphics,
            int x0, int y0, int x1, int y1, int size, float offsetY,
            float mouseX, float mouseY, LivingEntity entity) {
        InventoryScreen.extractEntityInInventoryFollowsMouse(
                graphics, x0, y0, x1, y1, size, offsetY, mouseX, mouseY, entity);
    }
}
