package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.item.DwarvenGreavesItem;
import com.kuronami.molta.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

/**
 * Client side of the steam gear set: key input sends the toggle/dash
 * requests, and while the goggles are worn the targeted block's name and
 * fluid numbers are shown at the screen edge.
 */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class GearClient {

    private GearClient() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (GearClientKeys.TOGGLE_GOGGLES.consumeClick()) {
            ItemStack head = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
            if (head != null && head.getItem() instanceof DwarvenGogglesItem) {
                PacketDistributor.sendToServer(new ModNetworking.ToggleGogglesPayload());
            }
        }
        if (GearClientKeys.STEAM_DASH.consumeClick()) {
            ItemStack legs = minecraft.player.getItemBySlot(EquipmentSlot.LEGS);
            if (legs != null && legs.getItem() instanceof DwarvenGreavesItem) {
                PacketDistributor.sendToServer(new ModNetworking.SteamDashPayload());
            }
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        ItemStack head = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
        if (head == null || !(head.getItem() instanceof DwarvenGogglesItem)) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        GuiGraphics graphics = event.getGuiGraphics();
        int x = 6;
        int y = graphics.guiHeight() - 28;
        Component name = minecraft.level.getBlockState(pos).getBlock().getName();
        graphics.drawString(minecraft.font, name, x, y, 0xFFFFFF, true);
        BlockEntity be = minecraft.level.getBlockEntity(pos);
        if (be != null) {
            IFluidHandler handler = minecraft.level.getCapability(Capabilities.FluidHandler.BLOCK, pos,
                    minecraft.level.getBlockState(pos), be, null);
            if (handler != null && handler.getTanks() > 0) {
                int amount = handler.getFluidInTank(0).getAmount();
                int capacity = handler.getTankCapacity(0);
                String numbers = String.format(Locale.US, "%,d / %,d mB", amount, capacity);
                graphics.drawString(minecraft.font, Component.literal(numbers), x, y + 10, 0xB8DCE8, true);
            }
        }
    }
}
