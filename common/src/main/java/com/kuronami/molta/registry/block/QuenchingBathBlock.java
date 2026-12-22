package com.kuronami.molta.registry.block;

import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.machine.MachineFluidInteraction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Quenching bath controller (2x1x1): the block at local (0,0,0) owns the block
 * entity; the cell to its right (1,0,0) is a {@link MachinePartBlock} proxy.
 */
public class QuenchingBathBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<QuenchingBathBlock> CODEC = simpleCodec(QuenchingBathBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final MachineFootprint FOOTPRINT = MachineFootprint.box(0, 1, 0, 0, 0, 0);

    public QuenchingBathBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<QuenchingBathBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("quenching_bath", state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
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
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        if (!FOOTPRINT.canPlace(ctx.getLevel(), ctx.getClickedPos(), facing, ctx)) {
            MachinePlacementSupport.notifyBlocked(ctx.getLevel(), ctx.getPlayer());
            return null;
        }
        return this.defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        Direction facing = state.getValue(FACING);
        if (!FOOTPRINT.placeParts(level, pos, facing, ModBlocks.MACHINE_PART.get())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            MachinePlacementSupport.notifyBlocked(level, placer instanceof Player player ? player : null);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof QuenchingBathBlockEntity bath) {
            bath.openMenu(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return InteractionResult.PASS;
        }
        Direction oldFacing = state.getValue(FACING);
        Direction newFacing = oldFacing.getClockWise();
        BlockState rotated = state.setValue(FACING, newFacing);
        boolean ok = FOOTPRINT.tryRotate(level, pos, oldFacing, rotated, newFacing, ModBlocks.MACHINE_PART.get());
        return ok ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !MachineFootprint.isCascadeSuppressed() && !newState.is(state.getBlock())) {
            if (!HammerPickupHelper.isSuppressingDrop(pos)
                    && level.getBlockEntity(pos) instanceof QuenchingBathBlockEntity bath) {
                bath.dropMachineContents(level, pos);
            }
            FOOTPRINT.removeParts(level, pos, state.getValue(FACING), ModBlocks.MACHINE_PART.get());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QuenchingBathBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.QUENCHING_BATH.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((QuenchingBathBlockEntity) be).serverTick();
    }

    /** The machine interface view of a quenching bath at {@code pos}, if present. */
    public static IMoltaMachine machineAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IMoltaMachine machine ? machine : null;
    }

    /** Shared in-world tempering interaction used by both the controller and its proxy cell. */
    @Nullable
    public static ItemInteractionResult tryTemperInteraction(ItemStack stack, Level level, BlockPos masterPos,
            Player player) {
        if (!player.isShiftKeyDown()
                && !stack.isEmpty()
                && !(stack.getItem() instanceof SmithingHammerItem)
                && !MoltaTransfer.get().hasFluidHandler(stack.copyWithCount(1))
                && level.getBlockEntity(masterPos) instanceof QuenchingBathBlockEntity bath
                && bath.canTemperInWorld(stack)) {
            if (level instanceof ServerLevel serverLevel) {
                if (bath.tryTemperInWorld(serverLevel, player, stack)) {
                    return ItemInteractionResult.sidedSuccess(false);
                }
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            return ItemInteractionResult.sidedSuccess(true);
        }
        return null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (MachineFluidInteraction.tryInteract(stack, level, pos, player, hand, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        ItemInteractionResult tempered = tryTemperInteraction(stack, level, pos, player);
        if (tempered != null) {
            return tempered;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }
}
