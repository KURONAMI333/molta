package com.kuronami.molta.client;

import com.kuronami.molta.registry.ModSounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** 26.3 shape: SimpleSoundInstance.forUI has SoundEvent overloads. */
public final class MoltaSounds {
    private MoltaSounds() {
    }

    public static SimpleSoundInstance buttonClick() {
        return SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F);
    }

    public static SimpleSoundInstance valveTurn(float pitch, float volume) {
        return SimpleSoundInstance.forUI(ModSounds.VALVE_TURN.get(), pitch, volume);
    }
}
