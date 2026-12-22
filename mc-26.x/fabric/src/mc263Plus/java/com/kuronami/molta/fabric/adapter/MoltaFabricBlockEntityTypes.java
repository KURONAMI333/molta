package com.kuronami.molta.fabric.adapter;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;
import java.util.function.BiFunction;

/** 26.3+ shape: {@code BlockEntityType}'s constructor is public. */
public final class MoltaFabricBlockEntityTypes {

    private MoltaFabricBlockEntityTypes() {
    }

    public static <T extends BlockEntity> BlockEntityType<T> create(
            BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return new BlockEntityType<>((pos, state) -> factory.apply(pos, state), Set.of(blocks));
    }
}
