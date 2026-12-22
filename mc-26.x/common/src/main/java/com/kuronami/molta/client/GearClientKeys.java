package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

/** Key bindings for the steam gear set: a single dash key, clear of vanilla and viewers. */
public final class GearClientKeys {

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(Molta.MODID, "main"));

    public static final KeyMapping STEAM_DASH = new KeyMapping(
            "key.molta.steam_dash", MoltaClientCompat.keyboardType(), InputConstants.KEY_X, CATEGORY);

    private GearClientKeys() {
    }

    public static void registerKeys(Consumer<KeyMapping> registrar) {
        registrar.accept(STEAM_DASH);
    }
}
