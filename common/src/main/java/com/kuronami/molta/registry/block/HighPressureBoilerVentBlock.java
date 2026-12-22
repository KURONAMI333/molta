package com.kuronami.molta.registry.block;

import com.kuronami.molta.machine.MachineFluidInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

import javax.annotation.Nullable;

/**
 * High-pressure boiler vent cell: proxies the controller's water input and
 * steam output while sitting in the multiblock shell.
 */
public class HighPressureBoilerVentBlock extends Block implements EntityBlock {
    public static final MapCodec<HighPressureBoilerVentBlock> CODEC =
            simpleCodec(HighPressureBoilerVentBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public HighPressureBoilerVentBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<HighPressureBoilerVentBlock> codec() {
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

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HighPressureBoilerVentBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !movedByPiston && !newState.is(state.getBlock())) {
            // Breaking a vent cell breaks the shell: restore every surviving
            // placeholder cell through the controller.
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -4; dy <= 4; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        BlockPos candidate = pos.offset(dx, dy, dz);
                        if (level.isLoaded(candidate)
                                && level.getBlockEntity(candidate) instanceof HighPressureBoilerBlockEntity boiler) {
                            boiler.disassemble();
                            dx = 3;
                            break;
                        }
                    }
                    if (dx > 2) {
                        break;
                    }
                }
                if (dx > 2) {
                    break;
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.HIGH_PRESSURE_BOILER_VENT.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((HighPressureBoilerVentBlockEntity) be).serverTick();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (MachineFluidInteraction.tryInteract(stack, level, pos, player, hand, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }
}
