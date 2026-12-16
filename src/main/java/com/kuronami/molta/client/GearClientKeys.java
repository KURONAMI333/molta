package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** Key bindings for the steam gear set: a single dash key, clear of vanilla and viewers. */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GearClientKeys {

    public static final KeyMapping STEAM_DASH = new KeyMapping(
            "key.molta.steam_dash", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.molta");

    private GearClientKeys() {
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(STEAM_DASH);
    }
}
