package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.AuxiliaryBurnerMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class AuxiliaryBurnerScreen extends AbstractSteamMachineScreen<AuxiliaryBurnerMenu> {
    private static final ResourceLocation TEXTURE_AUX =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/auxiliary_burner_gui.png");
    private static final int FLAME_X = 81;
    private static final int FLAME_Y = 28;
    private static final int FLAME_U = 176;
    private static final int FLAME_V = 52;
    private static final int FLAME_SIZE = 14;

    public AuxiliaryBurnerScreen(AuxiliaryBurnerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guiTexture() {
        return TEXTURE_AUX;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return 1;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        IntSplitContainerData data = menu.data();
        if (data == null) {
            return;
        }
        // Container-output slot frame reuses the fuel-slot frame sprite.
        guiGraphics.blit(TEXTURE_AUX, leftPos + AuxiliaryBurnerMenu.SLOT_OUTPUT_X - 1,
                topPos + AuxiliaryBurnerMenu.SLOT_OUTPUT_Y - 1,
                AuxiliaryBurnerMenu.SLOT_X - 1, AuxiliaryBurnerMenu.SLOT_Y - 1, 18, 18, 256, 256);
        int burn = data.value(0);
        int duration = data.value(1);
        if (burn <= 0 || duration <= 0) {
            return;
        }
        int lit = Math.max(0, Math.min(FLAME_SIZE, Math.round(FLAME_SIZE * (burn / (float) duration))));
        if (lit <= 0) {
            return;
        }
        guiGraphics.blit(TEXTURE_AUX, leftPos + FLAME_X, topPos + FLAME_Y + FLAME_SIZE - lit,
                FLAME_U, FLAME_V + FLAME_SIZE - lit, FLAME_SIZE, lit, 256, 256);
    }
}
