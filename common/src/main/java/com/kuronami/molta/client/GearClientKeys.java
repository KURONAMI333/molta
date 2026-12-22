package com.kuronami.molta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Key bindings for the steam gear set: a single dash key, clear of vanilla and viewers. */
public final class GearClientKeys {

    public static final KeyMapping STEAM_DASH = new KeyMapping(
            "key.molta.steam_dash", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.molta");

    private GearClientKeys() {
    }

    public static void registerKeys(Consumer<KeyMapping> registrar) {
        registrar.accept(STEAM_DASH);
    }
}
