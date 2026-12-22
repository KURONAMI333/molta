package com.kuronami.molta.fabric.adapter;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BiFunction;

/** 26.1.2/26.2 shape: {@code BlockEntityType}'s constructor is private, so use the Fabric builder. */
public final class MoltaFabricBlockEntityTypes {

    private MoltaFabricBlockEntityTypes() {
    }

    public static <T extends BlockEntity> BlockEntityType<T> create(
            BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return FabricBlockEntityTypeBuilder.create(
                (pos, state) -> factory.apply(pos, state), blocks).build();
    }
}
