package com.kuronami.molta.registry;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;

/** 26.4 shape: block sound is a data-driven {@link BlockSoundSet} key. */
public final class MoltaBlockSounds {
    private MoltaBlockSounds() {
    }

    public static ResourceKey<BlockSoundSet> metal() {
        return BlockSoundSets.METAL;
    }

    public static SoundEvent placeSound(BlockState state, LevelReader level) {
        return state.getSounds(level).placeSound().map(Holder::value).orElse(null);
    }
}
