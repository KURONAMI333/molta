package com.kuronami.molta.neoforge.adapter;

import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;

/** 26.4 shape: Tags.Blocks entries carry both block and item tags. */
public final class MoltaNeoForgeTags {
    private MoltaNeoForgeTags() {
    }

    public static TagKey<Block> commonOresBlockTag() {
        return Tags.BlockItems.ORES.block();
    }
}
