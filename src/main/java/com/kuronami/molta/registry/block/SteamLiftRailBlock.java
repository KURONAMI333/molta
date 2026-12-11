package com.kuronami.molta.registry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Steam lift rail (1x1x1): a slim guidance column the cabin travels along.
 * Carries no collision of its own so the cabin and its riders pass freely.
 */
public class SteamLiftRailBlock extends Block {
    public static final MapCodec<SteamLiftRailBlock> CODEC = simpleCodec(SteamLiftRailBlock::new);
    public static final VoxelShape SHAPE = Shapes.box(6.0 / 16.0, 0.0, 6.0 / 16.0,
            10.0 / 16.0, 1.0, 10.0 / 16.0);

    public SteamLiftRailBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<SteamLiftRailBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return Shapes.empty();
    }
}
