package com.kuronami.molta.registry.block;

import com.kuronami.molta.machine.MachineFluidInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.mojang.serialization.MapCodec;
import com.kuronami.molta.machine.MachineAtmosphere;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
public class CrucibleMelterBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<CrucibleMelterBlock> CODEC = simpleCodec(CrucibleMelterBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final MachineFootprint FOOTPRINT = MachineFootprint.box(0, 0, 0, 1, 0, 0);

    public CrucibleMelterBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    public MapCodec<CrucibleMelterBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("crucible_melter", state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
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
        if (level.getBlockEntity(pos) instanceof CrucibleMelterBlockEntity machine) {
            machine.openMenu(player);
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
                    && level.getBlockEntity(pos) instanceof CrucibleMelterBlockEntity machine) {
                machine.dropMachineContents(level, pos);
            }
            FOOTPRINT.removeParts(level, pos, state.getValue(FACING), ModBlocks.MACHINE_PART.get());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CrucibleMelterBlockEntity crucible) {
            return crucible.comparatorOutput();
        }
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrucibleMelterBlockEntity(pos, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean hasMolten = level.getBlockEntity(pos) instanceof CrucibleMelterBlockEntity be
                && be.getOutputAmount() > 0;
        MachineAtmosphere.animateMelter(level, pos, random, state.getValue(LIT), hasMolten);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.CRUCIBLE_MELTER.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((CrucibleMelterBlockEntity) be).serverTick();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (MachineFluidInteraction.tryInteract(stack, level, pos, player, hand, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (!player.isShiftKeyDown() && !stack.isEmpty()
                && !(stack.getItem() instanceof com.kuronami.molta.item.SmithingHammerItem)
                && !MoltaTransfer.get().hasFluidHandler(stack.copyWithCount(1))
                && level.getBlockEntity(pos) instanceof CrucibleMelterBlockEntity machine
                && level.getRecipeManager()
                        .getRecipeFor(com.kuronami.molta.registry.ModRecipeTypes.MELTING.get(),
                                new com.kuronami.molta.recipe.MeltingRecipeInput(stack), level)
                        .isPresent()) {
            if (level.isClientSide()) {
                return ItemInteractionResult.sidedSuccess(true);
            }
            ItemStack remainder = machine.getInventory().insertItem(0, stack, false);
            int inserted = stack.getCount() - remainder.getCount();
            if (inserted <= 0) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(inserted);
            }
            machine.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
            return ItemInteractionResult.CONSUME;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }
}
