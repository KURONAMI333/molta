package com.kuronami.molta.neoforge.adapter;

import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;

/** 26.3 shape: the common ore tag is already a block tag. */
public final class MoltaNeoForgeTags {
    private MoltaNeoForgeTags() {
    }

    public static TagKey<Block> commonOresBlockTag() {
        return Tags.Blocks.ORES;
    }
}
