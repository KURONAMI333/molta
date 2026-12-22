package com.kuronami.molta.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.world.entity.Entity;

/** 26.4 shape: the entity portrait helper moved to EntityPortraitWidget. */
public final class MoltaGui {
    private MoltaGui() {
    }

    public static void extractEntityInInventoryFollowsMouse(GuiGraphicsExtractor graphics,
            int x0, int y0, int x1, int y1, int size, float offsetY,
            float mouseX, float mouseY, Entity entity) {
        EntityPortraitWidget.extractEntityInInventoryFollowsMouse(
                graphics, x0, y0, x1, y1, (float) size, offsetY, entity);
    }
}
