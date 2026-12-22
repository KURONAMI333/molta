package com.kuronami.molta.client;

import com.kuronami.molta.registry.ModSounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;

/** 26.4 shape: SimpleSoundInstance.forUI only accepts holders. */
public final class MoltaSounds {
    private MoltaSounds() {
    }

    public static SimpleSoundInstance buttonClick() {
        return SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 0.25F);
    }

    public static SimpleSoundInstance valveTurn(float pitch, float volume) {
        return SimpleSoundInstance.forUI(Holder.direct(ModSounds.VALVE_TURN.get()), pitch, volume);
    }
}
