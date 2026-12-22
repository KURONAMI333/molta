package com.kuronami.molta.registry;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** 26.1.2/26.2 shape: block sounds are plain constants. */
public final class MoltaSoundEvents {
    private MoltaSoundEvents() {
    }

    public static SoundEvent copperHit() {
        return SoundEvents.COPPER_HIT;
    }

    public static SoundEvent deepslateBreak() {
        return SoundEvents.DEEPSLATE_BREAK;
    }
}
