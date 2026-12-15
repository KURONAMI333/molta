package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.item.DwarvenGreavesItem;
import com.kuronami.molta.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of the steam gear set: key input sends the toggle, dash,
 * buggy horn, boost and drill requests. Only the buggy driver's keys reach
 * the server; the boost state is mirrored onto the driven buggy for local
 * movement prediction and sent again as {@code false} on dismount.
 */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class GearClient {

    private static boolean lastBoostSent;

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
        if (GearClientKeys.BUGGY_HORN.consumeClick()) {
            if (minecraft.player.getVehicle() instanceof SteamBuggyEntity) {
                PacketDistributor.sendToServer(new ModNetworking.BuggyHornPayload());
            }
        }
        if (minecraft.player.getVehicle() instanceof SteamBuggyEntity buggy
                && buggy.getControllingPassenger() == minecraft.player) {
            boolean boosting = GearClientKeys.BUGGY_BOOST.isDown();
            buggy.setBoostInput(boosting);
            if (boosting != lastBoostSent) {
                PacketDistributor.sendToServer(new ModNetworking.BuggyBoostInputPayload(boosting));
                lastBoostSent = boosting;
            }
            if (GearClientKeys.BUGGY_DRILL.consumeClick()) {
                PacketDistributor.sendToServer(new ModNetworking.BuggyToggleDrillPayload());
            }
        } else if (lastBoostSent) {
            PacketDistributor.sendToServer(new ModNetworking.BuggyBoostInputPayload(false));
            lastBoostSent = false;
        }
    }
}
