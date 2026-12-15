package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** Key bindings for the steam gear set (goggles toggle, greaves dash). */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GearClientKeys {

    public static final KeyMapping TOGGLE_GOGGLES = new KeyMapping(
            "key.molta.toggle_goggles", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.molta");
    public static final KeyMapping STEAM_DASH = new KeyMapping(
            "key.molta.steam_dash", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.molta");
    public static final KeyMapping BUGGY_HORN = new KeyMapping(
            "key.molta.buggy_horn", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.molta");
    public static final KeyMapping BUGGY_BOOST = new KeyMapping(
            "key.molta.buggy_boost", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.molta");
    public static final KeyMapping BUGGY_DRILL = new KeyMapping(
            "key.molta.buggy_drill", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.molta");

    private GearClientKeys() {
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_GOGGLES);
        event.register(STEAM_DASH);
        event.register(BUGGY_HORN);
        event.register(BUGGY_BOOST);
        event.register(BUGGY_DRILL);
    }
}
