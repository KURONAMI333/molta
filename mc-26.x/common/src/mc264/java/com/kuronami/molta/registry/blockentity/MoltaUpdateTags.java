package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueOutput;

/** 26.4 shape: saveCustomOnly takes a HolderGetter.Provider. */
public final class MoltaUpdateTags {
    private MoltaUpdateTags() {
    }

    public static CompoundTag saveCustomOnly(BlockEntity blockEntity, HolderGetter.Provider registries) {
        return blockEntity.saveCustomOnly(registries);
    }

    public static TagValueOutput createOutput(ProblemReporter reporter, HolderGetter.Provider registries) {
        return TagValueOutput.createWithContext(reporter, registries);
    }
}
