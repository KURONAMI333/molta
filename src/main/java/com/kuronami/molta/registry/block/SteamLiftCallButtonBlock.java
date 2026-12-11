package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.blockentity.SteamLiftControllerBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/**
 * Steam lift call button (1x1x1): right-clicking sends this button's Y to
 * the lift controller found on a nearby column (3x3 columns, +/-64 blocks),
 * which drives the cabin to that floor.
 */
public class SteamLiftCallButtonBlock extends Block {
    public static final MapCodec<SteamLiftCallButtonBlock> CODEC = simpleCodec(SteamLiftCallButtonBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final int SCAN_RADIUS = 64;

    public SteamLiftCallButtonBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<SteamLiftCallButtonBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        SteamLiftControllerBlockEntity controller = findController(level, pos);
        if (controller == null) {
            return InteractionResult.PASS;
        }
        controller.requestFloor(pos.getY());
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    /** Nearest lift controller within the 3x3 columns around {@code from}, or null. */
    @Nullable
    public static SteamLiftControllerBlockEntity findController(Level level, BlockPos from) {
        SteamLiftControllerBlockEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -SCAN_RADIUS; dy <= SCAN_RADIUS; dy++) {
                    BlockPos candidate = from.offset(dx, dy, dz);
                    if (!level.isLoaded(candidate)) {
                        continue;
                    }
                    if (!(level.getBlockState(candidate).getBlock()
                            instanceof SteamLiftControllerBlock)) {
                        continue;
                    }
                    BlockEntity be = level.getBlockEntity(candidate);
                    if (be instanceof SteamLiftControllerBlockEntity ctrl) {
                        double dist = candidate.distSqr(from);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = ctrl;
                        }
                    }
                }
            }
        }
        return best;
    }
}
