package com.kuronami.molta.registry;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** 26.1.2/26.2 shape: block sound is a {@link SoundType} instance. */
public final class MoltaBlockSounds {
    private MoltaBlockSounds() {
    }

    public static SoundType metal() {
        return SoundType.METAL;
    }

    public static SoundEvent placeSound(BlockState state, LevelReader level) {
        return state.getSoundType().getPlaceSound();
    }
}
