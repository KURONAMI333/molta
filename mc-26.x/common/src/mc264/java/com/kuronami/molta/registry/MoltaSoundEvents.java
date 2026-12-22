package com.kuronami.molta.registry;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** 26.4 shape: block sounds come from the data-driven block sound collections. */
public final class MoltaSoundEvents {
    private MoltaSoundEvents() {
    }

    public static SoundEvent copperHit() {
        return SoundEvents.COPPER.hitSound().map(Holder::value).orElse(SoundEvents.ANVIL_LAND);
    }

    public static SoundEvent deepslateBreak() {
        return SoundEvents.DEEPSLATE.breakSound().map(Holder::value).orElse(SoundEvents.ANVIL_LAND);
    }
}
